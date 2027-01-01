package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MusicOff
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import com.example.data.AppSeasonPreference
import com.example.model.ArtCategory
import com.example.model.ArtworkItem
import com.example.model.HashtagCategory
import com.example.model.HomeFeedOrdering
import com.example.model.UiState
import com.example.model.WeeklyPeriodUtil
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import com.example.ui.components.SeasonPickerDialog
import com.example.ui.components.SeasonalArtspaceHeading
import com.example.ui.components.SoftPinkHomeAccent
import com.example.ui.components.artspaceGlassPill
import com.example.ui.components.artspaceVibrantGlassPill
import com.example.ui.theme.LocalSymbolRed
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    feedState: UiState<List<ArtworkItem>>,
    savedIds: Set<String>,
    onArtworkClick: (ArtworkItem) -> Unit,
    onToggleSave: (ArtworkItem) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenLeaderboard: () -> Unit = {},
    trendingHashtagCategories: List<HashtagCategory> = emptyList(),
    seasonPreference: AppSeasonPreference = AppSeasonPreference.AUTO,
    isDarkTheme: Boolean = false,
    onSeasonPreferenceChange: (AppSeasonPreference) -> Unit = {},
    musicEnabled: Boolean = true,
    onToggleMusic: () -> Unit = {},
    isRefreshing: Boolean = false,
    refreshVersion: Int = 0,
    onRefresh: () -> Unit = {},
    onCategoryRefresh: () -> Unit = onRefresh,
    onShareArtwork: (ArtworkItem) -> Unit = {},
    onDownloadArtwork: (ArtworkItem) -> Unit = {},
    onReportArtwork: (ArtworkItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ArtCategory?>(null) }
    var selectedHashtag by remember { mutableStateOf<String?>(null) }
    var categorySwitchTick by remember { mutableIntStateOf(0) }
    var showSeasonPicker by remember { mutableStateOf(false) }
    val activeSeason = remember(seasonPreference) { seasonPreference.resolveSeason() }
    val pullToRefreshState = rememberPullToRefreshState()
    val gridState = rememberLazyStaggeredGridState()
    val pageAlpha = remember { Animatable(1f) }
    val todayStartMs = remember(refreshVersion) { HomeFeedOrdering.startOfTodayEpochMs() }
    val isScrolled by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 36
        }
    }
    val isSettled by remember {
        derivedStateOf { !gridState.isScrollInProgress }
    }
    var autoCycleTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isSettled) {
        if (isSettled) {
            delay(2000L)
            while (true) {
                autoCycleTick++
                delay(2200L)
            }
        }
    }

    LaunchedEffect(refreshVersion) {
        if (refreshVersion > 0) {
            gridState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(selectedCategory, selectedHashtag, categorySwitchTick) {
        if (categorySwitchTick > 0 || selectedCategory != null || selectedHashtag != null) {
            gridState.scrollToItem(0)
            pageAlpha.snapTo(0.25f)
            pageAlpha.animateTo(1f, animationSpec = tween(durationMillis = 200))
        }
    }

    val resetLabel = remember { WeeklyPeriodUtil.resetCountdownLabel() }

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (isScrolled) 64.dp else 112.dp)
                        .testTag("home_pull_refresh_indicator")
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_pull_to_refresh")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = pageAlpha.value }
            ) {
            when (feedState) {
                is UiState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 120.dp)
                ) {
                    LoadingGalleryState("Curating your feed…")
                }
                is UiState.Error -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center
                ) {
                    EmptyGalleryState(
                        title = "Gallery temporarily offline",
                        subtitle = feedState.message
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(feedState.data, selectedCategory, selectedHashtag) {
                        feedState.data.filter { item ->
                            val catOk = selectedCategory == null || item.category.equals(selectedCategory!!.label, true)
                            val tagOk = selectedHashtag == null || item.hashtags.any { it.equals(selectedHashtag, true) }
                            catOk && tagOk
                        }
                    }

                    val todayCount = remember(filtered, todayStartMs) {
                        HomeFeedOrdering.countUploadedToday(filtered, todayStartMs)
                    }

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyGalleryState(
                                title = "No artworks found",
                                subtitle = "Be the first creator to share artwork in this category."
                            )
                        }
                    } else {
                        LazyVerticalStaggeredGrid(
                            state = gridState,
                            columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(
                                start = 4.dp,
                                end = 4.dp,
                                top = 112.dp,
                                bottom = 92.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalItemSpacing = 1.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("home_masonry_grid")
                        ) {
                            if (todayCount > 0 || trendingHashtagCategories.isNotEmpty() || selectedCategory == null) {
                                item(key = "home_inline_highlights", span = StaggeredGridItemSpan.FullLine) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    ) {
                                        if (trendingHashtagCategories.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                trendingHashtagCategories.forEach { cat ->
                                                    val isSelected = selectedHashtag.equals(cat.tag, ignoreCase = true)
                                                    Row(
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .artspaceGlassPill(
                                                                shape = CircleShape,
                                                                selected = isSelected,
                                                                shadowElevation = if (isSelected) 8.dp else 4.dp
                                                            )
                                                            .clickable {
                                                                com.example.audio.AppSoundManager.playClick()
                                                                selectedHashtag = if (isSelected) null else cat.tag
                                                                if (!isSelected) selectedCategory = null
                                                                categorySwitchTick++
                                                                onCategoryRefresh()
                                                            }
                                                            .padding(horizontal = 11.dp, vertical = 7.dp)
                                                            .testTag("home_trending_category_${cat.tag}"),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                                            contentDescription = null,
                                                            tint = LocalSymbolRed.current,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "#${cat.label}",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                            ),
                                                            color = when {
                                                                isSelected && isDarkTheme -> SoftPinkHomeAccent
                                                                isSelected -> LocalSymbolRed.current
                                                                isDarkTheme -> Color.White.copy(alpha = 0.92f)
                                                                else -> Color(0xFF1C1C1C)
                                                            },
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .artspaceGlassPill(
                                                        shape = CircleShape,
                                                        selected = false,
                                                        shadowElevation = 6.dp
                                                    )
                                                    .clickable(onClick = onOpenLeaderboard)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                                    .testTag("home_leaderboard_banner"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.EmojiEvents,
                                                    contentDescription = null,
                                                    tint = LocalSymbolRed.current,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Leaderboard · Resets in $resetLabel",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (isDarkTheme) Color.White else Color(0xFF1C1C1C),
                                                    maxLines = 1,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                    contentDescription = "Open leaderboard",
                                                    tint = if (isDarkTheme) Color.White.copy(alpha = 0.78f) else Color(0xFF4E4E4B),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            if (todayCount > 0) {
                                                Row(
                                                    modifier = Modifier
                                                        .artspaceGlassPill(
                                                            shape = CircleShape,
                                                            selected = false,
                                                            shadowElevation = 6.dp
                                                        )
                                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                                        .testTag("home_today_uploads_header"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Schedule,
                                                        contentDescription = null,
                                                        tint = LocalSymbolRed.current,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "$todayCount today",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (isDarkTheme) Color.White else Color(0xFF1C1C1C)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            items(filtered, key = { it.id }) { artwork ->
                                ArtworkMasonryCard(
                                    artwork = artwork,
                                    isSaved = artwork.id in savedIds,
                                    showTodayBadge = HomeFeedOrdering.isUploadedToday(artwork, todayStartMs),
                                    transparentControls = true,
                                    photoCycleTick = autoCycleTick,
                                    onClick = { onArtworkClick(artwork) },
                                    onToggleSave = { onToggleSave(artwork) },
                                    onShare = { onShareArtwork(artwork) },
                                    onDownload = { onDownloadArtwork(artwork) },
                                    onReport = { onReportArtwork(artwork) }
                                )
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Free community gallery · All artworks belong to their creators",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // Scroll-reactive floating header over the masonry grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SeasonalArtspaceHeading(
                        season = activeSeason,
                        isDark = isDarkTheme,
                        baseTextStyle = if (isScrolled) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineLarge
                        },
                        showSubtitle = false,
                        vibrantMode = isScrolled,
                        onSeasonBadgeClick = {
                            com.example.audio.AppSoundManager.playClick()
                            showSeasonPicker = true
                        }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .then(
                            if (isScrolled) {
                                Modifier.artspaceVibrantGlassPill(
                                    shape = CircleShape,
                                    selected = false,
                                    shadowElevation = 12.dp
                                )
                            } else {
                                Modifier.artspaceGlassPill(
                                    shape = CircleShape,
                                    selected = false,
                                    shadowElevation = 10.dp
                                )
                            }
                        )
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = onToggleMusic,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = when {
                                musicEnabled && isDarkTheme -> if (isScrolled) SoftPinkHomeAccent else Color.White
                                musicEnabled -> if (isScrolled) LocalSymbolRed.current else Color(0xFF1C1C1C)
                                isDarkTheme -> Color.White.copy(alpha = 0.55f)
                                else -> Color(0xFF1C1C1C).copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier.testTag("home_music_toggle")
                    ) {
                        Icon(
                            imageVector = if (musicEnabled) {
                                Icons.Outlined.MusicNote
                            } else {
                                Icons.Outlined.MusicOff
                            },
                            contentDescription = if (musicEnabled) "Turn off background music" else "Turn on background music"
                        )
                    }
                    IconButton(
                        onClick = onOpenLeaderboard,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = if (isDarkTheme && isScrolled) SoftPinkHomeAccent else LocalSymbolRed.current
                        ),
                        modifier = Modifier.testTag("home_leaderboard_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EmojiEvents,
                            contentDescription = "Weekly leaderboard"
                        )
                    }
                    IconButton(
                        onClick = {
                            com.example.audio.AppSoundManager.playClick()
                            onOpenExplore()
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = if (isDarkTheme) Color.White else Color(0xFF1C1C1C)
                        ),
                        modifier = Modifier.testTag("home_search_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search in Explore"
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isScrolled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                CategoryChipRow(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { nextCategory ->
                        selectedCategory = nextCategory
                        if (nextCategory != null) selectedHashtag = null
                        categorySwitchTick++
                        onCategoryRefresh()
                    },
                    includeAll = true,
                    transparentStyle = true,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )
            }
        }
    }

    if (showSeasonPicker) {
        SeasonPickerDialog(
            selectedPreference = seasonPreference,
            isDark = isDarkTheme,
            onSelectPreference = onSeasonPreferenceChange,
            onDismiss = { showSeasonPicker = false }
        )
    }
}
