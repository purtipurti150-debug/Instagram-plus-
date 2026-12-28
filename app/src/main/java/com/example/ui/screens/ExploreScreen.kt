package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppConstants
import com.example.data.Post
import com.example.data.PostMedia
import com.example.data.PostType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AvatarView
import com.example.ui.components.PostMediaImage

@Composable
fun ExploreScreen(
    postsState: UiState<List<Post>>,
    usersState: UiState<List<UserProfile>>,
    mediaCache: Map<String, PostMedia>,
    onLoadMedia: (String) -> Unit,
    onPostClick: (Post) -> Unit,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AppConstants.EXPLORE_CATEGORIES.first()) }

    val allPosts = (postsState as? UiState.Success)?.data ?: emptyList()
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()

    val filteredPosts by remember(allPosts, searchQuery, selectedCategory) {
        derivedStateOf {
            val q = searchQuery.trim().removePrefix("#").lowercase()
            allPosts.filter { post ->
                val matchesCat = selectedCategory == "सभी" || post.category == selectedCategory
                val matchesQuery = q.isEmpty() ||
                    post.caption.lowercase().contains(q) ||
                    post.authorUsername.lowercase().contains(q) ||
                    post.authorName.lowercase().contains(q) ||
                    (post.location?.lowercase()?.contains(q) == true) ||
                    post.hashtags.any { it.contains(q) }
                matchesCat && matchesQuery
            }
        }
    }

    val matchingUsers by remember(allUsers, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().removePrefix("@").lowercase()
            if (q.isEmpty()) emptyList()
            else allUsers.filter {
                it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }.take(8)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("यूज़र, कैप्शन या #हैशटैग खोजें") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "खोजें"
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "साफ़ करें"
                        )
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
                .testTag("explore_search_input")
        )

        // Category Filter Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AppConstants.EXPLORE_CATEGORIES) { category ->
                val isSelected = selectedCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (matchingUsers.isNotEmpty()) {
                item(span = { GridItemSpan(3) }, key = "matching_users") {
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "सदस्य",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(matchingUsers, key = { it.userId }) { user ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onUserClick(user.userId) }
                                        .padding(vertical = 6.dp)
                                ) {
                                    AvatarView(
                                        name = user.displayName,
                                        avatarBase64 = user.avatarBase64,
                                        photoUrl = user.photoUrl,
                                        size = 52.dp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = user.displayName,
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
            }

            if (filteredPosts.isEmpty()) {
                item(span = { GridItemSpan(3) }, key = "explore_empty") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "कोई पोस्ट नहीं मिली",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "अलग शब्द खोजें या दूसरी श्रेणी चुनें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredPosts, key = { it.id }) { post ->
                    LaunchedEffect(post.mediaId) {
                        if (post.mediaId.isNotBlank()) onLoadMedia(post.mediaId)
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clickable { onPostClick(post) }
                            .testTag("explore_tile_${post.id}")
                    ) {
                        PostMediaImage(
                            imageUrl = post.imageUrl,
                            fallbackBase64 = mediaCache[post.mediaId]?.imageBase64,
                            contentDescription = post.caption.ifBlank { "एक्सप्लोर फोटो" },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (post.resolvedType() == PostType.REEL) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircle,
                                contentDescription = "रील",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
