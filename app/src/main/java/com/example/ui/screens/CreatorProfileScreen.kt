package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AppSoundManager
import com.example.model.ArtworkItem
import com.example.model.PublicProfile
import com.example.model.TrakerEntry
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.AvatarPreviewDialog
import com.example.ui.components.CreatorAvatarCircle
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.ProfileLinksRow
import com.example.ui.components.SimpleSocialUser
import com.example.ui.components.TrakButton
import com.example.ui.components.TrakUsersListDialog

/**
 * Strictly minimal public creator profile visible to other Artspace members.
 * Exposes ONLY:
 *  - Profile picture (clickable for fullscreen preview)
 *  - Name
 *  - Live Trakers & Traking counts (exact requested labels: "{n} Trakers", "{n} Traking")
 *  - Trak / Traking button
 *  - Published posts grid (filtered by Family Mode)
 * Never displays email, bio, birth year, Family Mode status, saved items, or private settings.
 */
@Composable
fun CreatorProfileScreen(
    creatorId: String,
    fallbackName: String,
    fallbackAvatarUrl: String,
    publicProfile: PublicProfile?,
    trakers: List<TrakerEntry>,
    publishedArtworks: List<ArtworkItem>,
    savedIds: Set<String>,
    isSelf: Boolean,
    isTraking: Boolean,
    selfTrakingCount: Long = 0L,
    onBack: () -> Unit,
    onToggleTrak: (String, String, String) -> Unit,
    onOpenOwnProfile: () -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onArtworkClick: (ArtworkItem) -> Unit,
    onToggleSave: (ArtworkItem) -> Unit,
    onShareArtwork: (ArtworkItem) -> Unit = {},
    onDownloadArtwork: (ArtworkItem) -> Unit = {},
    onReportArtwork: (ArtworkItem) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val displayName = publicProfile?.username?.takeIf { it.isNotBlank() }
        ?: fallbackName.ifBlank { "Creator" }
    val avatarUrl = when {
        publicProfile != null -> publicProfile.avatarUrl
        else -> fallbackAvatarUrl
    }

    // Live count prefers actual subcollection size when larger or when public profile doc doesn't exist yet
    val trakerCount = maxOf(
        publicProfile?.trakerCount ?: 0L,
        trakers.size.toLong()
    )
    val trakingCount = if (isSelf) {
        maxOf(publicProfile?.trakingCount ?: 0L, selfTrakingCount)
    } else {
        publicProfile?.trakingCount ?: 0L
    }

    var showAvatarPreview by remember { mutableStateOf(false) }
    var showTrakersDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimal top navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("creator_profile_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .weight(1f)
            )
        }

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalItemSpacing = 1.dp,
            modifier = Modifier
                .fillMaxSize()
                .testTag("creator_profile_grid")
        ) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Clickable public avatar
                    CreatorAvatarCircle(
                        username = displayName,
                        avatarUrl = avatarUrl,
                        size = 96.dp,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.surfaceContainerLowest),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .testTag("creator_profile_avatar")
                            .clickable {
                                AppSoundManager.playClick()
                                showAvatarPreview = true
                            }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Strictly Name only
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("creator_profile_name")
                    )

                    val creatorLinks = publicProfile?.profileLinks.orEmpty()
                    if (creatorLinks.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        ProfileLinksRow(links = creatorLinks)
                    }

                    Spacer(Modifier.height(14.dp))

                    // Live Traker & Traking counts card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        AppSoundManager.playClick()
                                        showTrakersDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("creator_traker_count")
                            ) {
                                Text(
                                    text = "$trakerCount Trakers",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("creator_traking_count")
                            ) {
                                Text(
                                    text = "$trakingCount Traking",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (isSelf) {
                        OutlinedButton(
                            onClick = {
                                AppSoundManager.playClick()
                                onOpenOwnProfile()
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("creator_view_own_profile_button")
                        ) {
                            Text("Open My Profile", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        TrakButton(
                            isTraking = isTraking,
                            onClick = { onToggleTrak(creatorId, displayName, avatarUrl) },
                            modifier = Modifier.width(180.dp)
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Published Posts (${publishedArtworks.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (publishedArtworks.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyGalleryState(
                        title = "No published posts yet",
                        subtitle = "$displayName hasn't published any visible artwork yet."
                    )
                }
            } else {
                items(publishedArtworks, key = { it.id }) { artwork ->
                    ArtworkMasonryCard(
                        artwork = artwork,
                        isSaved = artwork.id in savedIds,
                        onClick = { onArtworkClick(artwork) },
                        onToggleSave = { onToggleSave(artwork) },
                        onShare = { onShareArtwork(artwork) },
                        onDownload = { onDownloadArtwork(artwork) },
                        onReport = { onReportArtwork(artwork) }
                    )
                }
            }
        }
    }

    if (showAvatarPreview) {
        AvatarPreviewDialog(
            username = displayName,
            avatarUrl = avatarUrl,
            onDismiss = { showAvatarPreview = false }
        )
    }

    if (showTrakersDialog) {
        TrakUsersListDialog(
            title = "$trakerCount Trakers",
            emptyMessage = "No one is Traking $displayName yet. Tap Trak to be the first!",
            users = trakers.map {
                SimpleSocialUser(
                    userId = it.followerUserId,
                    username = it.followerUsername,
                    avatarUrl = it.followerAvatarUrl
                )
            },
            onUserClick = onOpenCreatorProfile,
            onDismiss = { showTrakersDialog = false }
        )
    }
}
