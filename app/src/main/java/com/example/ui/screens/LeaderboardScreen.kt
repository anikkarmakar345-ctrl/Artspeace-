package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.RankedLeaderboardEntry
import com.example.model.UiState
import com.example.model.WeeklyPeriodUtil
import com.example.ui.components.CreatorAvatarCircle
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import com.example.ui.components.bringIntoViewOnFocus

@Composable
fun LeaderboardScreen(
    isGuestMode: Boolean,
    isCurrentWeekSelected: Boolean,
    selectedWeekId: String,
    entriesState: UiState<List<RankedLeaderboardEntry>>,
    isBusy: Boolean,
    onSelectWeekTab: (Boolean) -> Unit,
    onBack: () -> Unit,
    onJoinLeaderboard: (String, () -> Unit) -> Unit,
    onUpdateTagline: (String, String, () -> Unit) -> Unit,
    onLeaveLeaderboard: (String) -> Unit,
    onVote: (RankedLeaderboardEntry) -> Unit,
    onExploreCreator: (String) -> Unit,
    onSignInWithGoogle: () -> Unit
) {
    BackHandler(onBack = onBack)

    val countdown = remember(selectedWeekId) { WeeklyPeriodUtil.resetCountdownLabel() }
    val dateRange = remember(selectedWeekId) { WeeklyPeriodUtil.dateRangeLabel(selectedWeekId) }

    var showJoinDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<RankedLeaderboardEntry?>(null) }
    var confirmLeaveId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("leaderboard_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Weekly Leaderboard",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateRange · Most likes wins #1",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Time until reset",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Week switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = isCurrentWeekSelected,
                onClick = { onSelectWeekTab(true) },
                label = { Text("This Week") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("leaderboard_tab_current")
            )
            FilterChip(
                selected = !isCurrentWeekSelected,
                onClick = { onSelectWeekTab(false) },
                label = { Text("Last Week") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("leaderboard_tab_previous")
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("leaderboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Participation / My Rank card
            if (isCurrentWeekSelected) {
                item(key = "participation_banner") {
                    if (isGuestMode) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = "Join the Weekly Community Ranking",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(
                                    text = "Rankings reset every Monday UTC and count likes across the community. Sign in with Google to participate and vote.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                                )
                                Button(
                                    onClick = onSignInWithGoogle,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("leaderboard_guest_signin_button")
                                ) {
                                    Text("Sign in with Google to Participate")
                                }
                            }
                        }
                    } else if (entriesState is UiState.Success) {
                        val myEntry = entriesState.data.firstOrNull { it.isCurrentUser }
                        if (myEntry == null) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEvents,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Compete This Week",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                text = "Your weekly post likes + direct votes determine your rank. Resets every Monday.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { showJoinDialog = true },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("leaderboard_join_button")
                                    ) {
                                        Icon(Icons.Outlined.EmojiEvents, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Participate This Week", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("leaderboard_my_entry_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "#${myEntry.rank}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "You're participating!",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = "${myEntry.totalLikes} total likes (${myEntry.artworkLikesThisWeek} post · ${myEntry.entry.likeCount} vote)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { editingEntry = myEntry },
                                        modifier = Modifier.testTag("leaderboard_edit_entry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit tagline",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    TextButton(
                                        onClick = { confirmLeaveId = myEntry.entry.id },
                                        modifier = Modifier.testTag("leaderboard_leave_button")
                                    ) {
                                        Text(
                                            text = "Leave",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Rankings body
            when (entriesState) {
                is UiState.Loading -> item(key = "loading") {
                    LoadingGalleryState("Loading weekly rankings…")
                }
                is UiState.Error -> item(key = "error") {
                    EmptyGalleryState(
                        title = "Could not load leaderboard",
                        subtitle = entriesState.message
                    )
                }
                is UiState.Success -> {
                    val ranked = entriesState.data
                    if (ranked.isEmpty() && !isGuestMode) {
                        item(key = "empty") {
                            EmptyGalleryState(
                                title = if (isCurrentWeekSelected) "No participants yet this week" else "No entries recorded last week",
                                subtitle = if (isCurrentWeekSelected) {
                                    "Be the first creator to join this week's leaderboard and collect likes!"
                                } else {
                                    "Switch to This Week to join the current ranking."
                                }
                            )
                        }
                    } else if (ranked.isNotEmpty()) {
                        val topThree = ranked.take(3)
                        item(key = "podium") {
                            WeeklyPodiumSection(
                                topEntries = topThree,
                                canVote = isCurrentWeekSelected && !isGuestMode,
                                onVote = onVote,
                                onCreatorClick = { onExploreCreator(it.entry.username) }
                            )
                        }

                        val remaining = ranked.drop(3)
                        if (remaining.isNotEmpty()) {
                            item(key = "more_header") {
                                Text(
                                    text = "More Creators",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                                )
                            }
                            items(remaining, key = { it.entry.id }) { item ->
                                RankedCreatorRow(
                                    ranked = item,
                                    canVote = isCurrentWeekSelected && !isGuestMode,
                                    onVote = { onVote(item) },
                                    onClick = { onExploreCreator(item.entry.username) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "rules_footer") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = "How voting works: Rankings reset every Monday at 00:00 UTC. Every like on a participant's artworks published this week plus direct leaderboard heart votes count toward their #1 spot. Always free and community-driven.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }

    if (showJoinDialog) {
        TaglineDialog(
            title = "Join This Week",
            initialTagline = "",
            confirmLabel = "Join Leaderboard",
            onDismiss = { showJoinDialog = false },
            onConfirm = { tagline ->
                onJoinLeaderboard(tagline) { showJoinDialog = false }
            }
        )
    }

    editingEntry?.let { entry ->
        TaglineDialog(
            title = "Update Entry Note",
            initialTagline = entry.entry.tagline,
            confirmLabel = "Save",
            onDismiss = { editingEntry = null },
            onConfirm = { tagline ->
                onUpdateTagline(entry.entry.id, tagline) { editingEntry = null }
            }
        )
    }

    confirmLeaveId?.let { entryId ->
        AlertDialog(
            onDismissRequest = { confirmLeaveId = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Leave Leaderboard?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Your entry and direct votes for this week will be removed. You can rejoin anytime.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLeaveLeaderboard(entryId)
                        confirmLeaveId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Leave") }
            },
            dismissButton = {
                OutlinedButton(onClick = { confirmLeaveId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WeeklyPodiumSection(
    topEntries: List<RankedLeaderboardEntry>,
    canVote: Boolean,
    onVote: (RankedLeaderboardEntry) -> Unit,
    onCreatorClick: (RankedLeaderboardEntry) -> Unit
) {
    val first = topEntries.getOrNull(0)
    val second = topEntries.getOrNull(1)
    val third = topEntries.getOrNull(2)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        if (second != null) {
            PodiumCard(
                ranked = second,
                isFirst = false,
                canVote = canVote,
                onVote = { onVote(second) },
                onClick = { onCreatorClick(second) },
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        if (first != null) {
            PodiumCard(
                ranked = first,
                isFirst = true,
                canVote = canVote,
                onVote = { onVote(first) },
                onClick = { onCreatorClick(first) },
                modifier = Modifier.weight(1.15f)
            )
        }

        if (third != null) {
            PodiumCard(
                ranked = third,
                isFirst = false,
                canVote = canVote,
                onVote = { onVote(third) },
                onClick = { onCreatorClick(third) },
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PodiumCard(
    ranked: RankedLeaderboardEntry,
    isFirst: Boolean,
    canVote: Boolean,
    onVote: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isFirst) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isFirst) 1.5.dp else 0.75.dp,
            color = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (isFirst) 3.dp else 1.dp,
        modifier = modifier
            .testTag("leaderboard_podium_${ranked.rank}")
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (isFirst) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isFirst) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "First place",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "#${ranked.rank}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            CreatorAvatar(
                username = ranked.entry.username,
                avatarUrl = ranked.entry.avatarUrl,
                sizeDp = if (isFirst) 60 else 48
            )

            Text(
                text = ranked.entry.username,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Text(
                text = "${ranked.totalLikes} likes",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary
            )

            if (canVote && !ranked.isCurrentUser) {
                IconButton(
                    onClick = onVote,
                    modifier = Modifier.testTag("leaderboard_vote_${ranked.entry.id}")
                ) {
                    Icon(
                        imageVector = if (ranked.hasVoted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (ranked.hasVoted) "Remove vote" else "Vote for ${ranked.entry.username}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RankedCreatorRow(
    ranked: RankedLeaderboardEntry,
    canVote: Boolean,
    onVote: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (ranked.isCurrentUser) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("leaderboard_row_${ranked.rank}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "#${ranked.rank}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(30.dp)
            )

            CreatorAvatar(
                username = ranked.entry.username,
                avatarUrl = ranked.entry.avatarUrl,
                sizeDp = 42
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ranked.entry.username,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ranked.entry.tagline.isNotBlank()) {
                    Text(
                        text = ranked.entry.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${ranked.totalLikes}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "likes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (canVote && !ranked.isCurrentUser) {
                IconButton(
                    onClick = onVote,
                    modifier = Modifier.testTag("leaderboard_vote_${ranked.entry.id}")
                ) {
                    Icon(
                        imageVector = if (ranked.hasVoted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (ranked.hasVoted) "Remove vote" else "Vote for ${ranked.entry.username}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun CreatorAvatar(username: String, avatarUrl: String, sizeDp: Int) {
    CreatorAvatarCircle(
        username = username,
        avatarUrl = avatarUrl,
        size = sizeDp.dp,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest)
    )
}

@Composable
private fun TaglineDialog(
    title: String,
    initialTagline: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var tagline by remember { mutableStateOf(initialTagline) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { if (it.length <= 120) tagline = it },
                    label = { Text("Weekly goal or note (optional)") },
                    placeholder = { Text("e.g., Sharing daily charcoal sketches!") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("${tagline.length}/120") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("leaderboard_tagline_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(tagline.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("leaderboard_confirm_join_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
