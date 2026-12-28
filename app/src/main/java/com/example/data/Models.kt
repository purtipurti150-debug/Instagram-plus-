package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class PostType {
    PHOTO, REEL
}

enum class NotificationType {
    LIKE, COMMENT, FOLLOW, MESSAGE
}

enum class ConversationStatus {
    ACTIVE, REQUEST
}

enum class ReportTargetType {
    POST, USER, STORY
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarBase64: String? = null,
    val photoUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String? = null,
    val authorPhotoUrl: String? = null,
    val postType: String = PostType.PHOTO.name,
    val caption: String = "",
    val category: String = "रोज़मर्रा",
    val location: String? = null,
    val musicTag: String? = null,
    val hashtags: List<String> = emptyList(),
    val mediaId: String = "",
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val visibility: String = "PUBLIC",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): PostType =
        PostType.entries.firstOrNull { it.name == postType } ?: PostType.PHOTO

    fun hasVideo(): Boolean = !videoUrl.isNullOrBlank() && videoUrl.startsWith("https://")
}

@Keep
@IgnoreExtraProperties
data class PostMedia(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val imageBase64: String = "",
    val aspectRatio: Double = 1.0,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String? = null,
    val authorPhotoUrl: String? = null,
    val text: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorName: String = "",
    val authorAvatarBase64: String? = null,
    val authorPhotoUrl: String? = null,
    val imageBase64: String? = null,
    val imageUrl: String? = null,
    val caption: String? = null,
    val visibility: String = "PUBLIC",
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserBlock(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorUsername: String = "",
    val actorAvatarBase64: String? = null,
    val actorPhotoUrl: String? = null,
    val type: String = NotificationType.LIKE.name,
    val postId: String? = null,
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): NotificationType =
        NotificationType.entries.firstOrNull { it.name == type } ?: NotificationType.LIKE
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val initiatedBy: String = "",
    val status: String = ConversationStatus.REQUEST.name,
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): ConversationStatus =
        ConversationStatus.entries.firstOrNull { it.name == status } ?: ConversationStatus.REQUEST

    fun otherUid(myUid: String): String =
        participantUids.firstOrNull { it != myUid } ?: ""
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPostRef(
    @DocumentId val id: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object AppConstants {
    val EXPLORE_CATEGORIES = listOf(
        "सभी", "यात्रा", "भोजन", "कला", "प्रकृति", "स्टाइल", "रोज़मर्रा"
    )

    val POST_CATEGORIES = listOf(
        "रोज़मर्रा", "यात्रा", "भोजन", "कला", "प्रकृति", "स्टाइल"
    )

    val REEL_MUSIC_MOODS = listOf(
        "मूल ऑडियो · शांत शाम",
        "लॉ-फ़ी बारिश · वाइब्स",
        "सफ़र की धुन · गिटार",
        "सुबह का संगीत · बांसुरी",
        "रंगीन पल · अपबीट"
    )

    val REPORT_REASONS = listOf(
        "स्पैम या भ्रामक",
        "अनुचित सामग्री",
        "नक़ली खाता",
        "उत्पीड़न या नफ़रत",
        "अन्य कारण"
    )

    fun conversationIdFor(uidA: String, uidB: String): String {
        return listOf(uidA, uidB).sorted().joinToString("_")
    }

    fun isValidHttpsUrl(url: String?): Boolean {
        val clean = url?.trim().orEmpty()
        return clean.startsWith("https://") && clean.length in 10..1000 && !clean.contains(" ")
    }

    fun extractHashtags(caption: String): List<String> {
        val regex = Regex("#([\\p{L}\\p{M}\\p{N}_]{1,30})")
        return regex.findAll(caption)
            .map { it.groupValues[1].lowercase() }
            .distinct()
            .take(15)
            .toList()
    }

    fun formatHindiCount(count: Long): String {
        return when {
            count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
            count >= 10_000L -> String.format("%.1fK", count / 1_000.0)
            count >= 1_000L -> String.format("%,d", count)
            else -> count.toString()
        }
    }

    fun formatRelativeTimeHindi(timestamp: Timestamp?): String {
        if (timestamp == null) return "अभी"
        val nowMs = System.currentTimeMillis()
        val diffSec = ((nowMs - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "अभी"
            diffSec < 3600L -> "${diffSec / 60L} मि. पहले"
            diffSec < 86400L -> "${diffSec / 3600L} घं. पहले"
            diffSec < 604800L -> "${diffSec / 86400L} दिन पहले"
            else -> "${diffSec / 604800L} स. पहले"
        }
    }
}
