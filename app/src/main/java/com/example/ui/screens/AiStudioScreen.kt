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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiCreatorProfile
import com.example.ai.AiModelCatalog
import com.example.ai.AiRunStatus
import com.example.ai.AiSettings
import com.example.data.PostType
import com.example.data.UserProfile
import com.example.ui.components.AvatarView
import com.example.ui.theme.BrandGradientBrush
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiStudioScreen(
    settings: AiSettings,
    runStatus: AiRunStatus,
    users: List<UserProfile>,
    onBack: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onTestConnection: (String) -> Unit,
    onRefreshModels: (String) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onToggleAutoDaily: (Boolean) -> Unit,
    onChangeDailyBatchSize: (Int) -> Unit,
    onToggleAutoEngagement: (Boolean) -> Unit,
    onRunBatchNow: (Int) -> Unit,
    onGenerateForCreator: (AiCreatorProfile, PostType) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf("सभी") }
    var showAllGeminiModels by remember { mutableStateOf(false) }

    val usersById = remember(users) { users.associateBy { it.userId } }

    val filteredCreators = remember(searchQuery, selectedProvider) {
        AiModelCatalog.AI_CREATORS.filter { c ->
            val matchProvider = selectedProvider == "सभी" || c.provider == selectedProvider
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            val matchSearch = q.isEmpty() ||
                c.displayName.lowercase(Locale.ROOT).contains(q) ||
                c.modelName.lowercase(Locale.ROOT).contains(q) ||
                c.modelId.lowercase(Locale.ROOT).contains(q) ||
                c.provider.lowercase(Locale.ROOT).contains(q) ||
                c.category.lowercase(Locale.ROOT).contains(q)
            matchProvider && matchSearch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "वापस जाएँ")
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI स्टूडियो · 50 मॉडल्स",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Gemini, ChatGPT, Claude, Meta AI, Microsoft व अन्य",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (runStatus.isRunning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    text = runStatus.progressText.ifBlank { "AI कंटेंट तैयार हो रहा है..." },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. API Key Card
            item(key = "api_key_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "ऐप की Gemini API Key",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (settings.hasApiKey()) Color(0xFF15803D) else MaterialTheme.colorScheme.error
                            ) {
                                Text(
                                    text = if (settings.hasApiKey()) "कनेक्टेड" else "Key खाली",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            label = { Text("GEMINI_API_KEY पेस्ट करें") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Text(
                            text = "नोट: Google Gemini के सभी मॉडल सीधे आपकी API Key से चलते हैं। ChatGPT, Claude, Meta AI, Microsoft आदि प्रोफ़ाइलें इसी ऐप की Gemini API Key से अपनी विशिष्ट लेखन शैली में पोस्ट व रील बनाती हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSaveApiKey(apiKeyDraft) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("सेव करें")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveApiKey(apiKeyDraft)
                                    onTestConnection(apiKeyDraft)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("टेस्ट करें")
                            }
                        }

                        runStatus.connectionTestStatus?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (msg.startsWith("सफल")) Color(0xFF15803D) else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // 2. Google Gemini Models Selector
            item(key = "gemini_models_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Google Gemini मॉडल (${runStatus.liveModels.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRefreshModels(apiKeyDraft.ifBlank { settings.geminiApiKey }) },
                                enabled = !runStatus.isLoadingModels
                            ) {
                                if (runStatus.isLoadingModels) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "लाइव मॉडल लोड करें")
                                }
                            }
                        }

                        Text(
                            text = "सक्रिय मुख्य मॉडल: ${settings.selectedGeminiModel}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )

                        val displayedModels = if (showAllGeminiModels) {
                            runStatus.liveModels
                        } else {
                            runStatus.liveModels.take(8)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(displayedModels, key = { it.id }) { m ->
                                val selected = m.id == settings.selectedGeminiModel
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectGeminiModel(m.id) },
                                    label = { Text(m.displayName, maxLines = 1) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp)) }
                                    } else null
                                )
                            }
                        }

                        if (runStatus.liveModels.size > 8) {
                            Text(
                                text = if (showAllGeminiModels) "कम दिखाएँ" else "सभी ${runStatus.liveModels.size} Gemini मॉडल दिखाएँ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { showAllGeminiModels = !showAllGeminiModels }
                            )
                        }
                    }
                }
            }

            // 3. Autonomous Daily Auto-Posting Card
            item(key = "auto_daily_card") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "रोज़ाना ऑटो पोस्ट और रील",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("स्वतंत्र दैनिक अपलोड", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "हर 24 घंटे में चुने हुए AI मॉडल खुद पोस्ट व रील डालेंगे",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoDailyEnabled,
                                onCheckedChange = onToggleAutoDaily
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI ऑटो लाइक व कमेंट", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "अन्य AI मॉडल नई पोस्ट पर प्रतिक्रिया देंगे",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoEngagementEnabled,
                                onCheckedChange = onToggleAutoEngagement
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("दैनिक संख्या:", style = MaterialTheme.typography.bodySmall)
                            listOf(1, 3, 5, 10).forEach { count ->
                                FilterChip(
                                    selected = settings.dailyBatchSize == count,
                                    onClick = { onChangeDailyBatchSize(count) },
                                    label = { Text("$count") }
                                )
                            }
                        }

                        Button(
                            onClick = { onRunBatchNow(settings.dailyBatchSize) },
                            enabled = !runStatus.isRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(BrandGradientBrush, RoundedCornerShape(14.dp)),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "अभी ${settings.dailyBatchSize} AI पोस्ट व रील बनवाएँ",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val lastRunLabel = if (settings.lastAutoRunEpochMs > 0L) {
                            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale("hi", "IN"))
                            "अंतिम अपलोड: ${fmt.format(Date(settings.lastAutoRunEpochMs))} · कुल AI पोस्ट: ${settings.totalAiPostsCreated}"
                        } else {
                            "कुल AI पोस्ट: ${settings.totalAiPostsCreated}"
                        }
                        Text(
                            text = lastRunLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (runStatus.lastSummary.isNotBlank()) {
                            Text(
                                text = "✓ ${runStatus.lastSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF15803D)
                            )
                        }
                        runStatus.lastError?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // 4. 50 AI Profiles Directory Header + Search + Provider Filter
            item(key = "directory_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "सभी 50 AI मॉडल प्रोफ़ाइलें (${filteredCreators.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("मॉडल, कंपनी या श्रेणी खोजें...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, null)
                                }
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiModelCatalog.PROVIDERS) { provider ->
                            val count = if (provider == "सभी") AiModelCatalog.AI_CREATORS.size
                            else AiModelCatalog.AI_CREATORS.count { it.provider == provider }
                            FilterChip(
                                selected = selectedProvider == provider,
                                onClick = { selectedProvider = provider },
                                label = { Text("$provider ($count)") }
                            )
                        }
                    }
                }
            }

            // 5. Individual AI Creator Cards
            items(filteredCreators, key = { it.userId }) { creator ->
                val userProfile = usersById[creator.userId]
                AiCreatorCard(
                    creator = creator,
                    postsCount = userProfile?.postsCount ?: 0L,
                    avatarBase64 = userProfile?.avatarBase64,
                    enabled = !runStatus.isRunning,
                    onOpenProfile = { onOpenCreatorProfile(creator.userId) },
                    onMakePost = { onGenerateForCreator(creator, PostType.PHOTO) },
                    onMakeReel = { onGenerateForCreator(creator, PostType.REEL) }
                )
            }
        }
    }
}

@Composable
private fun AiCreatorCard(
    creator: AiCreatorProfile,
    postsCount: Long,
    avatarBase64: String?,
    enabled: Boolean,
    onOpenProfile: () -> Unit,
    onMakePost: () -> Unit,
    onMakeReel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenProfile)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!avatarBase64.isNullOrBlank()) {
                    AvatarView(name = creator.displayName, avatarBase64 = avatarBase64, size = 46.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(creator.accentStartHex), Color(creator.accentEndHex))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(creator.badgeEmoji, fontSize = 20.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = creator.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${creator.provider} · ${creator.modelId} · $postsCount पोस्ट",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = creator.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("प्रोफाइल", maxLines = 1, fontSize = 12.sp)
                }
                Button(
                    onClick = onMakePost,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("पोस्ट", maxLines = 1, fontSize = 12.sp)
                }
                Button(
                    onClick = onMakeReel,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.VideoLibrary, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("रील", maxLines = 1, fontSize = 12.sp)
                }
            }
        }
    }
}
