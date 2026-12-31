package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtworkItem
import com.example.model.TrakerEntry
import com.example.model.TrakingEntry
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.audio.AppSoundManager
import com.example.data.AppThemeMode
import com.example.data.ImageMediaHelper
import com.example.data.LinkSafetyHelper
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.ArtspaceGlassButton
import com.example.ui.components.ArtspacePrimaryButton
import com.example.ui.components.AvatarPreviewDialog
import com.example.ui.components.CopyrightStatusCard
import com.example.ui.components.CreatorAvatarCircle
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import com.example.ui.components.ProfileLinksRow
import com.example.ui.components.SimpleSocialUser
import com.example.ui.components.ThemePickerDialog
import com.example.ui.components.TrakUsersListDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.themeModeIcon

@Composable
fun ProfileScreen(
    profileState: UiState<UserProfile?>,
    userEmail: String,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    isGuestMode: Boolean = false,
    myArtworksState: UiState<List<ArtworkItem>>,
    savedCount: Int,
    trakerCount: Long = 0L,
    trakingCount: Long = 0L,
    myTrakers: List<TrakerEntry> = emptyList(),
    myTraking: List<TrakingEntry> = emptyList(),
    onOpenCreatorProfile: (String) -> Unit = {},
    onEditProfile: (String, String, String, List<String>) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit = {},
    onOpenSettings: () -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onArtworkClick: (ArtworkItem) -> Unit,
    onDeleteArtwork: (ArtworkItem) -> Unit,
    onUploadClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.username?.ifBlank { "Artist" } ?: "Artist"
    val bio = profile?.bio?.ifBlank { "Exploring creativity on Artspace." } ?: "Exploring creativity on Artspace."
    val avatarUrl = profile?.avatarUrl.orEmpty()
    val myArtworks = (myArtworksState as? UiState.Success)?.data.orEmpty()

    var showEditDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAvatarPreview by remember { mutableStateOf(false) }
    var showTrakersDialog by remember { mutableStateOf(false) }
    var showTrakingDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ArtworkItem?>(null) }

    val galleryAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickAvatarPhoto(uri)
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 14.dp,
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_grid")
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                AppSoundManager.playClick()
                                showThemeDialog = true
                            },
                            modifier = Modifier.testTag("quick_theme_button")
                        ) {
                            Icon(
                                imageVector = themeModeIcon(themeMode),
                                contentDescription = "Change theme (${themeMode.label})",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings and safety",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Avatar with little camera button to pick a gallery photo
                Box(
                    modifier = Modifier.size(104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CreatorAvatarCircle(
                        username = displayName,
                        avatarUrl = avatarUrl,
                        size = 92.dp,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.surfaceContainerLowest),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .testTag("profile_avatar")
                            .clickable {
                                AppSoundManager.playClick()
                                showAvatarPreview = true
                            }
                    )

                    IconButton(
                        onClick = {
                            AppSoundManager.playClick()
                            galleryAvatarLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .testTag("change_avatar_camera_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Change profile photo from gallery",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (userEmail.isNotBlank()) {
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                val profileLinks = profile?.profileLinks.orEmpty()
                if (profileLinks.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    ProfileLinksRow(links = profileLinks)
                }

                Spacer(Modifier.height(10.dp))

                val familyOn = AgeSafetyPolicy.isFamilyModeEnforced(profile)
                val isUnder18 = profile != null && AgeSafetyPolicy.isUnder18(profile.birthYear)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (familyOn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        0.75.dp,
                        if (familyOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .testTag("profile_family_mode_pill")
                        .clickable {
                            AppSoundManager.playClick()
                            onOpenSettings()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isUnder18) Icons.Outlined.Lock else Icons.Outlined.FamilyRestroom,
                            contentDescription = null,
                            tint = if (familyOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                isUnder18 -> "Family Mode ON · Under 18"
                                familyOn -> "Family Mode ON · 18+ Hidden"
                                else -> "Family Mode OFF · 18+ Visible"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (familyOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Stats & Edit button card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        AppSoundManager.playClick()
                                        showTrakersDialog = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("profile_traker_count")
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
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        AppSoundManager.playClick()
                                        showTrakingDialog = true
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("profile_traking_count")
                            ) {
                                Text(
                                    text = "$trakingCount Traking",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileStatColumn(label = "Uploads", value = "${myArtworks.size}")
                            ProfileStatColumn(label = "Saved", value = "$savedCount")
                            ArtspaceGlassButton(
                                onClick = { showEditDialog = true },
                                shape = CircleShape,
                                minHeight = 48.dp,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                borderTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("edit_profile_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Edit Profile",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if ((profile?.copyrightStrikes ?: 0L) > 0L) {
                    Spacer(Modifier.height(12.dp))
                    CopyrightStatusCard(
                        strikes = profile?.copyrightStrikes ?: 0L,
                        lastMatchTitle = profile?.lastCopyrightMatchTitle.orEmpty(),
                        lastMatchCreator = profile?.lastCopyrightMatchCreator.orEmpty()
                    )
                }

                if (isGuestMode) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_profile_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Guest Mode · Device Only",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "Your guest profile, uploads, and saved posts stay only on this phone and will be lost if you uninstall the app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                            )
                            ArtspacePrimaryButton(
                                text = "Sign in with Google for Cloud Backup",
                                leadingBadgeText = "G",
                                shape = RoundedCornerShape(16.dp),
                                minHeight = 48.dp,
                                onClick = onSignInWithGoogle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_google_signin_button")
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Artwork",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        when (myArtworksState) {
            is UiState.Loading -> item(span = StaggeredGridItemSpan.FullLine) {
                LoadingGalleryState("Loading your uploads…")
            }
            is UiState.Error -> item(span = StaggeredGridItemSpan.FullLine) {
                EmptyGalleryState(
                    title = "Could not load uploads",
                    subtitle = myArtworksState.message
                )
            }
            is UiState.Success -> {
                if (myArtworks.isEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        EmptyGalleryState(
                            title = "Share your first piece",
                            subtitle = "Upload sketches, photography, digital paintings, and illustrations for the community.",
                            action = {
                                ArtspacePrimaryButton(
                                    text = "Upload Artwork",
                                    leadingIcon = Icons.Outlined.CloudUpload,
                                    shape = CircleShape,
                                    minHeight = 50.dp,
                                    onClick = onUploadClick,
                                    modifier = Modifier.testTag("profile_upload_cta")
                                )
                            }
                        )
                    }
                } else {
                    items(myArtworks, key = { it.id }) { artwork ->
                        ArtworkMasonryCard(
                            artwork = artwork,
                            isSaved = false,
                            onClick = { onArtworkClick(artwork) },
                            onDelete = { pendingDelete = artwork }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialUsername = displayName,
            initialBio = bio,
            initialAvatarUrl = avatarUrl,
            initialLinks = profile?.profileLinks.orEmpty(),
            onPickPhotoFromGallery = {
                AppSoundManager.playClick()
                showEditDialog = false
                galleryAvatarLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showEditDialog = false },
            onSave = { name, newBio, newAvatar, newLinks ->
                onEditProfile(name, newBio, newAvatar, newLinks)
                showEditDialog = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete Artwork?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("Permanently remove \"${target.title}\" from Artspace?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteArtwork(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            selectedMode = themeMode,
            onSelectMode = onThemeModeChange,
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAvatarPreview) {
        AvatarPreviewDialog(
            username = displayName,
            avatarUrl = avatarUrl,
            onChangePhoto = {
                galleryAvatarLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showAvatarPreview = false }
        )
    }

    if (showTrakersDialog) {
        TrakUsersListDialog(
            title = "$trakerCount Trakers",
            emptyMessage = if (isGuestMode) {
                "Sign in with Google so other creators can discover and Trak your profile."
            } else {
                "No one is Traking you yet. Share your art to grow your Trakers!"
            },
            users = myTrakers.map {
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

    if (showTrakingDialog) {
        TrakUsersListDialog(
            title = "$trakingCount Traking",
            emptyMessage = "You aren't Traking anyone yet. Open any post to visit its creator and tap Trak!",
            users = myTraking.map {
                SimpleSocialUser(
                    userId = it.targetUserId,
                    username = it.targetUsername,
                    avatarUrl = it.targetAvatarUrl
                )
            },
            onUserClick = onOpenCreatorProfile,
            onDismiss = { showTrakingDialog = false }
        )
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialUsername: String,
    initialBio: String,
    initialAvatarUrl: String,
    initialLinks: List<String>,
    onPickPhotoFromGallery: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<String>) -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var bio by remember { mutableStateOf(initialBio) }
    var avatarUrl by remember { mutableStateOf(initialAvatarUrl) }
    var profileLinks by remember { mutableStateOf(initialLinks) }
    var linkDraft by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }
    val isGalleryDataUrl = remember(avatarUrl) { ImageMediaHelper.extractAvatarBase64(avatarUrl) != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Edit Profile", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CreatorAvatarCircle(
                        username = username.ifBlank { "A" },
                        avatarUrl = avatarUrl,
                        size = 56.dp,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedButton(
                            onClick = onPickPhotoFromGallery,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_pick_photo_button")
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery Photo", style = MaterialTheme.typography.labelMedium)
                        }
                        if (avatarUrl.isNotBlank()) {
                            TextButton(
                                onClick = { avatarUrl = "" },
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Text("Remove photo", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text(
                    text = "Visible on your posts, comments & leaderboard",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 32) username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("edit_username_input")
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 240) bio = it },
                    label = { Text("Description / Bio") },
                    placeholder = { Text("Tell visitors about your art, style, or story…") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("${bio.length}/240") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("edit_bio_input")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Links (${profileLinks.size}/${LinkSafetyHelper.MAX_PROFILE_LINKS})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    profileLinks.forEachIndexed { idx, link ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = LinkSafetyHelper.extractDisplayDomain(link),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        profileLinks = profileLinks.filterIndexed { i, _ -> i != idx }
                                    },
                                    modifier = Modifier.testTag("remove_profile_link_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove link",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (profileLinks.size < LinkSafetyHelper.MAX_PROFILE_LINKS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = linkDraft,
                                onValueChange = {
                                    if (it.length <= LinkSafetyHelper.MAX_URL_LENGTH) {
                                        linkDraft = it
                                        linkError = null
                                    }
                                },
                                label = { Text("Add website link") },
                                placeholder = { Text("https://portfolio.example") },
                                singleLine = true,
                                isError = linkError != null,
                                supportingText = linkError?.let { msg -> { Text(msg) } },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .bringIntoViewOnFocus()
                                    .testTag("edit_profile_link_input")
                            )
                            IconButton(
                                onClick = {
                                    val normalized = LinkSafetyHelper.normalizeExternalUrlOrNull(linkDraft)
                                    when {
                                        normalized == null || normalized.isEmpty() -> {
                                            linkError = "Enter a valid http(s) URL"
                                        }
                                        profileLinks.any { it.equals(normalized, ignoreCase = true) } -> {
                                            linkError = "Link already added"
                                        }
                                        else -> {
                                            profileLinks = profileLinks + normalized
                                            linkDraft = ""
                                            linkError = null
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .testTag("add_profile_link_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Add link",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                if (!isGalleryDataUrl) {
                    OutlinedTextField(
                        value = avatarUrl,
                        onValueChange = { if (it.length <= 1000) avatarUrl = it },
                        label = { Text("Avatar HTTPS URL (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pendingNormalized = LinkSafetyHelper.normalizeExternalUrlOrNull(linkDraft)
                    val finalLinks = if (!pendingNormalized.isNullOrEmpty() &&
                        profileLinks.size < LinkSafetyHelper.MAX_PROFILE_LINKS &&
                        profileLinks.none { it.equals(pendingNormalized, ignoreCase = true) }
                    ) {
                        profileLinks + pendingNormalized
                    } else {
                        profileLinks
                    }
                    onSave(username.trim(), bio.trim(), avatarUrl.trim(), finalLinks)
                },
                enabled = username.trim().length >= 2 && ImageMediaHelper.isValidAvatarValue(avatarUrl),
                modifier = Modifier.testTag("save_profile_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
