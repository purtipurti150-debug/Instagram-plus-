package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class PostPageResult(
    val posts: List<Post>,
    val lastCursor: DocumentSnapshot?,
    val hasMore: Boolean
)

class SocialRepository(private val db: FirebaseFirestore) : SocialDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("कृपया पहले Google से साइन इन करें।")
        }
        return uid
    }

    private fun sanitizeUsername(raw: String, fallbackUid: String): String {
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._]"), "")
            .trim('.', '_')
        return if (cleaned.length >= 3) cleaned.take(30)
        else "user_${fallbackUid.take(8).lowercase(Locale.ROOT)}"
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val docPath = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "नया सदस्य").take(60)
            val baseHandle = user.email?.substringBefore("@") ?: displayName
            val username = sanitizeUsername(baseHandle, user.uid)
            val photoUrl = user.photoUrl?.toString()?.take(500)

            val payload = mutableMapOf<String, Any?>(
                "userId" to user.uid,
                "username" to username,
                "displayName" to displayName,
                "bio" to "छविग्राम पर नई यादें साझा कर रहा हूँ ✨",
                "photoUrl" to photoUrl,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = user.uid,
                    userId = user.uid,
                    username = username,
                    displayName = displayName,
                    bio = "छविग्राम पर नई यादें साझा कर रहा हूँ ✨",
                    photoUrl = photoUrl,
                    visibility = "PUBLIC"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override fun observePublicUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.followersCount }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observePosts(pageLimit: Long): Flow<List<Post>> = flow {
        val uid = requireUserId()
        val path = "posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .limit(pageLimit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Post::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    // Cursor-based pagination (startAfter) with safe fallback if composite index is pending
    override suspend fun fetchPostsPage(
        pageSize: Long,
        afterCursor: DocumentSnapshot?
    ): Result<PostPageResult> {
        val path = "posts"
        return try {
            requireUserId()
            var query: Query = db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(pageSize)
            if (afterCursor != null) {
                query = query.startAfter(afterCursor)
            }
            val snap = query.get().await()
            val posts = snap.toObjects(
                Post::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(
                PostPageResult(
                    posts = posts,
                    lastCursor = snap.documents.lastOrNull(),
                    hasMore = snap.size().toLong() >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                // Index not deployed yet — return clean empty extra page without crashing
                Result.success(PostPageResult(emptyList(), null, hasMore = false))
            } else {
                handleFirestoreError(e, OperationType.LIST, path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    override fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        val path = "stories"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    val now = System.currentTimeMillis()
                    snapshot.toObjects(
                        Story::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.expiresAtMillis > now }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun cleanupExpiredOwnStories(): Result<Int> {
        val path = "stories"
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val snap = db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .get()
                .await()
            val expiredDocs = snap.documents.filter { doc ->
                val author = doc.getString("authorId")
                val expires = doc.getLong("expiresAtMillis") ?: 0L
                author == uid && expires in 1..now
            }
            if (expiredDocs.isNotEmpty()) {
                val batch = db.batch()
                expiredDocs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(expiredDocs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeSavedPostIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/saved"
        emitAll(
            db.collection("users").document(uid).collection("saved")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeFollowingIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "follows"
        emitAll(
            db.collection(path)
                .whereEqualTo("followerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowEdge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.targetId }.toSet()
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeFollowersIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "follows"
        emitAll(
            db.collection(path)
                .whereEqualTo("targetId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FollowEdge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.followerId }.toSet()
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeBlockedIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "blocks"
        emitAll(
            db.collection(path)
                .whereEqualTo("blockerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserBlock::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.blockedId }.toSet()
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override fun observeComments(postId: String): Flow<List<PostComment>> = flow {
        val uid = requireUserId()
        val path = "posts/$postId/comments"
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleFlowError(error, OperationType.LIST, path, uid) }
        )
    }

    override suspend fun fetchLikedState(postId: String): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.success(false)
        val path = "posts/$postId/likes/$uid"
        return try {
            val doc = db.collection("posts").document(postId)
                .collection("likes").document(uid)
                .get().await()
            Result.success(doc.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun fetchMedia(mediaId: String): Result<PostMedia> {
        val path = "post_media/$mediaId"
        return try {
            requireUserId()
            val snapshot = db.collection("post_media").document(mediaId).get().await()
            val media = snapshot.toObject(
                PostMedia::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(NoSuchElementException("छवि नहीं मिली।"))
            Result.success(media)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String?
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val trimmedName = displayName.trim().take(60)
            val trimmedHandle = sanitizeUsername(username.trim(), uid)
            val trimmedBio = bio.trim().take(200)
            require(trimmedName.isNotEmpty()) { "कृपया अपना नाम लिखें।" }
            require(trimmedHandle.length >= 3) { "यूज़रनेम कम से कम 3 अक्षर का हो।" }

            val updates = mutableMapOf<String, Any?>(
                "displayName" to trimmedName,
                "username" to trimmedHandle,
                "bio" to trimmedBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!avatarBase64.isNullOrBlank()) {
                updates["avatarBase64"] = avatarBase64
            }
            db.collection("users").document(uid)
                .update(updates.filterValues { it != null })
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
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
        var path = "posts"
        return try {
            val uid = requireUserId()
            val cleanImageUrl = imageUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
            val cleanVideoUrl = videoUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
            require(compressedImage != null || cleanImageUrl != null || cleanVideoUrl != null) {
                "कृपया फोटो चुनें या सही HTTPS मीडिया लिंक दें।"
            }
            if (compressedImage != null) {
                require(compressedImage.base64.toByteArray(Charsets.UTF_8).size <= ImageCompressor.MAX_BASE64_BYTES) {
                    "फ़ोटो बहुत बड़ी है (650 KB सीमा)।"
                }
            }

            val trimmedCaption = caption.trim().take(500)
            val cleanCategory = category.trim().ifBlank { "रोज़मर्रा" }.take(40)
            val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
            val cleanMusic = if (postType == PostType.REEL) {
                musicTag?.trim()?.takeIf { it.isNotEmpty() }?.take(100)
                    ?: AppConstants.REEL_MUSIC_MOODS.first()
            } else null

            val postRef = db.collection("posts").document()
            val userRef = db.collection("users").document(uid)
            path = postRef.path

            val batch = db.batch()
            var mediaIdStr = ""
            if (compressedImage != null && cleanImageUrl == null) {
                val mediaRef = db.collection("post_media").document()
                mediaIdStr = mediaRef.id
                batch.set(
                    mediaRef,
                    mapOf(
                        "ownerId" to uid,
                        "imageBase64" to compressedImage.base64,
                        "aspectRatio" to compressedImage.aspectRatio.coerceIn(0.45, 2.2),
                        "visibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val postPayload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorUsername" to profile.username.ifBlank { sanitizeUsername(profile.displayName, uid) },
                "authorName" to profile.displayName.ifBlank { "सदस्य" }.take(60),
                "authorAvatarBase64" to profile.avatarBase64?.takeIf { it.isNotBlank() },
                "authorPhotoUrl" to profile.photoUrl?.takeIf { it.isNotBlank() },
                "postType" to postType.name,
                "caption" to trimmedCaption,
                "category" to cleanCategory,
                "location" to cleanLocation,
                "musicTag" to cleanMusic,
                "hashtags" to AppConstants.extractHashtags(trimmedCaption),
                "mediaId" to mediaIdStr.takeIf { it.isNotEmpty() },
                "imageUrl" to cleanImageUrl,
                "videoUrl" to cleanVideoUrl,
                "visibility" to "PUBLIC",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            batch.set(postRef, postPayload)
            batch.update(
                userRef,
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun editPost(
        postId: String,
        caption: String,
        category: String,
        location: String?,
        musicTag: String?
    ): Result<Unit> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            val cleanCaption = caption.trim().take(500)
            val cleanCategory = category.trim().ifBlank { "रोज़मर्रा" }.take(40)
            val updates = mutableMapOf<String, Any?>(
                "caption" to cleanCaption,
                "category" to cleanCategory,
                "hashtags" to AppConstants.extractHashtags(cleanCaption),
                "location" to (location?.trim()?.take(100) ?: ""),
                "musicTag" to (musicTag?.trim()?.take(100) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(postId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePost(post: Post): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            require(post.authorId == uid) { "आप केवल अपनी पोस्ट हटा सकते हैं।" }
            val batch = db.batch()
            batch.delete(db.collection("posts").document(post.id))
            if (post.mediaId.isNotBlank()) {
                batch.delete(db.collection("post_media").document(post.mediaId))
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "postsCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createStory(
        profile: UserProfile,
        imageBase64: String?,
        imageUrl: String?,
        caption: String?
    ): Result<String> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val cleanUrl = imageUrl?.trim()?.takeIf { AppConstants.isValidHttpsUrl(it) }
            val cleanBase64 = if (cleanUrl == null) imageBase64?.takeIf { it.isNotBlank() } else null
            require(cleanUrl != null || cleanBase64 != null) { "कृपया स्टोरी फोटो चुनें।" }
            if (cleanBase64 != null) {
                require(cleanBase64.toByteArray(Charsets.UTF_8).size <= ImageCompressor.MAX_BASE64_BYTES) {
                    "स्टोरी फोटो बहुत बड़ी है।"
                }
            }

            val storyRef = db.collection("stories").document()
            path = storyRef.path
            val payload = mutableMapOf<String, Any?>(
                "authorId" to uid,
                "authorUsername" to profile.username.ifBlank { sanitizeUsername(profile.displayName, uid) },
                "authorName" to profile.displayName.ifBlank { "सदस्य" }.take(60),
                "authorAvatarBase64" to profile.avatarBase64?.takeIf { it.isNotBlank() },
                "authorPhotoUrl" to profile.photoUrl?.takeIf { it.isNotBlank() },
                "imageBase64" to cleanBase64,
                "imageUrl" to cleanUrl,
                "caption" to caption?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                "visibility" to "PUBLIC",
                "expiresAtMillis" to (System.currentTimeMillis() + 86_400_000L),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            storyRef.set(payload).await()
            Result.success(storyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleLike(
        post: Post,
        actor: UserProfile,
        currentlyLiked: Boolean
    ): Result<Boolean> {
        val path = "posts/${post.id}/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(postRef, mapOf("likesCount" to FieldValue.increment(-1L)))
            } else {
                batch.set(
                    likeRef,
                    mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(postRef, mapOf("likesCount" to FieldValue.increment(1L)))
            }
            batch.commit().await()
            if (!currentlyLiked && post.authorId != uid) {
                sendNotificationBestEffort(
                    targetUid = post.authorId,
                    actor = actor,
                    type = NotificationType.LIKE,
                    postId = post.id,
                    message = "ने आपकी पोस्ट पसंद की"
                )
            }
            Result.success(!currentlyLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun addComment(
        post: Post,
        profile: UserProfile,
        text: String
    ): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 400) {
                "कमेंट 1 से 400 अक्षरों के बीच होना चाहिए।"
            }
            val postRef = db.collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val payload = mutableMapOf<String, Any?>(
                "postId" to post.id,
                "authorId" to uid,
                "authorUsername" to profile.username.ifBlank { sanitizeUsername(profile.displayName, uid) },
                "authorName" to profile.displayName.ifBlank { "सदस्य" }.take(60),
                "authorAvatarBase64" to profile.avatarBase64?.takeIf { it.isNotBlank() },
                "authorPhotoUrl" to profile.photoUrl?.takeIf { it.isNotBlank() },
                "text" to cleanText,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(postRef, mapOf("commentsCount" to FieldValue.increment(1L)))
            batch.commit().await()
            if (post.authorId != uid) {
                sendNotificationBestEffort(
                    targetUid = post.authorId,
                    actor = profile,
                    type = NotificationType.COMMENT,
                    postId = post.id,
                    message = "ने कमेंट किया: \"${cleanText.take(40)}\""
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteComment(postId: String, commentId: String): Result<Unit> {
        val path = "posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val postRef = db.collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document(commentId)
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(postRef, mapOf("commentsCount" to FieldValue.increment(-1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Boolean> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            val saveRef = db.collection("users").document(uid)
                .collection("saved").document(postId)
            path = saveRef.path
            if (currentlySaved) {
                saveRef.delete().await()
            } else {
                saveRef.set(
                    mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(!currentlySaved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleFollow(
        targetUserId: String,
        actor: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Boolean> {
        val path = "follows/$targetUserId"
        return try {
            val uid = requireUserId()
            require(uid != targetUserId) { "आप स्वयं को फॉलो नहीं कर सकते।" }
            val followDocId = "${uid}_${targetUserId}"
            val followRef = db.collection("follows").document(followDocId)
            val targetRef = db.collection("users").document(targetUserId)
            val selfRef = db.collection("users").document(uid)

            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followRef)
                batch.update(targetRef, mapOf("followersCount" to FieldValue.increment(-1L)))
                batch.update(
                    selfRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "followerId" to uid,
                        "targetId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(targetRef, mapOf("followersCount" to FieldValue.increment(1L)))
                batch.update(
                    selfRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            if (!currentlyFollowing) {
                sendNotificationBestEffort(
                    targetUid = targetUserId,
                    actor = actor,
                    type = NotificationType.FOLLOW,
                    postId = null,
                    message = "ने आपको फॉलो करना शुरू किया"
                )
            }
            Result.success(!currentlyFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleBlock(targetUserId: String, currentlyBlocked: Boolean): Result<Boolean> {
        val path = "blocks/$targetUserId"
        return try {
            val uid = requireUserId()
            require(uid != targetUserId) { "आप स्वयं को ब्लॉक नहीं कर सकते।" }
            val ref = db.collection("blocks").document("${uid}_${targetUserId}")
            if (currentlyBlocked) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "blockerId" to uid,
                        "blockedId" to targetUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(!currentlyBlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        details: String?
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "reporterId" to uid,
                "targetType" to targetType.name,
                "targetId" to targetId,
                "reason" to reason.trim().take(80),
                "details" to details?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("reports").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit> {
        val path = "users/notifications"
        return try {
            val uid = requireUserId()
            val unread = notifications.filter { !it.read }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.take(40).forEach { notif ->
                batch.update(
                    db.collection("users").document(uid)
                        .collection("notifications").document(notif.id),
                    mapOf("read" to true)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendDirectMessage(
        actor: UserProfile,
        otherUserId: String,
        isFollowingOther: Boolean,
        text: String
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            require(uid != otherUserId) { "आप स्वयं को संदेश नहीं भेज सकते।" }
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 1000) {
                "संदेश 1 से 1000 अक्षरों के बीच हो।"
            }
            val participants = listOf(uid, otherUserId).sorted()
            val convId = participants.joinToString("_")
            path = "conversations/$convId"
            val convRef = db.collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            val existing = convRef.get().await()

            val batch = db.batch()
            if (!existing.exists()) {
                val initialStatus = if (isFollowingOther) {
                    ConversationStatus.ACTIVE.name
                } else {
                    ConversationStatus.REQUEST.name
                }
                batch.set(
                    convRef,
                    mapOf(
                        "participantUids" to participants,
                        "initiatedBy" to uid,
                        "status" to initialStatus,
                        "lastMessageText" to cleanText.take(300),
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to cleanText.take(300),
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to convId,
                    "participantUids" to participants,
                    "senderId" to uid,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            sendNotificationBestEffort(
                targetUid = otherUserId,
                actor = actor,
                type = NotificationType.MESSAGE,
                postId = null,
                message = "ने आपको संदेश भेजा: \"${cleanText.take(35)}\""
            )
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun acceptConversationRequest(convId: String): Result<Unit> {
        val path = "conversations/$convId"
        return try {
            requireUserId()
            db.collection("conversations").document(convId).update(
                mapOf(
                    "status" to ConversationStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteConversation(convId: String): Result<Unit> {
        val path = "conversations/$convId"
        return try {
            requireUserId()
            db.collection("conversations").document(convId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendNotificationBestEffort(
        targetUid: String,
        actor: UserProfile,
        type: NotificationType,
        postId: String?,
        message: String
    ) {
        try {
            val payload = mutableMapOf<String, Any?>(
                "actorId" to actor.userId,
                "actorName" to actor.displayName.ifBlank { "सदस्य" }.take(60),
                "actorUsername" to actor.username.ifBlank { sanitizeUsername(actor.displayName, actor.userId) },
                "actorAvatarBase64" to actor.avatarBase64?.takeIf { it.isNotBlank() },
                "actorPhotoUrl" to actor.photoUrl?.takeIf { it.isNotBlank() },
                "type" to type.name,
                "postId" to postId?.takeIf { it.isNotBlank() },
                "message" to message.take(240),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(targetUid)
                .collection("notifications").document()
                .set(payload)
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort side notification should not revert primary action
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
