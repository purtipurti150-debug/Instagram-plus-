package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.flow.Flow

interface SocialDataSource {
    fun observePublicUsers(): Flow<List<UserProfile>>
    fun observePosts(pageLimit: Long = 20L): Flow<List<Post>>
    suspend fun fetchPostsPage(
        pageSize: Long = 15L,
        afterCursor: DocumentSnapshot? = null
    ): Result<PostPageResult>
    fun observeStories(): Flow<List<Story>>
    suspend fun cleanupExpiredOwnStories(): Result<Int>
    fun observeSavedPostIds(): Flow<Set<String>>
    fun observeFollowingIds(): Flow<Set<String>>
    fun observeFollowersIds(): Flow<Set<String>>
    fun observeBlockedIds(): Flow<Set<String>>
    fun observeNotifications(): Flow<List<AppNotification>>
    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    fun observeComments(postId: String): Flow<List<PostComment>>
    suspend fun fetchLikedState(postId: String): Result<Boolean>
    suspend fun fetchMedia(mediaId: String): Result<PostMedia>
    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarBase64: String?
    ): Result<Unit>
    suspend fun createPost(
        profile: UserProfile,
        postType: PostType,
        compressedImage: CompressedImageResult?,
        imageUrl: String?,
        videoUrl: String?,
        caption: String,
        category: String,
        location: String?,
        musicTag: String?
    ): Result<String>
    suspend fun editPost(
        postId: String,
        caption: String,
        category: String,
        location: String?,
        musicTag: String?
    ): Result<Unit>
    suspend fun deletePost(post: Post): Result<Unit>
    suspend fun createStory(
        profile: UserProfile,
        imageBase64: String?,
        imageUrl: String?,
        caption: String?
    ): Result<String>
    suspend fun deleteStory(storyId: String): Result<Unit>
    suspend fun toggleLike(
        post: Post,
        actor: UserProfile,
        currentlyLiked: Boolean
    ): Result<Boolean>
    suspend fun addComment(
        post: Post,
        profile: UserProfile,
        text: String
    ): Result<Unit>
    suspend fun deleteComment(postId: String, commentId: String): Result<Unit>
    suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Boolean>
    suspend fun toggleFollow(
        targetUserId: String,
        actor: UserProfile,
        currentlyFollowing: Boolean
    ): Result<Boolean>
    suspend fun toggleBlock(targetUserId: String, currentlyBlocked: Boolean): Result<Boolean>
    suspend fun submitReport(
        targetType: ReportTargetType,
        targetId: String,
        reason: String,
        details: String?
    ): Result<Unit>
    suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit>
    suspend fun sendDirectMessage(
        actor: UserProfile,
        otherUserId: String,
        isFollowingOther: Boolean,
        text: String
    ): Result<String>
    suspend fun acceptConversationRequest(convId: String): Result<Unit>
    suspend fun deleteConversation(convId: String): Result<Unit>
}
