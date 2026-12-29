package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Post
import com.example.data.PostMedia
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.PostCard
import com.example.ui.components.StoryBubble
import com.example.ui.theme.BrandGradientBrush

@Composable
fun HomeScreen(
    currentUser: UserProfile,
    postsState: UiState<List<Post>>,
    storiesState: UiState<List<Story>>,
    mediaCache: Map<String, PostMedia>,
    likedIds: Set<String>,
    savedIds: Set<String>,
    isDarkTheme: Boolean,
    unreadNotifCount: Int,
    hasMorePosts: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenMessages: () -> Unit,
    onAddStoryClick: () -> Unit,
    onOpenStory: (List<Story>, Int) -> Unit,
    onCreatePostClick: () -> Unit,
    onLoadMedia: (String) -> Unit,
    onCheckLiked: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeToggle: (Post, Boolean) -> Unit,
    onCommentClick: (Post) -> Unit,
    onSaveToggle: (String) -> Unit,
    onEditPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onReportPost: (Post) -> Unit,
    onBlockUser: (String) -> Unit,
    onOpenAiStudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeStories = (storiesState as? UiState.Success)?.data ?: emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Editorial Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "छविग्राम",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    brush = BrandGradientBrush
                )
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onOpenAiStudio,
                modifier = Modifier.testTag("ai_studio_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "AI स्टूडियो (50 मॉडल्स)",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDarkTheme) "लाइट मोड चालू करें" else "डार्क मोड चालू करें",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Box(contentAlignment = Alignment.TopEnd) {
                IconButton(
                    onClick = onOpenActivity,
                    modifier = Modifier.testTag("activity_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = "गतिविधियाँ",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (unreadNotifCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, end = 10.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            IconButton(
                onClick = onOpenMessages,
                modifier = Modifier.testTag("messages_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "संदेश",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Stories Strip
            item(key = "stories_row") {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "own_story_add") {
                        StoryBubble(
                            label = "आपकी स्टोरी",
                            avatarBase64 = currentUser.avatarBase64,
                            photoUrl = currentUser.photoUrl,
                            isOwnAdd = true,
                            hasActiveStory = false,
                            onClick = onAddStoryClick
                        )
                    }
                    itemsIndexed(activeStories, key = { _, story -> story.id }) { index, story ->
                        StoryBubble(
                            label = if (story.authorId == currentUser.userId) "मेरी स्टोरी" else story.authorName.split(" ").first(),
                            avatarBase64 = story.authorAvatarBase64,
                            photoUrl = story.authorPhotoUrl,
                            hasActiveStory = true,
                            onClick = { onOpenStory(activeStories, index) }
                        )
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Feed Content
            when (postsState) {
                is UiState.Loading -> {
                    item(key = "feed_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "feed_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = postsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (postsState.data.isEmpty()) {
                        item(key = "feed_empty") {
                            EmptyFeedCard(onCreatePostClick = onCreatePostClick)
                        }
                    } else {
                        items(postsState.data, key = { it.id }) { post ->
                            LaunchedEffect(post.mediaId) {
                                if (post.mediaId.isNotBlank()) onLoadMedia(post.mediaId)
                            }
                            LaunchedEffect(post.id) {
                                onCheckLiked(post.id)
                            }
                            PostCard(
                                post = post,
                                media = mediaCache[post.mediaId],
                                isLiked = likedIds.contains(post.id),
                                isSaved = savedIds.contains(post.id),
                                isOwnPost = post.authorId == currentUser.userId,
                                onAuthorClick = onAuthorClick,
                                onLikeToggle = { force -> onLikeToggle(post, force) },
                                onCommentClick = { onCommentClick(post) },
                                onSaveToggle = { onSaveToggle(post.id) },
                                onEditClick = { onEditPost(post) },
                                onDeleteClick = { onDeletePost(post) },
                                onReportClick = { onReportPost(post) },
                                onBlockClick = { onBlockUser(post.authorId) }
                            )
                        }
                        if (hasMorePosts || isLoadingMore) {
                            item(key = "load_more_posts") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp, horizontal = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = onLoadMore,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("load_more_posts_button")
                                        ) {
                                            Text("और पोस्ट लोड करें")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFeedCard(onCreatePostClick: () -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_feed_1798389493200)
    } else null

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = R.drawable.img_empty_feed_1798389493200,
                contentDescription = "पहली पोस्ट साझा करें",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            )
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "अपनी पहली छवि साझा करें",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "यात्रा, चाय, कला या दिन के खूबसूरत पल — गैलरी से फोटो चुनें और छविग्राम की पहली कहानी बनाएँ।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onCreatePostClick,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("empty_feed_create_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "पहली पोस्ट बनाएँ",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
