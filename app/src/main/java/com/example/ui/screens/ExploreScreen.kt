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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AppSoundManager
import com.example.model.ArtworkItem
import com.example.model.HashtagHelper
import com.example.model.UiState
import com.example.ui.components.AdBannerCard
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.ArtspaceSearchBar
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import com.example.ui.components.NativeAdMasonryCard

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
    onShareArtwork: (ArtworkItem) -> Unit = {},
    onDownloadArtwork: (ArtworkItem) -> Unit = {},
    onReportArtwork: (ArtworkItem) -> Unit = {},
    userInterests: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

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
                val allArtworks = feedState.data
                val suggestions = remember(allArtworks, userInterests) {
                    buildExploreSearchSuggestions(allArtworks, userInterests)
                }
                val isSearching = searchQuery.isNotBlank()
                val isShowingResults = isSearching || selectedHashtag != null

                fun runSuggestedSearch(term: String) {
                    AppSoundManager.playClick()
                    onSelectHashtag(null)
                    onSearchQueryChange(term)
                    onSaveSearch(term)
                    focusManager.clearFocus()
                }

                if (!isShowingResults) {
                    LazyColumn(
                        contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("explore_suggestions_list")
                    ) {
                        if (suggestions.isNotEmpty()) {
                            item(key = "explore_quick_suggestions") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Suggested searches",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        itemsIndexed(
                                            items = suggestions,
                                            key = { _, item -> "chip_${item.query}" }
                                        ) { idx, suggestion ->
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                border = BorderStroke(
                                                    0.8.dp,
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(CircleShape)
                                                    .clickable { runSuggestedSearch(suggestion.query) }
                                                    .testTag("explore_suggestion_chip_$idx")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Search,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        text = suggestion.query,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            itemsIndexed(
                                items = suggestions,
                                key = { _, item -> "section_${item.query}" }
                            ) { idx, suggestion ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("explore_suggestion_section_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable { runSuggestedSearch(suggestion.query) }
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                            .testTag("explore_suggestion_header_$idx"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Search,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                            Column {
                                                Text(
                                                    text = suggestion.query,
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${suggestion.totalMatches} ideas · Tap to search",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Search",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                contentDescription = "Search ${suggestion.query}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("explore_suggestion_row_$idx")
                                    ) {
                                        items(
                                            items = suggestion.posts,
                                            key = { art -> "${suggestion.query}_${art.id}" }
                                        ) { artwork ->
                                            ArtworkMasonryCard(
                                                artwork = artwork,
                                                isSaved = artwork.id in savedIds,
                                                fixedImageAspectRatio = 0.80f,
                                                onClick = { onArtworkClick(artwork) },
                                                onToggleSave = { onToggleSave(artwork) },
                                                onShare = { onShareArtwork(artwork) },
                                                onDownload = { onDownloadArtwork(artwork) },
                                                onReport = { onReportArtwork(artwork) },
                                                modifier = Modifier.width(136.dp)
                                            )
                                        }

                                        if (suggestion.totalMatches > suggestion.posts.size) {
                                            item(key = "more_${suggestion.query}") {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    border = BorderStroke(
                                                        0.85.dp,
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .width(116.dp)
                                                        .height(170.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { runSuggestedSearch(suggestion.query) }
                                                        .testTag("explore_suggestion_see_all_$idx")
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(12.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.primaryContainer,
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = Icons.Outlined.Search,
                                                                    contentDescription = "View all ${suggestion.query}",
                                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.height(8.dp))
                                                        Text(
                                                            text = "See all ${suggestion.totalMatches}",
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontWeight = FontWeight.SemiBold
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (idx == 1) {
                                        AdBannerCard(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                            testTag = "explore_suggestions_ad_banner"
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                EmptyGalleryState(
                                    title = "No artworks to explore yet",
                                    subtitle = "Pull down on Home or upload artwork to start discovering."
                                )
                            }
                        }
                    }
                } else {
                    val filtered = remember(allArtworks, searchQuery, selectedHashtag) {
                        allArtworks.filter { item ->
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

                    val matchingChips = remember(suggestions, searchQuery) {
                        val q = searchQuery.trim()
                        if (q.isEmpty()) emptyList()
                        else suggestions.filter {
                            it.query.contains(q, ignoreCase = true) && !it.query.equals(q, ignoreCase = true)
                        }.take(5)
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(visible = matchingChips.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(matchingChips, key = { "match_${it.query}" }) { item ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(
                                            0.75.dp,
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable { runSuggestedSearch(item.query) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = item.query,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 92.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalItemSpacing = 1.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("explore_grid")
                        ) {
                            if (isSearching) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                            } else if (selectedHashtag != null) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        text = "#${HashtagHelper.displayCategoryLabel(selectedHashtag)} (${filtered.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                                val leadResults = filtered.take(3)
                                val moreResults = filtered.drop(3)
                                items(leadResults, key = { it.id }) { artwork ->
                                    ArtworkMasonryCard(
                                        artwork = artwork,
                                        isSaved = artwork.id in savedIds,
                                        onClick = {
                                            onArtworkClick(artwork)
                                        },
                                        onToggleSave = { onToggleSave(artwork) },
                                        onShare = { onShareArtwork(artwork) },
                                        onDownload = { onDownloadArtwork(artwork) },
                                        onReport = { onReportArtwork(artwork) }
                                    )
                                }
                                if (filtered.size >= 3) {
                                    item(key = "explore_results_native_ad") {
                                        NativeAdMasonryCard(
                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                            testTag = "explore_results_native_ad"
                                        )
                                    }
                                }
                                items(moreResults, key = { it.id }) { artwork ->
                                    ArtworkMasonryCard(
                                        artwork = artwork,
                                        isSaved = artwork.id in savedIds,
                                        onClick = {
                                            onArtworkClick(artwork)
                                        },
                                        onToggleSave = { onToggleSave(artwork) },
                                        onShare = { onShareArtwork(artwork) },
                                        onDownload = { onDownloadArtwork(artwork) },
                                        onReport = { onReportArtwork(artwork) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ExploreSearchSuggestion(
    val query: String,
    val posts: List<ArtworkItem>,
    val totalMatches: Int
)

private fun buildExploreSearchSuggestions(items: List<ArtworkItem>, userInterests: Set<String> = emptySet()): List<ExploreSearchSuggestion> {
    if (items.isEmpty()) return emptyList()

    val interestList = userInterests.toList()
    val trendingTagLabels = HashtagHelper.trendingCategories(items, minCount = 5, maxCount = 5)
        .map { it.label }
    val curatedQueries = listOf(
        "One Piece",
        "Dragon Ball",
        "Attack on Titan",
        "Naruto",
        "Demon Slayer",
        "Jujutsu Kaisen",
        "Sketches",
        "Anime Art",
        "Watercolor",
        "Photography",
        "Wallpapers",
        "Digital Paintings",
        "Nature Art",
        "Illustrations",
        "3D & Motion"
    )

    val seenQueries = HashSet<String>()
    val candidates = (interestList + trendingTagLabels + curatedQueries).filter { q ->
        val key = q.trim().lowercase()
        key.isNotEmpty() && seenQueries.add(key)
    }

    val minRequired = if (items.size >= 15) 5 else 1
    val usedLeadIds = HashSet<String>()
    val results = ArrayList<ExploreSearchSuggestion>()

    for (query in candidates) {
        val clean = query.trim().removePrefix("#")
        val matches = items.filter { art ->
            art.category.equals(query, ignoreCase = true) ||
                art.title.contains(clean, ignoreCase = true) ||
                art.description.contains(clean, ignoreCase = true) ||
                art.hashtags.any { it.contains(clean, ignoreCase = true) }
        }
        if (matches.size < minRequired) continue

        val prioritized = matches.sortedWith(
            compareBy<ArtworkItem> { it.id in usedLeadIds }
                .thenByDescending { it.likeCount + it.saveCount }
        )
        val rowPosts = prioritized.take(10)
        rowPosts.take(5).forEach { usedLeadIds.add(it.id) }

        results.add(
            ExploreSearchSuggestion(
                query = query,
                posts = rowPosts,
                totalMatches = matches.size
            )
        )
        if (results.size >= 8) break
    }
    return results
}
