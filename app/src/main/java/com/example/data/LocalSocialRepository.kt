package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.annotation.DrawableRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Offline/local implementation of [SocialDataSource] used automatically when
 * google-services.json is not bundled in the APK. Keeps all interactive
 * Chhavigram flows working without blocking the user on a Firebase error screen.
 */
class LocalSocialRepository(
    context: Context,
    private val currentUserId: String
) : SocialDataSource {

    private val appContext = context.applicationContext

    private val mediaStore = mutableMapOf<String, PostMedia>()
    private val likedPostIds = MutableStateFlow<Set<String>>(emptySet())

    private val usersFlow: MutableStateFlow<List<UserProfile>>
    private val postsFlow: MutableStateFlow<List<Post>>
    private val storiesFlow: MutableStateFlow<List<Story>>
    private val savedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val followingIdsFlow: MutableStateFlow<Set<String>>
    private val followersIdsFlow: MutableStateFlow<Set<String>>
    private val blockedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val notificationsFlow: MutableStateFlow<List<AppNotification>>
    private val conversationsFlow: MutableStateFlow<List<Conversation>>
    private val messagesFlow = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val commentsFlow = MutableStateFlow<Map<String, List<PostComment>>>(emptyMap())

    init {
        val nowMs = System.currentTimeMillis()
        fun ts(minutesAgo: Long) = Timestamp(Date(nowMs - minutesAgo * 60_000L))

        val heroImg = encodeDrawable(R.drawable.img_auth_hero_1798389494725, maxDim = 720, quality = 78)
        val feedImg = encodeDrawable(R.drawable.img_empty_feed_1798389493200, maxDim = 720, quality = 78)
        val reelImg = encodeDrawable(R.drawable.img_empty_reels_1798389513470, maxDim = 720, quality = 78)
        val brandImg = encodeDrawable(R.drawable.img_launcher_fg_1798389491331, maxDim = 320, quality = 80)

        val avatarA = encodeDrawable(R.drawable.img_auth_hero_1798389494725, maxDim = 200, quality = 72)
        val avatarB = encodeDrawable(R.drawable.img_empty_feed_1798389493200, maxDim = 200, quality = 72)
        val avatarC = encodeDrawable(R.drawable.img_empty_reels_1798389513470, maxDim = 200, quality = 72)

        mediaStore["local_media_1"] = PostMedia(
            id = "local_media_1",
            ownerId = "user_aarav",
            imageBase64 = heroImg.orEmpty(),
            aspectRatio = 0.9,
            createdAt = ts(18)
        )
        mediaStore["local_media_2"] = PostMedia(
            id = "local_media_2",
            ownerId = "user_meera",
            imageBase64 = feedImg.orEmpty(),
            aspectRatio = 1.0,
            createdAt = ts(95)
        )
        mediaStore["local_media_3"] = PostMedia(
            id = "local_media_3",
            ownerId = "user_kabir",
            imageBase64 = reelImg.orEmpty(),
            aspectRatio = 0.72,
            createdAt = ts(180)
        )
        mediaStore["local_media_4"] = PostMedia(
            id = "local_media_4",
            ownerId = currentUserId,
            imageBase64 = brandImg.orEmpty(),
            aspectRatio = 1.0,
            createdAt = ts(260)
        )

        val ownProfile = UserProfile(
            id = currentUserId,
            userId = currentUserId,
            username = "chhavigram_user",
            displayName = "मेरा छविग्राम",
            bio = "लोकल मोड में सक्रिय · फ़ोटो, स्टोरीज और रील्स साझा करें ✨",
            avatarBase64 = brandImg,
            followersCount = 12L,
            followingCount = 2L,
            postsCount = 1L,
            createdAt = ts(4_000),
            updatedAt = ts(20)
        )
        val aarav = UserProfile(
            id = "user_aarav",
            userId = "user_aarav",
            username = "aarav.lens",
            displayName = "आरव वर्मा",
            bio = "यात्रा और सूर्यास्त फ़ोटोग्राफ़ी 📸",
            avatarBase64 = avatarA,
            followersCount = 128L,
            followingCount = 46L,
            postsCount = 1L,
            createdAt = ts(12_000),
            updatedAt = ts(18)
        )
        val meera = UserProfile(
            id = "user_meera",
            userId = "user_meera",
            username = "meera.kala",
            displayName = "मीरा शर्मा",
            bio = "रंग, कला और रोज़मर्रा के शांत पल 🎨",
            avatarBase64 = avatarB,
            followersCount = 94L,
            followingCount = 31L,
            postsCount = 1L,
            createdAt = ts(10_000),
            updatedAt = ts(95)
        )
        val kabir = UserProfile(
            id = "user_kabir",
            userId = "user_kabir",
            username = "kabir.reels",
            displayName = "कबीर सिंह",
            bio = "छोटे वीडियो, संगीत और सफ़र की धुन 🎬",
            avatarBase64 = avatarC,
            followersCount = 215L,
            followingCount = 58L,
            postsCount = 1L,
            createdAt = ts(8_500),
            updatedAt = ts(180)
        )

        usersFlow = MutableStateFlow(listOf(ownProfile, aarav, meera, kabir))
        followingIdsFlow = MutableStateFlow(setOf("user_aarav", "user_meera"))
        followersIdsFlow = MutableStateFlow(setOf("user_aarav"))

        val post1 = Post(
            id = "local_post_1",
            authorId = aarav.userId,
            authorUsername = aarav.username,
            authorName = aarav.displayName,
            authorAvatarBase64 = aarav.avatarBase64,
            postType = PostType.PHOTO.name,
            caption = "शाम की सुनहरी रोशनी और सुकून भरा पल ✨ #यात्रा #शाम #छविग्राम",
            category = "यात्रा",
            location = "जयपुर, राजस्थान",
            hashtags = listOf("यात्रा", "शाम", "छविग्राम"),
            mediaId = "local_media_1",
            likesCount = 42L,
            commentsCount = 1L,
            createdAt = ts(18),
            updatedAt = ts(18)
        )
        val post2 = Post(
            id = "local_post_2",
            authorId = meera.userId,
            authorUsername = meera.username,
            authorName = meera.displayName,
            authorAvatarBase64 = meera.avatarBase64,
            postType = PostType.PHOTO.name,
            caption = "आज के रचनात्मक पल और नई शुरुआत की खुशी 🌸 #कला #रोज़मर्रा",
            category = "कला",
            location = "उदयपुर",
            hashtags = listOf("कला", "रोज़मर्रा"),
            mediaId = "local_media_2",
            likesCount = 29L,
            commentsCount = 1L,
            createdAt = ts(95),
            updatedAt = ts(95)
        )
        val reel1 = Post(
            id = "local_post_3",
            authorId = kabir.userId,
            authorUsername = kabir.username,
            authorName = kabir.displayName,
            authorAvatarBase64 = kabir.avatarBase64,
            postType = PostType.REEL.name,
            caption = "बरसात की शाम और धीमा संगीत 🎧 #रील्स #प्रकृति #संगीत",
            category = "प्रकृति",
            location = "मनाली",
            musicTag = AppConstants.REEL_MUSIC_MOODS[1],
            hashtags = listOf("रील्स", "प्रकृति", "संगीत"),
            mediaId = "local_media_3",
            likesCount = 86L,
            commentsCount = 0L,
            createdAt = ts(180),
            updatedAt = ts(180)
        )
        val ownPost = Post(
            id = "local_post_4",
            authorId = ownProfile.userId,
            authorUsername = ownProfile.username,
            authorName = ownProfile.displayName,
            authorAvatarBase64 = ownProfile.avatarBase64,
            postType = PostType.PHOTO.name,
            caption = "छविग्राम में आपका स्वागत है! Google लॉगिन जोड़ने के बाद क्लाउड सिंक अपने-आप चालू हो जाएगा। #छविग्राम",
            category = "रोज़मर्रा",
            hashtags = listOf("छविग्राम"),
            mediaId = "local_media_4",
            likesCount = 5L,
            commentsCount = 0L,
            createdAt = ts(260),
            updatedAt = ts(260)
        )

        postsFlow = MutableStateFlow(listOf(post1, post2, reel1, ownPost))

        storiesFlow = MutableStateFlow(
            listOf(
                Story(
                    id = "local_story_1",
                    authorId = aarav.userId,
                    authorUsername = aarav.username,
                    authorName = aarav.displayName,
                    authorAvatarBase64 = aarav.avatarBase64,
                    imageBase64 = heroImg,
                    caption = "आज का सफ़र 🌅",
                    expiresAtMillis = nowMs + 20 * 3_600_000L,
                    createdAt = ts(35)
                ),
                Story(
                    id = "local_story_2",
                    authorId = meera.userId,
                    authorUsername = meera.username,
                    authorName = meera.displayName,
                    authorAvatarBase64 = meera.avatarBase64,
                    imageBase64 = feedImg,
                    caption = "स्टूडियो वाइब्स 🎨",
                    expiresAtMillis = nowMs + 18 * 3_600_000L,
                    createdAt = ts(70)
                ),
                Story(
                    id = "local_story_3",
                    authorId = kabir.userId,
                    authorUsername = kabir.username,
                    authorName = kabir.displayName,
                    authorAvatarBase64 = kabir.avatarBase64,
                    imageBase64 = reelImg,
                    caption = "नई रील जल्द ही!",
                    expiresAtMillis = nowMs + 14 * 3_600_000L,
                    createdAt = ts(120)
                )
            )
        )

        commentsFlow.value = mapOf(
            post1.id to listOf(
                PostComment(
                    id = "local_comment_1",
                    postId = post1.id,
                    authorId = meera.userId,
                    authorUsername = meera.username,
                    authorName = meera.displayName,
                    authorAvatarBase64 = meera.avatarBase64,
                    text = "बहुत सुंदर फ़ोटो है! ✨",
                    createdAt = ts(10)
                )
            ),
            post2.id to listOf(
                PostComment(
                    id = "local_comment_2",
                    postId = post2.id,
                    authorId = aarav.userId,
                    authorUsername = aarav.username,
                    authorName = aarav.displayName,
                    authorAvatarBase64 = aarav.avatarBase64,
                    text = "कमाल के रंग हैं!",
                    createdAt = ts(45)
                )
            )
        )

        notificationsFlow = MutableStateFlow(
            listOf(
                AppNotification(
                    id = "local_notif_1",
                    actorId = aarav.userId,
                    actorName = aarav.displayName,
                    actorUsername = aarav.username,
                    actorAvatarBase64 = aarav.avatarBase64,
                    type = NotificationType.FOLLOW.name,
                    message = "ने आपको फॉलो करना शुरू किया",
                    read = false,
                    createdAt = ts(12)
                ),
                AppNotification(
                    id = "local_notif_2",
                    actorId = meera.userId,
                    actorName = meera.displayName,
                    actorUsername = meera.username,
                    actorAvatarBase64 = meera.avatarBase64,
                    type = NotificationType.LIKE.name,
                    postId = ownPost.id,
                    message = "ने आपकी पोस्ट पसंद की",
                    read = false,
                    createdAt = ts(55)
                )
            )
        )

        val convId = AppConstants.conversationIdFor(currentUserId, aarav.userId)
        conversationsFlow = MutableStateFlow(
            listOf(
                Conversation(
                    id = convId,
                    participantUids = listOf(currentUserId, aarav.userId),
                    initiatedBy = aarav.userId,
                    status = ConversationStatus.ACTIVE.name,
                    lastMessageText = "नमस्ते! छविग्राम में स्वागत है 😊",
                    lastSenderId = aarav.userId,
                    createdAt = ts(30),
                    updatedAt = ts(8)
                )
            )
        )
        messagesFlow.value = mapOf(
            convId to listOf(
                ChatMessage(
                    id = "local_msg_1",
                    conversationId = convId,
                    participantUids = listOf(currentUserId, aarav.userId),
                    senderId = aarav.userId,
                    text = "नमस्ते! छविग्राम में स्वागत है 😊",
                    createdAt = ts(8)
                )
            )
        )
    }

    private fun encodeDrawable(@DrawableRes resId: Int, maxDim: Int, quality: Int): String? {
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(appContext.resources, resId, opts)
            var sample = 1
            while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeResource(appContext.resources, resId, decodeOpts) ?: return null
            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    maxOf(1, (decoded.width * scale).toInt()),
                    maxOf(1, (decoded.height * scale).toInt()),
                    true
                )
            } else {
                decoded
            }
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun sanitizeUsername(raw: String, fallbackUid: String): String {
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._]"), "")
            .trim('.', '_')
        return if (cleaned.length >= 3) cleaned.take(30)
        else "user_${fallbackUid.take(8).lowercase(Locale.ROOT)}"
    }

    override fun observePublicUsers(): Flow<List<UserProfile>> = usersFlow

    override fun observePosts(pageLimit: Long): Flow<List<Post>> = postsFlow

    override suspend fun fetchPostsPage(
        pageSize: Long,
        afterCursor: DocumentSnapshot?
    ): Result<PostPageResult> = Result.success(
        PostPageResult(posts = emptyList(), lastCursor = null, hasMore = false)
    )

    override fun observeStories(): Flow<List<Story>> = storiesFlow

    override suspend fun cleanupExpiredOwnStories(): Result<Int> {
        val now = System.currentTimeMillis()
        var removed = 0
        storiesFlow.update { list ->
            val kept = list.filterNot { it.authorId == currentUserId && it.expiresAtMillis <= now }
            removed = list.size - kept.size
            kept
        }
        return Result.success(removed)
    }

    override fun observeSavedPostIds(): Flow<Set<String>> = savedIdsFlow

    override fun observeFollowingIds(): Flow<Set<String>> = followingIdsFlow

    override fun observeFollowersIds(): Flow<Set<String>> = followersIdsFlow

    override fun observeBlockedIds(): Flow<Set<String>> = blockedIdsFlow

    override fun observeNotifications(): Flow<List<AppNotification>> = notificationsFlow

    override fun observeConversations(): Flow<List<Conversation>> = conversationsFlow

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        messagesFlow.map { it[conversationId].orEmpty() }

    override fun observeComments(postId: String): Flow<List<PostComment>> =
        commentsFlow.map { it[postId].orEmpty() }

    override suspend fun fetchLikedState(postId: String): Result<Boolean> =
        Result.success(likedPostIds.value.contains(postId))

    override suspend fun fetchMedia(mediaId: String): Result<PostMedia> {
        val media = mediaStore[mediaId]
            ?: return Result.failure(NoSuchElementException("छवि नहीं मिली।"))
        return Result.success(media)
    }

    override suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String?
    ): Result<Unit> {
        val trimmedName = displayName.trim().take(60)
        val trimmedHandle = sanitizeUsername(username.trim(), currentUserId)
        val trimmedBio = bio.trim().take(200)
        val now = Timestamp.now()

        usersFlow.update { list ->
            list.map { user ->
                if (user.userId == currentUserId) {
                    user.copy(
                        displayName = trimmedName,
                        username = trimmedHandle,
                        bio = trimmedBio,
                        avatarBase64 = avatarBase64 ?: user.avatarBase64,
                        updatedAt = now
                    )
                } else user
            }
        }
        postsFlow.update { list ->
            list.map { post ->
                if (post.authorId == currentUserId) {
                    post.copy(
                        authorName = trimmedName,
                        authorUsername = trimmedHandle,
                        authorAvatarBase64 = avatarBase64 ?: post.authorAvatarBase64
                    )
                } else post
            }
        }
        return Result.success(Unit)
    }

    override suspend fun createPost(
        profile: UserProfile,
        postType: PostType,
        compressedImage: CompressedImageResult?,
        imageUrl: String?,
        videoUrl: String?,
        caption: String,
        category: String,
        location: String?,
        musicTag: String?
    ): Result<String> {
        val cleanImageUrl = imageUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
        val cleanVideoUrl = videoUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
        if (compressedImage == null && cleanImageUrl == null && cleanVideoUrl == null) {
            return Result.failure(IllegalArgumentException("कृपया कम से कम एक फ़ोटो या लिंक जोड़ें।"))
        }

        val now = Timestamp.now()
        val postId = "local_post_${UUID.randomUUID().toString().take(8)}"
        var mediaId = ""
        if (compressedImage != null && cleanImageUrl == null) {
            mediaId = "local_media_${UUID.randomUUID().toString().take(8)}"
            mediaStore[mediaId] = PostMedia(
                id = mediaId,
                ownerId = currentUserId,
                imageBase64 = compressedImage.base64,
                aspectRatio = compressedImage.aspectRatio.toDouble(),
                createdAt = now
            )
        }

        val cleanCaption = caption.trim().take(500)
        val post = Post(
            id = postId,
            authorId = currentUserId,
            authorUsername = profile.username,
            authorName = profile.displayName,
            authorAvatarBase64 = profile.avatarBase64,
            authorPhotoUrl = profile.photoUrl,
            postType = postType.name,
            caption = cleanCaption,
            category = category.ifBlank { "रोज़मर्रा" },
            location = location?.trim()?.takeIf { it.isNotEmpty() },
            musicTag = musicTag?.trim()?.takeIf { it.isNotEmpty() },
            hashtags = AppConstants.extractHashtags(cleanCaption),
            mediaId = mediaId,
            imageUrl = cleanImageUrl,
            videoUrl = cleanVideoUrl,
            likesCount = 0L,
            commentsCount = 0L,
            createdAt = now,
            updatedAt = now
        )
        postsFlow.update { listOf(post) + it }
        usersFlow.update { list ->
            list.map { if (it.userId == currentUserId) it.copy(postsCount = it.postsCount + 1L) else it }
        }
        return Result.success(postId)
    }

    override suspend fun editPost(
        postId: String,
        caption: String,
        category: String,
        location: String?,
        musicTag: String?
    ): Result<Unit> {
        val cleanCaption = caption.trim().take(500)
        val now = Timestamp.now()
        postsFlow.update { list ->
            list.map { post ->
                if (post.id == postId && post.authorId == currentUserId) {
                    post.copy(
                        caption = cleanCaption,
                        category = category.ifBlank { post.category },
                        location = location?.trim()?.takeIf { it.isNotEmpty() },
                        musicTag = musicTag?.trim()?.takeIf { it.isNotEmpty() },
                        hashtags = AppConstants.extractHashtags(cleanCaption),
                        updatedAt = now
                    )
                } else post
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deletePost(post: Post): Result<Unit> {
        if (post.authorId != currentUserId) {
            return Result.failure(IllegalArgumentException("आप केवल अपनी पोस्ट हटा सकते हैं।"))
        }
        postsFlow.update { list -> list.filterNot { it.id == post.id } }
        if (post.mediaId.isNotBlank()) mediaStore.remove(post.mediaId)
        usersFlow.update { list ->
            list.map {
                if (it.userId == currentUserId) it.copy(postsCount = maxOf(0L, it.postsCount - 1L))
                else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun createStory(
        profile: UserProfile,
        imageBase64: String?,
        imageUrl: String?,
        caption: String?
    ): Result<String> {
        val cleanUrl = imageUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
        val cleanBase64 = if (cleanUrl == null) imageBase64?.takeIf { it.isNotBlank() } else null
        if (cleanUrl == null && cleanBase64 == null) {
            return Result.failure(IllegalArgumentException("कृपया स्टोरी के लिए एक फ़ोटो चुनें।"))
        }
        val now = System.currentTimeMillis()
        val id = "local_story_${UUID.randomUUID().toString().take(8)}"
        val story = Story(
            id = id,
            authorId = currentUserId,
            authorUsername = profile.username,
            authorName = profile.displayName,
            authorAvatarBase64 = profile.avatarBase64,
            authorPhotoUrl = profile.photoUrl,
            imageBase64 = cleanBase64,
            imageUrl = cleanUrl,
            caption = caption?.trim()?.takeIf { it.isNotEmpty() },
            expiresAtMillis = now + 24 * 3_600_000L,
            createdAt = Timestamp.now()
        )
        storiesFlow.update { listOf(story) + it }
        return Result.success(id)
    }

    override suspend fun deleteStory(storyId: String): Result<Unit> {
        storiesFlow.update { list -> list.filterNot { it.id == storyId } }
        return Result.success(Unit)
    }

    override suspend fun toggleLike(
        post: Post,
        actor: UserProfile,
        currentlyLiked: Boolean
    ): Result<Boolean> {
        val nowLiked = !currentlyLiked
        likedPostIds.update { if (nowLiked) it + post.id else it - post.id }
        postsFlow.update { list ->
            list.map {
                if (it.id == post.id) {
                    val delta = if (nowLiked) 1L else -1L
                    it.copy(likesCount = maxOf(0L, it.likesCount + delta))
                } else it
            }
        }
        return Result.success(nowLiked)
    }

    override suspend fun addComment(
        post: Post,
        profile: UserProfile,
        text: String
    ): Result<Unit> {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || cleanText.length > 400) {
            return Result.failure(IllegalArgumentException("कमेंट 1 से 400 अक्षरों के बीच होना चाहिए।"))
        }
        val comment = PostComment(
            id = "local_comment_${UUID.randomUUID().toString().take(8)}",
            postId = post.id,
            authorId = currentUserId,
            authorUsername = profile.username,
            authorName = profile.displayName,
            authorAvatarBase64 = profile.avatarBase64,
            authorPhotoUrl = profile.photoUrl,
            text = cleanText,
            createdAt = Timestamp.now()
        )
        commentsFlow.update { map ->
            val current = map[post.id].orEmpty()
            map + (post.id to (current + comment))
        }
        postsFlow.update { list ->
            list.map {
                if (it.id == post.id) it.copy(commentsCount = it.commentsCount + 1L) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        commentsFlow.update { map ->
            val current = map[postId].orEmpty()
            map + (postId to current.filterNot { it.id == commentId })
        }
        postsFlow.update { list ->
            list.map {
                if (it.id == postId) it.copy(commentsCount = maxOf(0L, it.commentsCount - 1L)) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Boolean> {
        val nowSaved = !currentlySaved
        savedIdsFlow.update { if (nowSaved) it + postId else it - postId }
        return Result.success(nowSaved)
    }

    override suspend fun toggleFollow(
        targetUserId: String,
        actor: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Boolean> {
        if (targetUserId == currentUserId) {
            return Result.failure(IllegalArgumentException("आप स्वयं को फॉलो नहीं कर सकते।"))
        }
        val nowFollowing = !currentlyFollowing
        val delta = if (nowFollowing) 1L else -1L
        followingIdsFlow.update { if (nowFollowing) it + targetUserId else it - targetUserId }
        usersFlow.update { list ->
            list.map {
                when (it.userId) {
                    currentUserId -> it.copy(followingCount = maxOf(0L, it.followingCount + delta))
                    targetUserId -> it.copy(followersCount = maxOf(0L, it.followersCount + delta))
                    else -> it
                }
            }
        }
        return Result.success(nowFollowing)
    }

    override suspend fun toggleBlock(targetUserId: String, currentlyBlocked: Boolean): Result<Boolean> {
        if (targetUserId == currentUserId) {
            return Result.failure(IllegalArgumentException("आप स्वयं को ब्लॉक नहीं कर सकते।"))
        }
        val nowBlocked = !currentlyBlocked
        blockedIdsFlow.update { if (nowBlocked) it + targetUserId else it - targetUserId }
        return Result.success(nowBlocked)
    }

    override suspend fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        details: String?
    ): Result<Unit> = Result.success(Unit)

    override suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit> {
        notificationsFlow.update { list -> list.map { it.copy(read = true) } }
        return Result.success(Unit)
    }

    override suspend fun sendDirectMessage(
        actor: UserProfile,
        otherUserId: String,
        isFollowingOther: Boolean,
        text: String
    ): Result<String> {
        if (otherUserId == currentUserId) {
            return Result.failure(IllegalArgumentException("आप स्वयं को संदेश नहीं भेज सकते।"))
        }
        val cleanText = text.trim()
        val convId = AppConstants.conversationIdFor(currentUserId, otherUserId)
        val now = Timestamp.now()
        val msg = ChatMessage(
            id = "local_msg_${UUID.randomUUID().toString().take(8)}",
            conversationId = convId,
            participantUids = listOf(currentUserId, otherUserId),
            senderId = currentUserId,
            text = cleanText,
            createdAt = now
        )
        messagesFlow.update { map ->
            val current = map[convId].orEmpty()
            map + (convId to (current + msg))
        }
        conversationsFlow.update { list ->
            val existing = list.firstOrNull { it.id == convId }
            val updated = if (existing != null) {
                existing.copy(
                    lastMessageText = cleanText,
                    lastSenderId = currentUserId,
                    updatedAt = now
                )
            } else {
                Conversation(
                    id = convId,
                    participantUids = listOf(currentUserId, otherUserId),
                    initiatedBy = currentUserId,
                    status = if (isFollowingOther) ConversationStatus.ACTIVE.name else ConversationStatus.REQUEST.name,
                    lastMessageText = cleanText,
                    lastSenderId = currentUserId,
                    createdAt = now,
                    updatedAt = now
                )
            }
            listOf(updated) + list.filterNot { it.id == convId }
        }
        return Result.success(convId)
    }

    override suspend fun acceptConversationRequest(convId: String): Result<Unit> {
        conversationsFlow.update { list ->
            list.map {
                if (it.id == convId) it.copy(status = ConversationStatus.ACTIVE.name, updatedAt = Timestamp.now())
                else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteConversation(convId: String): Result<Unit> {
        conversationsFlow.update { list -> list.filterNot { it.id == convId } }
        messagesFlow.update { it - convId }
        return Result.success(Unit)
    }
}
