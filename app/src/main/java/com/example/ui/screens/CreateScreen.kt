package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AppConstants
import com.example.data.CompressedImageResult
import com.example.data.PostType
import com.example.ui.components.PostMediaImage
import com.example.ui.theme.BrandGradientBrush
import kotlinx.coroutines.launch

enum class CreateMode(val label: String) {
    PHOTO("पोस्ट"),
    REEL("रील"),
    STORY("स्टोरी")
}

@Composable
fun CreateScreen(
    initialMode: CreateMode = CreateMode.PHOTO,
    isCompressing: Boolean,
    isPublishing: Boolean,
    onCompressImage: suspend (android.content.Context, Uri) -> Result<CompressedImageResult>,
    onPublishPost: (
        postType: PostType,
        compressed: CompressedImageResult?,
        imageUrl: String?,
        videoUrl: String?,
        caption: String,
        category: String,
        location: String,
        musicTag: String,
        onDone: () -> Unit
    ) -> Unit,
    onPublishStory: (
        compressed: CompressedImageResult?,
        imageUrl: String?,
        caption: String,
        onDone: () -> Unit
    ) -> Unit,
    onShowError: (String) -> Unit,
    onPublishedNavigate: (CreateMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var compressedImage by remember { mutableStateOf<CompressedImageResult?>(null) }
    var imageUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var previewVideo by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(AppConstants.POST_CATEGORIES.first()) }
    var location by remember { mutableStateOf("") }
    var musicMood by remember { mutableStateOf(AppConstants.REEL_MUSIC_MOODS.first()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onCompressImage(context, uri)
                    .onSuccess { result -> compressedImage = result }
                    .onFailure { err ->
                        onShowError(err.localizedMessage ?: "फोटो तैयार करने में समस्या आई।")
                    }
            }
        }
    }

    val trimmedImageUrl = imageUrl.trim().takeIf { it.isNotEmpty() }
    val trimmedVideoUrl = videoUrl.trim().takeIf { it.isNotEmpty() }
    val hasValidImageUrl = AppConstants.isValidHttpsUrl(trimmedImageUrl)
    val hasValidVideoUrl = AppConstants.isValidHttpsUrl(trimmedVideoUrl)
    val imageUrlError = trimmedImageUrl != null && !hasValidImageUrl
    val videoUrlError = trimmedVideoUrl != null && !hasValidVideoUrl

    val maxCaptionLen = if (mode == CreateMode.STORY) 160 else 500
    val hasMedia = compressedImage != null || hasValidImageUrl || (mode == CreateMode.REEL && hasValidVideoUrl)
    val canSubmit = hasMedia && !imageUrlError && !(mode == CreateMode.REEL && videoUrlError) && !isCompressing && !isPublishing

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "नया बनाएँ",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Mode Switcher
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CreateMode.entries.forEachIndexed { index, entry ->
                SegmentedButton(
                    selected = mode == entry,
                    onClick = {
                        mode = entry
                        if (caption.length > if (entry == CreateMode.STORY) 160 else 500) {
                            caption = caption.take(160)
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = CreateMode.entries.size
                    ),
                    modifier = Modifier.testTag("create_mode_${entry.name.lowercase()}")
                ) {
                    Text(entry.label)
                }
            }
        }

        // Photo Picker Card
        val previewAspect = when (mode) {
            CreateMode.PHOTO -> 1f
            CreateMode.REEL, CreateMode.STORY -> 0.8f
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(previewAspect)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.5.dp,
                    color = if (compressedImage == null) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(22.dp)
                )
                .clickable(enabled = !isCompressing && !isPublishing) {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                .testTag("pick_photo_card"),
            contentAlignment = Alignment.Center
        ) {
            val currentImg = compressedImage
            when {
                isCompressing -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "फोटो तैयार की जा रही है...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                mode == CreateMode.REEL && previewVideo && hasValidVideoUrl -> {
                    ExoVideoReelPlayer(
                        videoUrl = trimmedVideoUrl.orEmpty(),
                        isPlaying = true,
                        isMuted = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clickable { previewVideo = false }
                    ) {
                        Text(
                            text = "पूर्वावलोकन बंद करें",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                currentImg != null || hasValidImageUrl -> {
                    PostMediaImage(
                        imageUrl = if (hasValidImageUrl) trimmedImageUrl else null,
                        fallbackBase64 = currentImg?.base64,
                        contentDescription = "चुनी गई फोटो",
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "फोटो बदलें",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(BrandGradientBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "फोटो चुनें",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "गैलरी से फोटो चुनें",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when (mode) {
                                CreateMode.PHOTO -> "फ़ीड पोस्ट के लिए साफ तस्वीर चुनें"
                                CreateMode.REEL -> "वर्टिकल रील के लिए पोर्ट्रेट फोटो चुनें"
                                CreateMode.STORY -> "24 घंटे की स्टोरी के लिए पल चुनें"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Optional Storage / CDN HTTPS Image URL
        OutlinedTextField(
            value = imageUrl,
            onValueChange = { if (it.length <= 1000) imageUrl = it },
            label = { Text("HTTPS इमेज लिंक (वैकल्पिक — Storage/CDN)") },
            placeholder = { Text("https://...") },
            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
            isError = imageUrlError,
            supportingText = {
                Text(
                    if (imageUrlError) "कृपया केवल https:// वाला सही लिंक दर्ज करें।"
                    else "बड़ी इमेज के लिए CDN/Storage लिंक प्राथमिकता पाएगा; खाली होने पर फोटो स्वतः संपीड़ित होकर सेव होगी।"
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_image_url_input")
        )

        // Optional Video Stream URL for Reels (Media3 ExoPlayer)
        if (mode == CreateMode.REEL) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = {
                        if (it.length <= 1000) {
                            videoUrl = it
                            if (!AppConstants.isValidHttpsUrl(it)) previewVideo = false
                        }
                    },
                    label = { Text("वीडियो लिंक (HTTPS .mp4/stream — वैकल्पिक)") },
                    placeholder = { Text("https://.../reel.mp4") },
                    leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null) },
                    isError = videoUrlError,
                    supportingText = {
                        Text(
                            if (videoUrlError) "कृपया केवल https:// वाला सही वीडियो लिंक दर्ज करें।"
                            else "वीडियो लिंक देने पर रील Media3 ExoPlayer से असली वीडियो के रूप में चलेगी।"
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_video_url_input")
                )
                if (hasValidVideoUrl) {
                    FilterChip(
                        selected = previewVideo,
                        onClick = { previewVideo = !previewVideo },
                        label = { Text(if (previewVideo) "वीडियो पूर्वावलोकन बंद करें" else "वीडियो पूर्वावलोकन देखें") },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("toggle_video_preview_chip")
                    )
                }
            }
        }

        // Caption field
        OutlinedTextField(
            value = caption,
            onValueChange = { if (it.length <= maxCaptionLen) caption = it },
            label = {
                Text(if (mode == CreateMode.STORY) "स्टोरी संदेश (वैकल्पिक)" else "कैप्शन लिखें (#हैशटैग सहित)")
            },
            placeholder = { Text("इस पल के बारे में कुछ लिखें...") },
            maxLines = 4,
            supportingText = { Text("${caption.length}/$maxCaptionLen") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_caption_input")
        )

        if (mode != CreateMode.STORY) {
            // Category selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "श्रेणी चुनें",
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(
                    contentPadding = PaddingValues(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AppConstants.POST_CATEGORIES) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (mode == CreateMode.PHOTO) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 100) location = it },
                    label = { Text("स्थान (वैकल्पिक)") },
                    placeholder = { Text("जैसे: जयपुर, मुंबई, शिमला") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Music mood selector for Reels
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "रील ऑडियो मूड",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppConstants.REEL_MUSIC_MOODS) { mood ->
                            FilterChip(
                                selected = musicMood == mood,
                                onClick = { musicMood = mood },
                                label = { Text(mood) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }
        }

        // Submit Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (canSubmit) BrandGradientBrush
                    else androidx.compose.ui.graphics.SolidColor(
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
        ) {
            Button(
                onClick = {
                    val img = compressedImage
                    val safeImgUrl = trimmedImageUrl?.takeIf { AppConstants.isValidHttpsUrl(it) }
                    val safeVidUrl = trimmedVideoUrl?.takeIf { AppConstants.isValidHttpsUrl(it) }
                    val finishedMode = mode
                    if (mode == CreateMode.STORY) {
                        onPublishStory(img, safeImgUrl, caption) {
                            compressedImage = null
                            imageUrl = ""
                            caption = ""
                            onPublishedNavigate(finishedMode)
                        }
                    } else {
                        val type = if (mode == CreateMode.REEL) PostType.REEL else PostType.PHOTO
                        onPublishPost(
                            type,
                            img,
                            safeImgUrl,
                            if (type == PostType.REEL) safeVidUrl else null,
                            caption,
                            category,
                            location,
                            musicMood
                        ) {
                            compressedImage = null
                            imageUrl = ""
                            videoUrl = ""
                            previewVideo = false
                            caption = ""
                            location = ""
                            onPublishedNavigate(finishedMode)
                        }
                    }
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("publish_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("साझा हो रहा है...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Text(
                        text = when (mode) {
                            CreateMode.PHOTO -> "पोस्ट साझा करें"
                            CreateMode.REEL -> "रील साझा करें"
                            CreateMode.STORY -> "स्टोरी साझा करें"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
