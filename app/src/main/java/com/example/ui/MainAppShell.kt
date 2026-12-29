package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiAutonomousManager
import com.example.ai.AiPreferences
import com.example.ai.AiSettings
import com.example.auth.performSignOut
import com.example.data.LocalSocialRepository
import com.example.data.Post
import com.example.data.PostType
import com.example.data.ReportTargetType
import com.example.data.SocialRepository
import com.example.data.Story
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.components.ActivitySheet
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EditPostSheet
import com.example.ui.components.EditProfileSheet
import com.example.ui.components.PostDetailDialog
import com.example.ui.components.ReportDialog
import com.example.ui.components.StoryViewerDialog
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.CreateMode
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.viewmodel.SocialViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("होम", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    EXPLORE("खोजें", Icons.Rounded.Search, Icons.Outlined.Search, "nav_explore"),
    CREATE("बनाएँ", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    REELS("रील्स", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_reels"),
    PROFILE("प्रोफाइल", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun MainAppShell(
    currentUserId: String,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOutComplete: () -> Unit,
    isLocalMode: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val localRepo = remember(currentUserId, isLocalMode) {
        if (isLocalMode) LocalSocialRepository(context.applicationContext, currentUserId) else null
    }
    val aiPreferences = remember(context) { AiPreferences(context.applicationContext) }
    val aiManager = remember(aiPreferences) { AiAutonomousManager(aiPreferences) }
    val aiSettings by aiPreferences.settingsFlow.collectAsStateWithLifecycle(initialValue = AiSettings())
    val aiRunStatus by aiManager.status.collectAsStateWithLifecycle()

    val viewModel: SocialViewModel = viewModel(
        key = "${currentUserId}_$isLocalMode",
        factory = viewModelFactory {
            initializer {
                val repo = localRepo ?: SocialRepository(context.applicationContext)
                SocialViewModel(
                    currentUserId = currentUserId,
                    repository = repo,
                    isLocalMode = isLocalMode
                )
            }
        }
    )

    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIdsState.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIdsState.collectAsStateWithLifecycle()
    val blockedIds by viewModel.blockedIdsState.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationsState.collectAsStateWithLifecycle()
    val conversations by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMorePosts by viewModel.hasMorePosts.collectAsStateWithLifecycle()
    val mediaCache by viewModel.mediaCache.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val activeCommentPost by viewModel.activeCommentPost.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishing.collectAsStateWithLifecycle()
    val isCompressing by viewModel.isCompressing.collectAsStateWithLifecycle()
    val isUpdatingProfile by viewModel.isUpdatingProfile.collectAsStateWithLifecycle()
    val ownProfileFallback by viewModel.ownProfileFallback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(localRepo) {
        if (localRepo != null) {
            withContext(Dispatchers.Default) {
                localRepo.populateAiAvatars()
            }
            val added = aiManager.maybeRunDailyAutoPosts(localRepo)
            if (added > 0) {
                snackbarHostState.showSnackbar("$added नई AI पोस्ट/रील अपने-आप अपलोड हुईं ✨")
            }
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var createInitialMode by remember { mutableStateOf(CreateMode.PHOTO) }
    var viewingProfileUserId by remember { mutableStateOf<String?>(null) }
    var detailPost by remember { mutableStateOf<Post?>(null) }
    var editingPost by remember { mutableStateOf<Post?>(null) }
    var deletingPost by remember { mutableStateOf<Post?>(null) }
    var reportTarget by remember { mutableStateOf<Triple<ReportTargetType, String, String>?>(null) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showMessages by remember { mutableStateOf(false) }
    var showAiStudio by remember { mutableStateOf(false) }
    var initialChatUserId by remember { mutableStateOf<String?>(null) }
    var storyViewerData by remember { mutableStateOf<Pair<List<Story>, Int>?>(null) }

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val ownProfile = remember(users, ownProfileFallback, currentUserId) {
        viewModel.currentUserProfile(users)
    }
    val unreadNotifCount = remember(notifications) {
        notifications.count { !it.read }
    }

    val openUserProfile: (String) -> Unit = { uid ->
        showMessages = false
        showAiStudio = false
        viewingProfileUserId = if (uid == currentUserId) null else uid
        currentTab = AppTab.PROFILE
    }

    val openMessagesWith: (String?) -> Unit = { uid ->
        showAiStudio = false
        initialChatUserId = uid
        showMessages = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isReelsTab = currentTab == AppTab.REELS && !showMessages && !showAiStudio

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = if (isReelsTab) Color.Black else MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isReelsTab) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !showMessages && !showAiStudio) {
                    NavigationBar(
                        containerColor = if (isReelsTab) Color(0xFF0E0E12) else MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    showMessages = false
                                    showAiStudio = false
                                    if (tab == AppTab.PROFILE) viewingProfileUserId = null
                                    if (tab == AppTab.CREATE) createInitialMode = CreateMode.PHOTO
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = if (isReelsTab && !selected) Color.White.copy(alpha = 0.65f)
                                        else if (isReelsTab) Color.White
                                        else if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        color = if (isReelsTab && !selected) Color.White.copy(alpha = 0.65f)
                                        else if (isReelsTab) Color.White
                                        else if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = if (isReelsTab) Color(0xFF0E0E12) else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected && !showMessages && !showAiStudio,
                                onClick = {
                                    showMessages = false
                                    showAiStudio = false
                                    if (tab == AppTab.PROFILE) viewingProfileUserId = null
                                    if (tab == AppTab.CREATE) createInitialMode = CreateMode.PHOTO
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected && !showMessages && !showAiStudio) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (isReelsTab) Color.Black else MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentWidthModifier = if (currentTab == AppTab.REELS && !showMessages && !showAiStudio) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp)
                    }

                    if (showAiStudio) {
                        AiStudioScreen(
                            settings = aiSettings,
                            runStatus = aiRunStatus,
                            users = users,
                            onBack = { showAiStudio = false },
                            onSaveApiKey = { key ->
                                scope.launch {
                                    aiPreferences.setApiKey(key)
                                    snackbarHostState.showSnackbar("Gemini API Key सेव हो गई!")
                                }
                            },
                            onTestConnection = { key ->
                                scope.launch {
                                    aiManager.testConnection(key, aiSettings.selectedGeminiModel)
                                }
                            },
                            onRefreshModels = { key ->
                                scope.launch {
                                    aiManager.refreshModelsFromApi(key)
                                }
                            },
                            onSelectGeminiModel = { modelId ->
                                scope.launch {
                                    aiPreferences.setSelectedModel(modelId)
                                    snackbarHostState.showSnackbar("मॉडल चुना गया: $modelId")
                                }
                            },
                            onToggleAutoDaily = { enabled ->
                                scope.launch { aiPreferences.setAutoDailyEnabled(enabled) }
                            },
                            onChangeDailyBatchSize = { count ->
                                scope.launch { aiPreferences.setDailyBatchSize(count) }
                            },
                            onToggleAutoEngagement = { enabled ->
                                scope.launch { aiPreferences.setAutoEngagementEnabled(enabled) }
                            },
                            onRunBatchNow = { count ->
                                scope.launch {
                                    if (localRepo != null) {
                                        val added = aiManager.runBatch(localRepo, count)
                                        if (added > 0) {
                                            snackbarHostState.showSnackbar("$added नई AI पोस्ट/रील अपलोड हुईं ✨")
                                        }
                                    } else {
                                        snackbarHostState.showSnackbar("ऑटो-पोस्टिंग अभी लोकल मोड में उपलब्ध है।")
                                    }
                                }
                            },
                            onGenerateForCreator = { creator, postType ->
                                scope.launch {
                                    if (localRepo != null) {
                                        aiManager.generateSingle(localRepo, creator, postType)
                                            .onSuccess { msg -> snackbarHostState.showSnackbar(msg) }
                                            .onFailure { err ->
                                                snackbarHostState.showSnackbar(err.localizedMessage ?: "पोस्ट नहीं बन सकी।")
                                            }
                                    } else {
                                        snackbarHostState.showSnackbar("ऑटो-पोस्टिंग अभी लोकल मोड में उपलब्ध है।")
                                    }
                                }
                            },
                            onOpenCreatorProfile = openUserProfile,
                            modifier = contentWidthModifier
                        )
                    } else if (showMessages) {
                        MessagesScreen(
                            currentUserId = currentUserId,
                            users = users,
                            blockedIds = blockedIds,
                            conversations = conversations,
                            activeMessages = activeMessages,
                            initialChatUserId = initialChatUserId,
                            onBack = {
                                showMessages = false
                                initialChatUserId = null
                            },
                            onOpenConversation = viewModel::openConversation,
                            onCloseConversation = viewModel::closeConversation,
                            onSendMessage = { otherUid, text, onSent ->
                                viewModel.sendDirectMessage(users, otherUid, text, onSent)
                            },
                            onAcceptRequest = viewModel::acceptRequest,
                            onDeleteConversation = viewModel::deleteConversation,
                            onUserClick = openUserProfile,
                            modifier = contentWidthModifier
                        )
                    } else {
                        when (currentTab) {
                            AppTab.HOME -> HomeScreen(
                                currentUser = ownProfile,
                                postsState = postsState,
                                storiesState = storiesState,
                                mediaCache = mediaCache,
                                likedIds = likedIds,
                                savedIds = savedIds,
                                isDarkTheme = isDarkTheme,
                                unreadNotifCount = unreadNotifCount,
                                hasMorePosts = hasMorePosts,
                                isLoadingMore = isLoadingMore,
                                onLoadMore = viewModel::loadMorePosts,
                                onToggleTheme = {
                                    onThemeModeChange(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                                },
                                onOpenActivity = { showActivitySheet = true },
                                onOpenMessages = { openMessagesWith(null) },
                                onAddStoryClick = {
                                    createInitialMode = CreateMode.STORY
                                    currentTab = AppTab.CREATE
                                },
                                onOpenStory = { stories, index ->
                                    storyViewerData = stories to index
                                },
                                onCreatePostClick = {
                                    createInitialMode = CreateMode.PHOTO
                                    currentTab = AppTab.CREATE
                                },
                                onLoadMedia = viewModel::loadMediaIfNeeded,
                                onCheckLiked = viewModel::checkLikedIfNeeded,
                                onAuthorClick = openUserProfile,
                                onLikeToggle = { post, force -> viewModel.toggleLike(post, users, force) },
                                onCommentClick = viewModel::openComments,
                                onSaveToggle = viewModel::toggleSave,
                                onEditPost = { editingPost = it },
                                onDeletePost = { deletingPost = it },
                                onReportPost = {
                                    reportTarget = Triple(ReportTargetType.POST, it.id, "पोस्ट रिपोर्ट करें")
                                },
                                onBlockUser = { uid -> viewModel.toggleBlock(uid) },
                                onOpenAiStudio = { showAiStudio = true },
                                modifier = contentWidthModifier
                            )

                            AppTab.EXPLORE -> ExploreScreen(
                                postsState = postsState,
                                usersState = usersState,
                                mediaCache = mediaCache,
                                onLoadMedia = viewModel::loadMediaIfNeeded,
                                onPostClick = { post ->
                                    if (post.mediaId.isNotBlank()) viewModel.loadMediaIfNeeded(post.mediaId)
                                    viewModel.checkLikedIfNeeded(post.id)
                                    detailPost = post
                                },
                                onUserClick = openUserProfile,
                                modifier = contentWidthModifier
                            )

                            AppTab.CREATE -> CreateScreen(
                                initialMode = createInitialMode,
                                isCompressing = isCompressing,
                                isPublishing = isPublishing,
                                onCompressImage = { ctx, uri ->
                                    viewModel.compressSelectedImage(ctx, uri, isAvatar = false)
                                },
                                onPublishPost = { type, compressed, imgUrl, vidUrl, caption, category, location, musicTag, onDone ->
                                    viewModel.publishPost(
                                        users = users,
                                        postType = type,
                                        compressed = compressed,
                                        imageUrl = imgUrl,
                                        videoUrl = vidUrl,
                                        caption = caption,
                                        category = category,
                                        location = location,
                                        musicTag = musicTag,
                                        onSuccess = onDone
                                    )
                                },
                                onPublishStory = { compressed, imgUrl, caption, onDone ->
                                    viewModel.publishStory(
                                        users = users,
                                        compressed = compressed,
                                        imageUrl = imgUrl,
                                        caption = caption,
                                        onSuccess = onDone
                                    )
                                },
                                onShowError = viewModel::showMessage,
                                onPublishedNavigate = { finishedMode ->
                                    currentTab = when (finishedMode) {
                                        CreateMode.REEL -> AppTab.REELS
                                        CreateMode.PHOTO, CreateMode.STORY -> AppTab.HOME
                                    }
                                },
                                modifier = contentWidthModifier
                            )

                            AppTab.REELS -> ReelsScreen(
                                posts = allPosts,
                                mediaCache = mediaCache,
                                likedIds = likedIds,
                                savedIds = savedIds,
                                followingIds = followingIds,
                                currentUserId = currentUserId,
                                onLoadMedia = viewModel::loadMediaIfNeeded,
                                onCheckLiked = viewModel::checkLikedIfNeeded,
                                onAuthorClick = openUserProfile,
                                onLikeToggle = { post, force -> viewModel.toggleLike(post, users, force) },
                                onCommentClick = viewModel::openComments,
                                onSaveToggle = viewModel::toggleSave,
                                onFollowToggle = { uid -> viewModel.toggleFollow(uid, users) },
                                onReportPost = {
                                    reportTarget = Triple(ReportTargetType.POST, it.id, "रील रिपोर्ट करें")
                                },
                                onDeletePost = { deletingPost = it },
                                onCreateReelClick = {
                                    createInitialMode = CreateMode.REEL
                                    currentTab = AppTab.CREATE
                                },
                                modifier = contentWidthModifier
                            )

                            AppTab.PROFILE -> {
                                val targetUid = viewingProfileUserId ?: currentUserId
                                val targetProfile = if (targetUid == currentUserId) {
                                    ownProfile
                                } else {
                                    users.firstOrNull { it.userId == targetUid } ?: ownProfile
                                }
                                ProfileScreen(
                                    profile = targetProfile,
                                    isOwnProfile = targetUid == currentUserId,
                                    allPosts = allPosts,
                                    savedIds = savedIds,
                                    isFollowing = followingIds.contains(targetUid),
                                    isBlocked = blockedIds.contains(targetUid),
                                    mediaCache = mediaCache,
                                    themeMode = themeMode,
                                    onBack = { viewingProfileUserId = null },
                                    onLoadMedia = viewModel::loadMediaIfNeeded,
                                    onEditProfileClick = { showEditProfile = true },
                                    onFollowToggle = { viewModel.toggleFollow(targetUid, users) },
                                    onMessageClick = { openMessagesWith(targetUid) },
                                    onReportUserClick = {
                                        reportTarget = Triple(ReportTargetType.USER, targetUid, "उपयोगकर्ता रिपोर्ट करें")
                                    },
                                    onToggleBlockClick = {
                                        viewModel.toggleBlock(targetUid) {
                                            if (!blockedIds.contains(targetUid)) {
                                                viewingProfileUserId = null
                                            }
                                        }
                                    },
                                    onPostClick = { post ->
                                        if (post.mediaId.isNotBlank()) viewModel.loadMediaIfNeeded(post.mediaId)
                                        viewModel.checkLikedIfNeeded(post.id)
                                        detailPost = post
                                    },
                                    onThemeModeChange = onThemeModeChange,
                                    onSignOut = {
                                        if (isLocalMode) {
                                            onSignOutComplete()
                                        } else {
                                            performSignOut(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onSignOutComplete = onSignOutComplete
                                            )
                                        }
                                    },
                                    onOpenAiStudio = { showAiStudio = true },
                                    modifier = contentWidthModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Comments Bottom Sheet
    val commentTarget = activeCommentPost
    if (commentTarget != null) {
        val freshPost = allPosts.firstOrNull { it.id == commentTarget.id } ?: commentTarget
        CommentsBottomSheet(
            post = freshPost,
            commentsState = commentsState,
            currentUserId = currentUserId,
            onDismiss = viewModel::closeComments,
            onSendComment = { text, onCleared ->
                viewModel.submitComment(text, users, onCleared)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteComment(freshPost.id, commentId)
            }
        )
    }

    // Full-screen Story Viewer
    val viewer = storyViewerData
    if (viewer != null) {
        StoryViewerDialog(
            stories = viewer.first,
            initialIndex = viewer.second,
            currentUserId = currentUserId,
            onDismiss = { storyViewerData = null },
            onDeleteStory = { storyId -> viewModel.deleteStory(storyId) }
        )
    }

    // Edit Profile Sheet
    if (showEditProfile) {
        EditProfileSheet(
            profile = ownProfile,
            isSaving = isUpdatingProfile,
            onCompressAvatar = { ctx, uri ->
                viewModel.compressSelectedImage(ctx, uri, isAvatar = true)
            },
            onSave = { name, username, bio, avatar ->
                viewModel.updateProfile(name, username, bio, avatar) {
                    showEditProfile = false
                }
            },
            onDismiss = { showEditProfile = false }
        )
    }

    // Activity / Notifications Sheet
    if (showActivitySheet) {
        ActivitySheet(
            notifications = notifications,
            followingIds = followingIds,
            onUserClick = openUserProfile,
            onFollowToggle = { uid -> viewModel.toggleFollow(uid, users) },
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDismiss = { showActivitySheet = false }
        )
    }

    // Explore / Profile Post Detail Dialog
    val openedPost = detailPost
    if (openedPost != null) {
        val freshPost = allPosts.firstOrNull { it.id == openedPost.id } ?: openedPost
        PostDetailDialog(
            post = freshPost,
            media = mediaCache[freshPost.mediaId],
            isLiked = likedIds.contains(freshPost.id),
            isSaved = savedIds.contains(freshPost.id),
            isOwnPost = freshPost.authorId == currentUserId,
            onDismiss = { detailPost = null },
            onAuthorClick = openUserProfile,
            onLikeToggle = { force -> viewModel.toggleLike(freshPost, users, force) },
            onCommentClick = { viewModel.openComments(freshPost) },
            onSaveToggle = { viewModel.toggleSave(freshPost.id) },
            onEditClick = { editingPost = freshPost },
            onDeleteClick = { deletingPost = freshPost },
            onReportClick = {
                reportTarget = Triple(ReportTargetType.POST, freshPost.id, "पोस्ट रिपोर्ट करें")
            },
            onBlockClick = { viewModel.toggleBlock(freshPost.authorId) }
        )
    }

    // Edit Post Sheet
    val postToEdit = editingPost
    if (postToEdit != null) {
        EditPostSheet(
            post = postToEdit,
            onSave = { caption, category, location, musicTag ->
                viewModel.editPost(postToEdit.id, caption, category, location, musicTag) {
                    editingPost = null
                }
            },
            onDismiss = { editingPost = null }
        )
    }

    // Delete Post Confirm Dialog
    val postToDelete = deletingPost
    if (postToDelete != null) {
        DeleteConfirmDialog(
            title = "पोस्ट हटाएँ?",
            message = "क्या आप वाकई इस पोस्ट को स्थायी रूप से हटाना चाहते हैं?",
            onConfirm = {
                viewModel.deletePost(postToDelete) {
                    deletingPost = null
                    if (detailPost?.id == postToDelete.id) detailPost = null
                }
            },
            onDismiss = { deletingPost = null }
        )
    }

    // Report Dialog
    val targetToReport = reportTarget
    if (targetToReport != null) {
        val (type, id, title) = targetToReport
        ReportDialog(
            title = title,
            onSubmit = { reason, details ->
                viewModel.submitReport(type, id, reason, details) {
                    reportTarget = null
                }
            },
            onDismiss = { reportTarget = null }
        )
    }
}
