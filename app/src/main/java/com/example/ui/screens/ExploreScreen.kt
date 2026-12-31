package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AppSoundManager
import com.example.model.ArtworkItem
import com.example.model.HashtagHelper
import com.example.model.UiState
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.ArtspaceSearchBar
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import kotlinx.coroutines.delay

@Composable
fun ExploreScreen(
    feedState: UiState<List<ArtworkItem>>,
    savedIds: Set<String>,
    searchQuery: String,
    selectedHashtag: String? = null,
    recentSearches: List<String> = emptyList(),
    onSearchQueryChange: (String) -> Unit,
    onSaveSearch: (String) -> Unit = {},
    onRemoveSearch: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    onSelectHashtag: (String?) -> Unit = {},
    onArtworkClick: (ArtworkItem) -> Unit,
    onToggleSave: (ArtworkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    // Automatically record a search word after a short pause so typed searches always appear
    // under the search bar even if the user doesn't tap the keyboard Search key.
    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.length >= 2) {
            delay(1000L)
            onSaveSearch(trimmed)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Explore",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            ArtspaceSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.search_hint),
                onSearch = {
                    val trimmed = searchQuery.trim()
                    if (trimmed.isNotEmpty()) {
                        onSaveSearch(trimmed)
                        AppSoundManager.playClick()
                    }
                    focusManager.clearFocus()
                }
            )

            // Active hashtag pill (shown only when jumping here from a hashtag on a post)
            AnimatedVisibility(visible = selectedHashtag != null) {
                selectedHashtag?.let { tag ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    AppSoundManager.playClick()
                                    onSelectHashtag(null)
                                }
                                .testTag("explore_active_hashtag_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "#${HashtagHelper.displayCategoryLabel(tag)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear hashtag filter",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Previously searched words directly underneath the search bar
            AnimatedVisibility(visible = recentSearches.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_recent_searches_section")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Previously searched",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    AppSoundManager.playCancel()
                                    onClearSearchHistory()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("explore_clear_recent_searches"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Clear all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        recentSearches.forEachIndexed { idx, term ->
                            val isActive = searchQuery.trim().equals(term, ignoreCase = true)
                            Surface(
                                shape = CircleShape,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isActive) 1.dp else 0.75.dp,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                    }
                                ),
                                modifier = Modifier.testTag("explore_recent_search_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable {
                                                AppSoundManager.playClick()
                                                onSearchQueryChange(term)
                                                onSaveSearch(term)
                                            }
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.History,
                                            contentDescription = null,
                                            tint = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            AppSoundManager.playCancel()
                                            onRemoveSearch(term)
                                        },
                                        modifier = Modifier.testTag("explore_remove_recent_$idx")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove $term from recent searches",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        when (feedState) {
            is UiState.Loading -> LoadingGalleryState("Loading artworks…")
            is UiState.Error -> EmptyGalleryState(
                title = "Could not load gallery",
                subtitle = feedState.message
            )
            is UiState.Success -> {
                val filtered = remember(feedState.data, searchQuery, selectedHashtag) {
                    feedState.data.filter { item ->
                        val tagMatch = selectedHashtag == null || item.hashtags.any { it.equals(selectedHashtag, true) }
                        val q = searchQuery.trim()
                        val tagQuery = q.removePrefix("#")
                        val queryMatch = q.isEmpty() ||
                            item.title.contains(q, true) ||
                            item.category.contains(q, true) ||
                            item.creatorUsername.contains(q, true) ||
                            item.description.contains(q, true) ||
                            (tagQuery.isNotEmpty() && item.hashtags.any { it.contains(tagQuery, true) })
                        tagMatch && queryMatch
                    }
                }

                val isSearching = searchQuery.isNotBlank()
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 14.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("explore_grid")
                ) {
                    if (isSearching) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (filtered.size == 1) {
                                        "1 result for “${searchQuery.trim()}”"
                                    } else {
                                        "${filtered.size} results for “${searchQuery.trim()}”"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            onSearchQueryChange("")
                                            onSelectHashtag(null)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 12.dp)
                                        .testTag("explore_clear_search")
                                )
                            }
                        }
                    } else {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Text(
                                text = if (selectedHashtag != null) {
                                    "#${HashtagHelper.displayCategoryLabel(selectedHashtag)} (${filtered.size})"
                                } else {
                                    "Discover (${filtered.size})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            EmptyGalleryState(
                                title = "No matching artwork",
                                subtitle = "Try a different search word or clear your search."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { artwork ->
                            ArtworkMasonryCard(
                                artwork = artwork,
                                isSaved = artwork.id in savedIds,
                                onClick = {
                                    val trimmed = searchQuery.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onSaveSearch(trimmed)
                                    }
                                    onArtworkClick(artwork)
                                },
                                onToggleSave = { onToggleSave(artwork) }
                            )
                        }
                    }
                }
            }
        }
    }
}
