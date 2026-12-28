package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppConstants
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.ConversationStatus
import com.example.data.UserProfile
import com.example.ui.components.AvatarView

@Composable
fun MessagesScreen(
    currentUserId: String,
    users: List<UserProfile>,
    blockedIds: Set<String>,
    conversations: List<Conversation>,
    activeMessages: List<ChatMessage>,
    initialChatUserId: String? = null,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onCloseConversation: () -> Unit,
    onSendMessage: (otherUserId: String, text: String, onSent: (String) -> Unit) -> Unit,
    onAcceptRequest: (String) -> Unit,
    onDeleteConversation: (String, onDone: () -> Unit) -> Unit,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeOtherUserId by remember(initialChatUserId) { mutableStateOf(initialChatUserId) }
    var activeConvId by remember(initialChatUserId) {
        mutableStateOf(initialChatUserId?.let { AppConstants.conversationIdFor(currentUserId, it) })
    }

    LaunchedEffect(activeConvId) {
        val convId = activeConvId
        if (convId != null) {
            onOpenConversation(convId)
        } else {
            onCloseConversation()
        }
    }

    BackHandler {
        if (activeOtherUserId != null) {
            activeOtherUserId = null
            activeConvId = null
            onCloseConversation()
        } else {
            onCloseConversation()
            onBack()
        }
    }

    val otherUid = activeOtherUserId
    if (otherUid != null) {
        val convId = activeConvId ?: AppConstants.conversationIdFor(currentUserId, otherUid)
        val conversation = conversations.firstOrNull { it.id == convId }
        val otherProfile = users.firstOrNull { it.userId == otherUid }
            ?: UserProfile(
                id = otherUid,
                userId = otherUid,
                displayName = "सदस्य",
                username = "user_${otherUid.take(6).lowercase()}"
            )

        ChatRoomView(
            currentUserId = currentUserId,
            otherUser = otherProfile,
            conversation = conversation,
            messages = activeMessages,
            onBack = {
                activeOtherUserId = null
                activeConvId = null
                onCloseConversation()
            },
            onOpenProfile = { onUserClick(otherUid) },
            onSend = { text, onCleared ->
                onSendMessage(otherUid, text) { createdConvId ->
                    if (activeConvId != createdConvId) {
                        activeConvId = createdConvId
                    }
                    onCleared()
                }
            },
            onAccept = {
                conversation?.let { onAcceptRequest(it.id) }
            },
            onDelete = {
                if (conversation != null) {
                    onDeleteConversation(conversation.id) {
                        activeOtherUserId = null
                        activeConvId = null
                    }
                } else {
                    activeOtherUserId = null
                    activeConvId = null
                }
            },
            modifier = modifier
        )
    } else {
        MessagesInboxView(
            currentUserId = currentUserId,
            users = users.filterNot { it.userId == currentUserId || blockedIds.contains(it.userId) },
            conversations = conversations,
            onBack = {
                onCloseConversation()
                onBack()
            },
            onSelectUser = { uid ->
                activeOtherUserId = uid
                activeConvId = AppConstants.conversationIdFor(currentUserId, uid)
            },
            onSelectConversation = { conv ->
                activeOtherUserId = conv.otherUid(currentUserId)
                activeConvId = conv.id
            },
            modifier = modifier
        )
    }
}

