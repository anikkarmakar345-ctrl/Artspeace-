package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.AppSoundManager
import com.example.ui.theme.LocalSymbolRed

private data class AssistantGuideStep(
    val tabLabel: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val highlights: List<String>
)

/**
 * Interactive first-login Welcome Assistant that greets newly signed-in Google or Guest users
 * with essential guidance about exploring, uploading safely (18+ & copyright), account storage,
 * and customizing Artspace.
 */
@Composable
fun WelcomeAssistantDialog(
    displayName: String,
    isGuestMode: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val greetingName = remember(displayName, isGuestMode) {
        val clean = displayName.trim()
        when {
            clean.isNotBlank() && !clean.equals("Guest Artist", ignoreCase = true) -> clean
            isGuestMode -> "Artist"
            else -> "Artist"
        }
    }

    val steps = remember(isGuestMode) {
        listOf(
            AssistantGuideStep(
                tabLabel = "Explore",
                title = "Discover & Collect Art",
                subtitle = "Artspace is 100% free to discover, collect, and share your creative work.",
                icon = Icons.Outlined.Explore,
                highlights = listOf(
                    "Pick any category on Home to instantly refresh and discover new art.",
                    "Use Explore to search artwork, creators, or trending hashtags.",
                    "Tap the heart to like a post, or tap Bookmark to organize art into custom Collages."
                )
            ),
            AssistantGuideStep(
                tabLabel = "Upload",
                title = "Share Artwork & Stay Safe",
                subtitle = "Simple community rules protect both creators and younger viewers.",
                icon = Icons.Outlined.AddPhotoAlternate,
                highlights = listOf(
                    "Tap the Create tab (+) to share your drawings, photography, or short art reels.",
                    "Only upload your own original work—automatic checks help prevent stolen art.",
                    "Always switch on the 18+ Mature toggle for adult themes so Family Mode stays accurate."
                )
            ),
            AssistantGuideStep(
                tabLabel = "Account",
                title = if (isGuestMode) "Guest Mode Storage Notice" else "Cloud Backup & Age Safety",
                subtitle = if (isGuestMode) {
                    "Your current session stays strictly on this phone."
                } else {
                    "Your creative studio is synced safely with your Google account."
                },
                icon = if (isGuestMode) Icons.Outlined.PhoneAndroid else Icons.Outlined.CloudDone,
                highlights = if (isGuestMode) {
                    listOf(
                        "Guest uploads, likes, and collages are stored locally and lost if you uninstall.",
                        "Open Profile → Settings & Safety anytime to link a Google account for cloud backup.",
                        "18+ posts stay hidden in Family Mode until you sign in and verify age with Google."
                    )
                } else {
                    listOf(
                        "Your profile, uploads, saved posts, and collages stay backed up across reinstalls.",
                        "Tap Verify with Google under Profile → Settings & Safety to manage 18+ Family Mode.",
                        "Use Private Account or Hide Activity in Settings anytime for extra privacy."
                    )
                }
            ),
            AssistantGuideStep(
                tabLabel = "Studio",
                title = "Customize Your Workspace",
                subtitle = "Tailor the look, sound, and reminders to match your creative flow.",
                icon = Icons.Outlined.Palette,
                highlights = listOf(
                    "Switch between Light glass, Dark glass, or Device theme in Profile → Settings.",
                    "Choose a UI Accent Color and Seasonal style that fits your mood.",
                    "Enable peaceful background music, UI sound effects, or custom gallery reminders."
                )
            )
        )
    }

    var currentStep by remember { mutableIntStateOf(0) }
    val activeStep = steps[currentStep]
    val accentRed = LocalSymbolRed.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 460.dp)
                .testTag("onboarding_assistant_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Assistant persona header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_artspace_mark_transparent),
                            contentDescription = "Artspace Assistant",
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = accentRed,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Artspace Assistant",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accentRed
                            )
                        }
                        Text(
                            text = "Welcome, $greetingName!",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            AppSoundManager.playCancel()
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_assistant_skip")
                    ) {
                        Text(
                            text = "Skip",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Quick interactive topic tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    steps.forEachIndexed { index, step ->
                        val selected = index == currentStep
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = if (selected) null else BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    AppSoundManager.playClick()
                                    currentStep = index
                                }
                                .testTag("onboarding_assistant_tab_$index")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "${index + 1}. ${step.tabLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Active step content
                AnimatedContent(
                    targetState = activeStep,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboarding_assistant_step"
                ) { step ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = step.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = step.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                step.highlights.forEach { tip ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircleOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = tip,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Step dots indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { index ->
                        val active = index == currentStep
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                // Navigation controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = {
                                AppSoundManager.playClick()
                                currentStep -= 1
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .weight(0.42f)
                                .testTag("onboarding_assistant_back")
                        ) {
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    val isLast = currentStep == steps.lastIndex
                    Button(
                        onClick = {
                            if (isLast) {
                                AppSoundManager.playAccept()
                                onDismiss()
                            } else {
                                AppSoundManager.playClick()
                                currentStep += 1
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .weight(if (currentStep > 0) 0.58f else 1f)
                            .testTag(if (isLast) "onboarding_assistant_done" else "onboarding_assistant_next")
                    ) {
                        Text(
                            text = if (isLast) "Start Exploring" else "Next Tip",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (!isLast) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
