package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AppSound
import com.example.data.AppAccentPalette
import com.example.data.AppIconOption
import com.example.data.AppSeasonPreference
import com.example.data.AppThemeMode
import com.example.model.AgeSafetyPolicy
import com.example.model.BlockedUser
import com.example.model.ContentReport
import com.example.model.UserProfile
import com.example.notifications.ReminderInterval
import com.example.ui.components.AgeAndFamilyModeCard
import com.example.ui.components.AppIconSelectorCard
import com.example.ui.components.BackgroundMusicCard
import com.example.ui.components.CopyrightStatusCard
import com.example.ui.components.NotificationsCard
import com.example.ui.components.SeasonSelectorCard
import com.example.ui.components.SoundEffectsCard
import com.example.ui.components.ThemeModeSelector
import com.example.ui.components.UiColorSelectorCard
import com.example.ui.components.artspaceSwitchColors

@Composable
fun SettingsSafetyScreen(
    profile: UserProfile?,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    accentPalette: AppAccentPalette = AppAccentPalette.ROSE,
    onAccentPaletteChange: (AppAccentPalette) -> Unit = {},
    selectedAppIcon: AppIconOption = AppIconOption.DEFAULT,
    onSelectAppIcon: (AppIconOption) -> Unit = {},
    seasonPreference: AppSeasonPreference = AppSeasonPreference.AUTO,
    isDarkTheme: Boolean = false,
    onSeasonPreferenceChange: (AppSeasonPreference) -> Unit = {},
    soundEnabled: Boolean = true,
    onToggleSound: (Boolean) -> Unit = {},
    onPreviewSound: (AppSound) -> Unit = {},
    musicEnabled: Boolean = true,
    musicVolume: Float = 0.42f,
    customTrackName: String? = null,
    isLoadingCustomTrack: Boolean = false,
    onToggleMusic: (Boolean) -> Unit = {},
    onMusicVolumeChange: (Float) -> Unit = {},
    onPickCustomAudio: () -> Unit = {},
    onResetCustomAudio: () -> Unit = {},
    notificationsEnabled: Boolean = true,
    hasNotificationPermission: Boolean = true,
    notificationInterval: ReminderInterval = ReminderInterval.EVERY_6_HOURS,
    quietHoursEnabled: Boolean = false,
    lastNotificationAtMs: Long = 0L,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onSelectNotificationInterval: (ReminderInterval) -> Unit = {},
    onToggleQuietHours: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    isGuestMode: Boolean = false,
    blockedUsers: List<BlockedUser>,
    reports: List<ContentReport>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onUpdatePrivacy: (Boolean, Boolean) -> Unit,
    onUpdateAgeAndFamilyMode: (Long, Boolean) -> Unit = { _, _ -> },
    isCheckingGoogleAge: Boolean = false,
    googleAgeCheckMessage: String? = null,
    onCheckAgeWithGoogle: (() -> Unit)? = null,
    onUnblockUser: (BlockedUser) -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onOpenWelcomeAssistant: () -> Unit = {},
    selectedInterests: Set<String> = emptySet(),
    onEditInterests: () -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showGuidelines by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showReportsDialog by remember { mutableStateOf(false) }
    var showDeleteStep1 by remember { mutableStateOf(false) }
    var showDeleteStep2 by remember { mutableStateOf(false) }

    val privateAccount = profile?.privateAccount ?: false
    val hideActivity = profile?.hideActivity ?: false
    val birthYear = profile?.birthYear ?: 0L
    val ageVerificationSource = profile?.ageVerificationSource ?: AgeSafetyPolicy.SOURCE_UNSET
    val familyMode = profile?.familyMode ?: true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Settings & Safety",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance / Theme section
            SectionLabel("Appearance")
            ThemeModeSelector(
                selectedMode = themeMode,
                onSelectMode = onThemeModeChange
            )
            UiColorSelectorCard(
                selectedPalette = accentPalette,
                isDark = isDarkTheme,
                onSelectPalette = onAccentPaletteChange
            )
            AppIconSelectorCard(
                selectedIcon = selectedAppIcon,
                onSelectIcon = onSelectAppIcon
            )
            SeasonSelectorCard(
                selectedPreference = seasonPreference,
                isDark = isDarkTheme,
                onSelectPreference = onSeasonPreferenceChange
            )

            // Sound & Music section
            SectionLabel("Sound & Music")
            BackgroundMusicCard(
                musicEnabled = musicEnabled,
                musicVolume = musicVolume,
                customTrackName = customTrackName,
                isLoadingCustomTrack = isLoadingCustomTrack,
                onToggleMusic = onToggleMusic,
                onVolumeChange = onMusicVolumeChange,
                onPickCustomAudio = onPickCustomAudio,
                onResetCustomAudio = onResetCustomAudio
            )
            SoundEffectsCard(
                soundEnabled = soundEnabled,
                onToggleSound = onToggleSound,
                onPreviewSound = onPreviewSound
            )

            // Notifications section
            SectionLabel("Notifications")
            NotificationsCard(
                notificationsEnabled = notificationsEnabled,
                hasSystemPermission = hasNotificationPermission,
                selectedInterval = notificationInterval,
                quietHoursEnabled = quietHoursEnabled,
                lastSentAtMs = lastNotificationAtMs,
                unreadNotificationCount = unreadNotificationCount,
                onOpenNotifications = onOpenNotifications,
                onToggleNotifications = onToggleNotifications,
                onSelectInterval = onSelectNotificationInterval,
                onToggleQuietHours = onToggleQuietHours,
                onRequestPermission = onRequestNotificationPermission,
                onOpenSystemSettings = onOpenNotificationSettings,
                onSendPreview = onSendTestNotification
            )

            // Age & Family Mode section
            SectionLabel("Age & Family Mode")
            AgeAndFamilyModeCard(
                birthYear = birthYear,
                ageVerificationSource = ageVerificationSource,
                familyMode = familyMode,
                isGuestMode = isGuestMode,
                isCheckingGoogleAge = isCheckingGoogleAge,
                googleAgeCheckMessage = googleAgeCheckMessage,
                onCheckAgeWithGoogle = onCheckAgeWithGoogle,
                onToggleFamilyMode = { nextFamilyMode ->
                    onUpdateAgeAndFamilyMode(birthYear, nextFamilyMode)
                }
            )

            // Privacy section
            SectionLabel("Privacy Settings")
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrivacyToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Private Account",
                        subtitle = "Keep profile preferences limited to your signed-in account.",
                        checked = privateAccount,
                        tag = "toggle_private_account",
                        onCheckedChange = { onUpdatePrivacy(it, hideActivity) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacyToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Hide Activity",
                        subtitle = "Keep your likes and saved bookmarks private.",
                        checked = hideActivity,
                        tag = "toggle_hide_activity",
                        onCheckedChange = { onUpdatePrivacy(privateAccount, it) }
                    )
                }
            }

            // Safety & Moderation section
            SectionLabel("Safety & Moderation")
            CopyrightStatusCard(
                strikes = profile?.copyrightStrikes ?: 0L,
                lastMatchTitle = profile?.lastCopyrightMatchTitle.orEmpty(),
                lastMatchCreator = profile?.lastCopyrightMatchCreator.orEmpty()
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsRowItem(
                        icon = Icons.Outlined.Block,
                        title = "Blocked Users",
                        subtitle = if (blockedUsers.isEmpty()) "No blocked creators" else "${blockedUsers.size} blocked",
                        tag = "settings_blocked_users",
                        onClick = { showBlockedDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(
                        icon = Icons.Outlined.Flag,
                        title = "Submitted Reports",
                        subtitle = if (reports.isEmpty()) "No reports submitted" else "${reports.size} report(s)",
                        tag = "settings_submitted_reports",
                        onClick = { showReportsDialog = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(
                        icon = Icons.Outlined.MenuBook,
                        title = "Community Guidelines",
                        subtitle = "100% free, non-commercial, copyright-safe rules",
                        tag = "settings_guidelines",
                        onClick = { showGuidelines = true }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "App Guide Assistant",
                        subtitle = "Quick tour of uploading, 18+ safety, cloud sync & themes",
                        tag = "settings_welcome_assistant",
                        onClick = onOpenWelcomeAssistant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRowItem(
                        icon = Icons.Outlined.Palette,
                        title = "Art Feed Interests",
                        subtitle = if (selectedInterests.isEmpty()) {
                            "Showing all categories (choose up to 3)"
                        } else {
                            selectedInterests.joinToString(", ")
                        },
                        tag = "settings_edit_interests",
                        onClick = onEditInterests
                    )
                }
            }

            // User-facing advertising & family safety notice
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ads & Family Safety",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Artspace stays free to explore through occasional ads. Family Mode restricts ads to General (G) audiences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Account section
            SectionLabel("Account")
            if (isGuestMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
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
                                text = "Guest Account (Not Backed Up)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = "Uninstalling Artspace deletes all guest data. Sign in with Google to save your data in the cloud and keep it after reinstalling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                        )
                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_google_signin_button")
                        ) {
                            Text("Sign in with Google", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGuestMode) "Exit Guest Mode" else "Sign Out",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = { showDeleteStep1 = true },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Outlined.DeleteForever, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGuestMode) "Clear Guest Data" else "Delete Account",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showGuidelines) {
        AlertDialog(
            onDismissRequest = { showGuidelines = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Community Guidelines", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuidelineParagraph("Respect Copyright", "Only upload artwork you created or have clear permission to share freely. Infringing posts can be reported and removed.")
                    GuidelineParagraph("Keep It Safe", "No explicit, hateful, harassing, spam, or misleading content. Posts receiving multiple reports are automatically held for moderation.")
                    GuidelineParagraph("Always Free", "Artspace is a non-commercial community with no subscriptions, ads, creator payouts, or marketplace listings.")
                    GuidelineParagraph("Full Control", "You may edit or delete your own uploads and permanently delete your account at any time.")
                }
            },
            confirmButton = {
                Button(onClick = { showGuidelines = false }) { Text("Understood") }
            }
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Blocked Users", style = MaterialTheme.typography.headlineSmall) },
            text = {
                if (blockedUsers.isEmpty()) {
                    Text("You have not blocked any creators.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blockedUsers.forEach { user ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(user.blockedUsername, style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onUnblockUser(user) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showBlockedDialog = false }) { Text("Done") }
            }
        )
    }

    if (showReportsDialog) {
        AlertDialog(
            onDismissRequest = { showReportsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Submitted Reports", style = MaterialTheme.typography.headlineSmall) },
            text = {
                if (reports.isEmpty()) {
                    Text("You haven't submitted any moderation reports.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        reports.forEach { report ->
                            Column {
                                Text(
                                    text = report.artworkTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "${report.reason} · Status: ${report.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showReportsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteStep1) {
        AlertDialog(
            onDismissRequest = { showDeleteStep1 = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(
                    text = if (isGuestMode) "Clear all guest data?" else "Delete your account?",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = if (isGuestMode) {
                        "This permanently removes your local guest profile, uploads, likes, saved posts, and comments from this device."
                    } else {
                        "This will permanently delete your profile, uploaded artworks, likes, saved bookmarks, and blocked list. This cannot be undone."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPreviewSound(AppSound.CLICK)
                        showDeleteStep1 = false
                        showDeleteStep2 = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Continue") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onPreviewSound(AppSound.CANCEL)
                        showDeleteStep1 = false
                    }
                ) { Text("Cancel") }
            }
        )
    }

    if (showDeleteStep2) {
        AlertDialog(
            onDismissRequest = {
                onPreviewSound(AppSound.CANCEL)
                showDeleteStep2 = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Final Confirmation", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Are you absolutely sure you want to permanently remove your Artspace account?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPreviewSound(AppSound.DENIED)
                        showDeleteStep2 = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onPreviewSound(AppSound.CANCEL)
                        showDeleteStep2 = false
                    }
                ) { Text("Keep Account") }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun PrivacyToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = artspaceSwitchColors(),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GuidelineParagraph(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
