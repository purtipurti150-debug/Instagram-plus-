package com.example.ui.screens

import android.content.Intent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppConstants
import com.example.data.Post
import com.example.data.PostMedia
import com.example.data.PostType
import com.example.ui.components.AvatarView
import com.example.ui.components.DoubleTapHeartOverlay
import com.example.ui.components.PostMediaImage
import com.example.ui.theme.HeartRed
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun ReelsScreen(
    posts: List<Post>,
    mediaCache: Map<String, PostMedia>,
    likedIds: Set<String>,
    savedIds: Set<String>,
    followingIds: Set<String>,
    currentUserId: String,
    onLoadMedia: (String) -> Unit,
    onCheckLiked: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeToggle: (Post, Boolean) -> Unit,
    onCommentClick: (Post) -> Unit,
    onSaveToggle: (String) -> Unit,
    onFollowToggle: (String) -> Unit,
    onReportPost: (Post) -> Unit,
    onDeletePost: (Post) -> Unit,
    onCreateReelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reelItems = remember(posts) {
        val explicitReels = posts.filter { it.resolvedType() == PostType.REEL }
        if (explicitReels.isNotEmpty()) explicitReels else posts
    }

    if (reelItems.isEmpty()) {
        EmptyReelsState(onCreateReelClick = onCreateReelClick, modifier = modifier)
        return
    }

    val pagerState = rememberPagerState(pageCount = { reelItems.size })
    var isMuted by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1, // Preload only active + adjacent page
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val post = reelItems[page]
            val shouldHoldPlayer = abs(pagerState.currentPage - page) <= 1
            val isActive = pagerState.currentPage == page

            LaunchedEffect(post.mediaId) {
                if (post.mediaId.isNotBlank()) onLoadMedia(post.mediaId)
            }
            LaunchedEffect(post.id) { onCheckLiked(post.id) }

            ReelPageItem(
                post = post,
                media = mediaCache[post.mediaId],
                isLiked = likedIds.contains(post.id),
                isSaved = savedIds.contains(post.id),
                isFollowing = followingIds.contains(post.authorId),
                isOwnPost = post.authorId == currentUserId,
                isActive = isActive,
                shouldHoldPlayer = shouldHoldPlayer,
                isMuted = isMuted,
                onToggleMute = { isMuted = !isMuted },
                onAuthorClick = onAuthorClick,
                onLikeToggle = { force -> onLikeToggle(post, force) },
                onCommentClick = { onCommentClick(post) },
                onSaveToggle = { onSaveToggle(post.id) },
                onFollowToggle = { onFollowToggle(post.authorId) },
                onReportClick = { onReportPost(post) },
                onDeleteClick = { onDeletePost(post) }
            )
        }

        // Top header overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "रील्स",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { isMuted = !isMuted },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.38f))
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) "आवाज़ चालू करें" else "आवाज़ बंद करें",
                    tint = Color.White
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ReelPageItem(
    post: Post,
    media: PostMedia?,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isOwnPost: Boolean,
    isActive: Boolean,
    shouldHoldPlayer: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeToggle: (Boolean) -> Unit,
    onCommentClick: () -> Unit,
    onSaveToggle: () -> Unit,
    onFollowToggle: () -> Unit,
    onReportClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val context = LocalContext.current
    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    var manuallyPaused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(post.id, post.hasVideo()) {
                detectTapGestures(
                    onDoubleTap = {
                        heartBurstTrigger++
                        onLikeToggle(true)
                    },
                    onTap = {
                        if (post.hasVideo()) {
                            manuallyPaused = !manuallyPaused
                        }
                    }
                )
            }
    ) {
        if (post.hasVideo() && shouldHoldPlayer) {
            ExoVideoReelPlayer(
                videoUrl = post.videoUrl.orEmpty(),
                isPlaying = isActive && !manuallyPaused,
                isMuted = isMuted,
                modifier = Modifier.fillMaxSize()
            )
            if (manuallyPaused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "चलाएँ",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        } else {
            // Crisp static photo fallback (no fake zoom-pan pretending to be video)
            PostMediaImage(
                imageUrl = post.imageUrl,
                fallbackBase64 = media?.imageBase64,
                contentDescription = post.caption.ifBlank { "रील" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top & bottom contrast scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))))
        )

        DoubleTapHeartOverlay(
            triggerKey = heartBurstTrigger,
            modifier = Modifier.align(Alignment.Center)
        )

        // Right vertical action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { onLikeToggle(false) }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "लाइक",
                        tint = if (isLiked) HeartRed else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    AppConstants.formatHindiCount(post.likesCount),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onCommentClick) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "कमेंट",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    AppConstants.formatHindiCount(post.commentsCount),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(onClick = onSaveToggle) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "सेव",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            IconButton(onClick = {
                val shareText = buildString {
                    append("${post.authorName}: ${post.caption}")
                    if (post.hasVideo()) append("\n${post.videoUrl}")
                    append("\n— छविग्राम रील्स")
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "रील साझा करें"))
            }) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "साझा करें",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            if (isOwnPost) {
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "हटाएँ",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                IconButton(onClick = onReportClick) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "रिपोर्ट करें",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Bottom left info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.8f)
                .padding(start = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clickable { onAuthorClick(post.authorId) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarView(
                        name = post.authorName,
                        avatarBase64 = post.authorAvatarBase64,
                        photoUrl = post.authorPhotoUrl,
                        size = 36.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = post.authorUsername,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (!isOwnPost) {
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
                            .clickable(onClick = onFollowToggle)
                    ) {
                        Text(
                            text = if (isFollowing) "फॉलोइंग" else "फॉलो करें",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = post.musicTag?.takeIf { it.isNotBlank() } ?: AppConstants.REEL_MUSIC_MOODS.first(),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (post.hasVideo()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (manuallyPaused) "रुका हुआ" else "वीडियो",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clickable { onToggleMute() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ExoVideoReelPlayer(
    videoUrl: String,
    isPlaying: Boolean,
    isMuted: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isBuffering by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }

    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }

    LaunchedEffect(isPlaying, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.playWhenReady = isPlaying
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, exoPlayer) {
        while (isPlaying) {
            val dur = exoPlayer.duration
            if (dur > 0L) {
                progress = (exoPlayer.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            delay(250L)
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )
        if (isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
                strokeWidth = 2.5.dp
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.25f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun EmptyReelsState(
    onCreateReelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_reels_1798389513470)
    } else null

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = R.drawable.img_empty_reels_1798389513470,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0x550B0B0F), Color(0xBB0B0B0F))))
        )
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(14.dp))
            Text("रील्स की शुरुआत करें", style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "असली वीडियो URL या पोर्ट्रेट फोटो के साथ अपनी पहली रील साझा करें।",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onCreateReelClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF16121C)),
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(50.dp).testTag("empty_reels_create_button")
            ) {
                Text("पहली रील बनाएँ", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
