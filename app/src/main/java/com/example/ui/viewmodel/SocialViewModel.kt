package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.ChatMessage
import com.example.data.CompressedImageResult
import com.example.data.Conversation
import com.example.data.ImageCompressor
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.PostMedia
import com.example.data.PostType
import com.example.data.ReportTargetType
import com.example.data.SocialDataSource
import com.example.data.SocialRepository
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.toFriendlyHindiError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SocialViewModel(
    val currentUserId: String,
    private val repository: SocialDataSource,
    val isLocalMode: Boolean = false
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val blockedIdsState: StateFlow<Set<String>> = repository.observeBlockedIds()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val usersState: StateFlow<UiState<List<UserProfile>>> = repository.observePublicUsers()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error -> emitOrRethrow(error, "उपयोगकर्ता लोड नहीं हो सके।") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _extraPagedPosts = MutableStateFlow<List<Post>>(emptyList())
    private var lastPageCursor: DocumentSnapshot? = null
    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()
    private val _hasMorePosts = MutableStateFlow(false)
    val hasMorePosts: StateFlow<Boolean> = _hasMorePosts.asStateFlow()

    val postsState: StateFlow<UiState<List<Post>>> = combine(
        repository.observePosts(pageLimit = 20L),
        _extraPagedPosts,
        blockedIdsState
    ) { livePosts, extraPosts, blockedIds ->
        val merged = (livePosts + extraPosts)
            .distinctBy { it.id }
            .filterNot { blockedIds.contains(it.authorId) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        _hasMorePosts.value = livePosts.size >= 20
        UiState.Success(merged) as UiState<List<Post>>
    }
        .catch { error -> emitOrRethrow(error, "पोस्ट लोड नहीं हो सकीं।") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = combine(
        repository.observeStories(),
        blockedIdsState
    ) { stories, blockedIds ->
        val now = System.currentTimeMillis()
        UiState.Success(
            stories.filter { it.expiresAtMillis > now && !blockedIds.contains(it.authorId) }
        ) as UiState<List<Story>>
    }
        .catch { error -> emitOrRethrow(error, "स्टोरीज लोड नहीं हो सकीं।") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savedIdsState: StateFlow<Set<String>> = repository.observeSavedPostIds()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followingIdsState: StateFlow<Set<String>> = repository.observeFollowingIds()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followersIdsState: StateFlow<Set<String>> = repository.observeFollowersIds()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val notificationsState: StateFlow<List<AppNotification>> = repository.observeNotifications()
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversationsState: StateFlow<List<Conversation>> = combine(
        repository.observeConversations(),
        blockedIdsState
    ) { convs, blockedIds ->
        convs.filterNot { blockedIds.contains(it.otherUid(currentUserId)) }
    }
        .catch { error ->
            if (isPureCancellation(error)) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _mediaCache = MutableStateFlow<Map<String, PostMedia>>(emptyMap())
    val mediaCache: StateFlow<Map<String, PostMedia>> = _mediaCache.asStateFlow()
    private val inFlightMedia = mutableSetOf<String>()

    private val _likedIds = MutableStateFlow<Set<String>>(emptySet())
    val likedIds: StateFlow<Set<String>> = _likedIds.asStateFlow()
    private val checkedLikeIds = mutableSetOf<String>()

    private val _activeCommentPost = MutableStateFlow<Post?>(null)
    val activeCommentPost: StateFlow<Post?> = _activeCommentPost.asStateFlow()

    private val _commentsState = MutableStateFlow<UiState<List<PostComment>>>(UiState.Loading)
    val commentsState: StateFlow<UiState<List<PostComment>>> = _commentsState.asStateFlow()
    private var commentsJob: Job? = null

    private val _activeMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val activeMessages: StateFlow<List<ChatMessage>> = _activeMessages.asStateFlow()
    private var messagesJob: Job? = null

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _isCompressing = MutableStateFlow(false)
    val isCompressing: StateFlow<Boolean> = _isCompressing.asStateFlow()

    private val _isUpdatingProfile = MutableStateFlow(false)
    val isUpdatingProfile: StateFlow<Boolean> = _isUpdatingProfile.asStateFlow()

    private val _ownProfileReady = MutableStateFlow<UserProfile?>(null)
    val ownProfileFallback: StateFlow<UserProfile?> = _ownProfileReady.asStateFlow()

    init {
        if (!isLocalMode) {
            viewModelScope.launch {
                val user = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (user != null && user.uid == currentUserId && repository is SocialRepository) {
                    repository.ensureUserProfile(user)
                        .onSuccess { profile -> _ownProfileReady.value = profile }
                        .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
                    repository.cleanupExpiredOwnStories()
                }
            }
        }
    }

    fun currentUserProfile(users: List<UserProfile>): UserProfile {
        val firebaseUser = if (!isLocalMode) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        return users.firstOrNull { it.userId == currentUserId }
            ?: _ownProfileReady.value
            ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                username = "user_${currentUserId.take(6).lowercase()}",
                displayName = firebaseUser?.displayName ?: "मेरा छविग्राम",
                photoUrl = firebaseUser?.photoUrl?.toString()
            )
    }

    fun loadMorePosts() {
        if (_isLoadingMore.value) return
        _isLoadingMore.value = true
        viewModelScope.launch {
            repository.fetchPostsPage(pageSize = 15L, afterCursor = lastPageCursor)
                .onSuccess { page ->
                    lastPageCursor = page.lastCursor
                    _hasMorePosts.value = page.hasMore
                    if (page.posts.isNotEmpty()) {
                        _extraPagedPosts.update { existing ->
                            (existing + page.posts).distinctBy { it.id }
                        }
                    }
                }
                .onFailure { _events.tryEmit(toFriendlyHindiError(it)) }
            _isLoadingMore.value = false
        }
    }

    fun loadMediaIfNeeded(mediaId: String) {
        if (mediaId.isBlank()) return
        if (_mediaCache.value.containsKey(mediaId) || inFlightMedia.contains(mediaId)) return
        inFlightMedia.add(mediaId)
        viewModelScope.launch {
            repository.fetchMedia(mediaId)
                .onSuccess { media -> _mediaCache.update { it + (mediaId to media) } }
            inFlightMedia.remove(mediaId)
        }
    }

    fun checkLikedIfNeeded(postId: String) {
        if (postId.isBlank() || checkedLikeIds.contains(postId)) return
        checkedLikeIds.add(postId)
        viewModelScope.launch {
            repository.fetchLikedState(postId)
                .onSuccess { liked -> if (liked) _likedIds.update { it + postId } }
                .onFailure { checkedLikeIds.remove(postId) }
        }
    }

    fun toggleLike(post: Post, users: List<UserProfile>, forceLikeOnly: Boolean = false) {
        val currentlyLiked = _likedIds.value.contains(post.id)
        if (forceLikeOnly && currentlyLiked) return
        val actor = currentUserProfile(users)
        _likedIds.update { if (currentlyLiked) it - post.id else it + post.id }
        viewModelScope.launch {
            repository.toggleLike(post, actor, currentlyLiked)
                .onFailure { err ->
                    _likedIds.update { if (currentlyLiked) it + post.id else it - post.id }
                    _events.tryEmit(toFriendlyHindiError(err))
                }
        }
    }

    fun toggleSave(postId: String) {
        val currentlySaved = savedIdsState.value.contains(postId)
        viewModelScope.launch {
            repository.toggleSave(postId, currentlySaved)
                .onSuccess { saved ->
                    _events.tryEmit(if (saved) "पोस्ट सेव हो गई" else "सेव सूची से हटाया गया")
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun toggleFollow(targetUserId: String, users: List<UserProfile>) {
        if (targetUserId == currentUserId) return
        val currentlyFollowing = followingIdsState.value.contains(targetUserId)
        val actor = currentUserProfile(users)
        viewModelScope.launch {
            repository.toggleFollow(targetUserId, actor, currentlyFollowing)
                .onSuccess { nowFollowing ->
                    _events.tryEmit(if (nowFollowing) "अब आप फॉलो कर रहे हैं" else "अनफॉलो किया गया")
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun toggleBlock(targetUserId: String, onDone: () -> Unit = {}) {
        if (targetUserId == currentUserId) return
        val currentlyBlocked = blockedIdsState.value.contains(targetUserId)
        viewModelScope.launch {
            repository.toggleBlock(targetUserId, currentlyBlocked)
                .onSuccess { blocked ->
                    _events.tryEmit(if (blocked) "उपयोगकर्ता को ब्लॉक किया गया" else "अनब्लॉक किया गया")
                    onDone()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        details: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess {
                    _events.tryEmit("रिपोर्ट भेज दी गई। धन्यवाद!")
                    onDone()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun markAllNotificationsRead() {
        val current = notificationsState.value
        if (current.none { !it.read }) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(current)
        }
    }

    fun openComments(post: Post) {
        _activeCommentPost.value = post
        commentsJob?.cancel()
        _commentsState.value = UiState.Loading
        commentsJob = viewModelScope.launch {
            repository.observeComments(post.id)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _commentsState.value = UiState.Error(toFriendlyHindiError(firestoreError ?: error))
                }
                .collect { comments ->
                    val blocked = blockedIdsState.value
                    _commentsState.value = UiState.Success(
                        comments.filterNot { blocked.contains(it.authorId) }
                    )
                }
        }
    }

    fun closeComments() {
        commentsJob?.cancel()
        commentsJob = null
        _activeCommentPost.value = null
    }

    fun submitComment(text: String, users: List<UserProfile>, onDone: () -> Unit) {
        val post = _activeCommentPost.value ?: return
        val clean = text.trim()
        if (clean.isEmpty()) {
            _events.tryEmit("कृपया पहले कुछ लिखें।")
            return
        }
        val profile = currentUserProfile(users)
        viewModelScope.launch {
            repository.addComment(post, profile, clean)
                .onSuccess { onDone() }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId)
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun openConversation(conversationId: String) {
        messagesJob?.cancel()
        _activeMessages.value = emptyList()
        messagesJob = viewModelScope.launch {
            repository.observeMessages(conversationId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    _events.tryEmit(toFriendlyHindiError(error))
                }
                .collect { list -> _activeMessages.value = list }
        }
    }

    fun closeConversation() {
        messagesJob?.cancel()
        messagesJob = null
        _activeMessages.value = emptyList()
    }

    fun sendDirectMessage(
        users: List<UserProfile>,
        otherUserId: String,
        text: String,
        onSent: (String) -> Unit
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val actor = currentUserProfile(users)
        val isFollowing = followingIdsState.value.contains(otherUserId)
        viewModelScope.launch {
            repository.sendDirectMessage(actor, otherUserId, isFollowing, clean)
                .onSuccess { convId -> onSent(convId) }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun acceptRequest(conversationId: String) {
        viewModelScope.launch {
            repository.acceptConversationRequest(conversationId)
                .onSuccess { _events.tryEmit("संदेश रिक्वेस्ट स्वीकार की गई") }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun deleteConversation(conversationId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onSuccess {
                    _events.tryEmit("बातचीत हटा दी गई")
                    onDone()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    suspend fun compressSelectedImage(
        context: Context,
        uri: Uri,
        isAvatar: Boolean = false
    ): Result<CompressedImageResult> {
        _isCompressing.value = true
        return try {
            if (isAvatar) {
                ImageCompressor.compressUri(
                    context = context,
                    uri = uri,
                    maxDimension = 320,
                    maxBase64Bytes = ImageCompressor.MAX_AVATAR_BASE64_BYTES,
                    initialQuality = 78
                )
            } else {
                ImageCompressor.compressUri(
                    context = context,
                    uri = uri,
                    maxDimension = 960,
                    maxBase64Bytes = ImageCompressor.MAX_BASE64_BYTES,
                    initialQuality = 82
                )
            }
        } finally {
            _isCompressing.value = false
        }
    }

    fun publishPost(
        users: List<UserProfile>,
        postType: PostType,
        compressed: CompressedImageResult?,
        imageUrl: String?,
        videoUrl: String?,
        caption: String,
        category: String,
        location: String,
        musicTag: String,
        onSuccess: () -> Unit
    ) {
        if (_isPublishing.value) return
        _isPublishing.value = true
        val profile = currentUserProfile(users)
        viewModelScope.launch {
            repository.createPost(
                profile = profile,
                postType = postType,
                compressedImage = compressed,
                imageUrl = imageUrl,
                videoUrl = videoUrl,
                caption = caption,
                category = category,
                location = location,
                musicTag = musicTag
            )
                .onSuccess {
                    _isPublishing.value = false
                    _events.tryEmit(
                        if (postType == PostType.REEL) "रील सफलतापूर्वक साझा हुई!" else "पोस्ट सफलतापूर्वक साझा हुई!"
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _isPublishing.value = false
                    _events.tryEmit(err.localizedMessage ?: toFriendlyHindiError(err))
                }
        }
    }

    fun editPost(
        postId: String,
        caption: String,
        category: String,
        location: String,
        musicTag: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.editPost(postId, caption, category, location, musicTag)
                .onSuccess {
                    _events.tryEmit("पोस्ट अपडेट हो गई!")
                    onSuccess()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun publishStory(
        users: List<UserProfile>,
        compressed: CompressedImageResult?,
        imageUrl: String?,
        caption: String,
        onSuccess: () -> Unit
    ) {
        if (_isPublishing.value) return
        _isPublishing.value = true
        val profile = currentUserProfile(users)
        viewModelScope.launch {
            repository.createStory(
                profile = profile,
                imageBase64 = compressed?.base64,
                imageUrl = imageUrl,
                caption = caption
            )
                .onSuccess {
                    _isPublishing.value = false
                    _events.tryEmit("स्टोरी साझा हो गई!")
                    onSuccess()
                }
                .onFailure { err ->
                    _isPublishing.value = false
                    _events.tryEmit(err.localizedMessage ?: toFriendlyHindiError(err))
                }
        }
    }

    fun deletePost(post: Post, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(post)
                .onSuccess {
                    _extraPagedPosts.update { list -> list.filterNot { it.id == post.id } }
                    _events.tryEmit("पोस्ट हटा दी गई")
                    onDeleted()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun deleteStory(storyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess {
                    _events.tryEmit("स्टोरी हटा दी गई")
                    onDeleted()
                }
                .onFailure { err -> _events.tryEmit(toFriendlyHindiError(err)) }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String?,
        onSuccess: () -> Unit
    ) {
        if (displayName.trim().isEmpty()) {
            _events.tryEmit("कृपया अपना नाम लिखें।")
            return
        }
        _isUpdatingProfile.value = true
        viewModelScope.launch {
            repository.updateProfile(displayName, username, bio, avatarBase64)
                .onSuccess {
                    _isUpdatingProfile.value = false
                    _events.tryEmit("प्रोफाइल अपडेट हो गई!")
                    onSuccess()
                }
                .onFailure { err ->
                    _isUpdatingProfile.value = false
                    _events.tryEmit(toFriendlyHindiError(err))
                }
        }
    }

    fun showMessage(msg: String) {
        _events.tryEmit(msg)
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitOrRethrow(
        error: Throwable,
        fallback: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(toFriendlyHindiError(firestoreError ?: error).ifBlank { fallback }))
    }
}