@Composable
private fun MessagesInboxView(
    currentUserId: String,
    users: List<UserProfile>,
    conversations: List<Conversation>,
    onBack: () -> Unit,
    onSelectUser: (String) -> Unit,
    onSelectConversation: (Conversation) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    val activeConvs = remember(conversations) {
        conversations.filter { it.resolvedStatus() == ConversationStatus.ACTIVE }
    }
    val requestConvs = remember(conversations) {
        conversations.filter { it.resolvedStatus() == ConversationStatus.REQUEST }
    }
    val displayedConvs = if (selectedTab == 0) activeConvs else requestConvs

    val filteredUsers by remember(users, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().removePrefix("@").lowercase()
            if (q.isEmpty()) users.take(12)
            else users.filter {
                it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q)
            }.take(12)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("messages_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "वापस जाएँ"
                )
            }
            Text(
                text = "संदेश",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("नया संदेश शुरू करने के लिए खोजें") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "साफ़ करें")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("messages_search_input")
        )

        if (filteredUsers.isNotEmpty()) {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Text(
                    text = if (searchQuery.isBlank()) "नई बातचीत शुरू करें" else "खोजे गए सदस्य",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredUsers, key = { it.userId }) { user ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectUser(user.userId) }
                                .padding(vertical = 6.dp)
                        ) {
                            AvatarView(
                                name = user.displayName,
                                avatarBase64 = user.avatarBase64,
                                photoUrl = user.photoUrl,
                                size = 50.dp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = user.displayName.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("संदेश (${activeConvs.size})") },
                modifier = Modifier.testTag("messages_tab_active")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("रिक्वेस्ट (${requestConvs.size})") },
                modifier = Modifier.testTag("messages_tab_requests")
            )
        }

        if (displayedConvs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (selectedTab == 0) "अभी कोई बातचीत नहीं है" else "कोई नई संदेश रिक्वेस्ट नहीं है",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (selectedTab == 0) {
                            "ऊपर किसी सदस्य को चुनकर अपना पहला निजी संदेश भेजें।"
                        } else {
                            "जिन्हें आप फॉलो नहीं करते, उनके संदेश यहाँ रिक्वेस्ट के रूप में दिखेंगे।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(displayedConvs, key = { it.id }) { conv ->
                    val otherUid = conv.otherUid(currentUserId)
                    val user = users.firstOrNull { it.userId == otherUid }
                    val displayName = user?.displayName ?: "सदस्य"
                    val isIncomingRequest = conv.resolvedStatus() == ConversationStatus.REQUEST &&
                        conv.initiatedBy != currentUserId

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectConversation(conv) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("conversation_row_${conv.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AvatarView(
                            name = displayName,
                            avatarBase64 = user?.avatarBase64,
                            photoUrl = user?.photoUrl,
                            size = 50.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = AppConstants.formatRelativeTimeHindi(conv.updatedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = conv.lastMessageText.ifBlank { "नई बातचीत" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isIncomingRequest) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRoomView(
    currentUserId: String,
    otherUser: UserProfile,
    conversation: Conversation?,
    messages: List<ChatMessage>,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onSend: (text: String, onCleared: () -> Unit) -> Unit,
    onAccept: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isIncomingRequest = conversation != null &&
        conversation.resolvedStatus() == ConversationStatus.REQUEST &&
        conversation.initiatedBy != currentUserId

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "वापस जाएँ"
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenProfile)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarView(
                    name = otherUser.displayName,
                    avatarBase64 = otherUser.avatarBase64,
                    photoUrl = otherUser.photoUrl,
                    size = 38.dp
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = otherUser.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${otherUser.username.ifBlank { "member" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (conversation != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "बातचीत हटाएँ",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item(key = "chat_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${otherUser.displayName} से बातचीत शुरू करने के लिए संदेश लिखें।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (isMine) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMine) 18.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 18.dp
                            ),
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = AppConstants.formatRelativeTimeHindi(msg.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMine) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isIncomingRequest) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${otherUser.displayName} ने आपको संदेश रिक्वेस्ट भेजी है।",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDelete,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("delete_request_button")
                        ) {
                            Text("हटाएँ")
                        }
                        Button(
                            onClick = onAccept,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("accept_request_button")
                        ) {
                            Text("स्वीकार करें")
                        }
                    }
                }
            }
        } else {
            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 1000) draft = it },
                    placeholder = { Text("संदेश लिखें...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSend(trimmed) { draft = "" }
                        }
                    },
                    enabled = draft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "संदेश भेजें",
                        tint = if (draft.trim().isNotEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
