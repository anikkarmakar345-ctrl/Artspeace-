package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NoAdultContent
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AppSoundManager
import com.example.model.AgeSafetyPolicy
import com.example.ui.theme.LocalSymbolRed

/**
 * Compact 18+ pill badge displayed on mature-rated artwork cards and detail screens.
 */
@Composable
fun MatureContentBadge(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.NoAdultContent,
                contentDescription = "18+ Mature content",
                tint = LocalSymbolRed.current,
                modifier = Modifier.size(if (compact) 11.dp else 14.dp)
            )
            Text(
                text = if (compact) "18+" else "18+ Mature",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Two-option audience rating selector used on Upload and Edit Artwork dialogs.
 * Locks "18+ Mature" for users under 18 or prompts age verification when birth year is unset.
 */
@Composable
fun ContentRatingSelector(
    matureContent: Boolean,
    canUploadMature: Boolean,
    isUnder18: Boolean,
    onSelect: (Boolean) -> Unit,
    onRequestAgeCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Audience Rating",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RatingOptionCard(
                label = "All Ages",
                icon = Icons.Outlined.VerifiedUser,
                selected = !matureContent,
                locked = false,
                testTag = "rating_all_ages_option",
                onClick = {
                    AppSoundManager.playClick()
                    onSelect(false)
                },
                modifier = Modifier.weight(1f)
            )
            RatingOptionCard(
                label = "18+ Mature",
                icon = if (canUploadMature) Icons.Outlined.NoAdultContent else Icons.Outlined.Lock,
                selected = matureContent && canUploadMature,
                locked = !canUploadMature,
                testTag = "rating_mature_option",
                onClick = {
                    if (canUploadMature) {
                        AppSoundManager.playClick()
                        onSelect(true)
                    } else {
                        AppSoundManager.playDenied()
                        onRequestAgeCheck()
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        val helperText = when {
            isUnder18 -> "18+ uploads are restricted. Posts are auto-scanned on upload."
            !canUploadMature -> "Tap 18+ Mature to verify with Google. Posts are auto-scanned on upload."
            matureContent -> "Hidden from users with Family Mode ON and users under 18."
            else -> "Auto-checked for 18+ content on upload · Safe for Family Mode."
        }
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = if (isUnder18 || matureContent) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun RatingOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    locked: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = when {
            selected && label.startsWith("18+") -> MaterialTheme.colorScheme.errorContainer
            selected -> MaterialTheme.colorScheme.primary
            locked -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "rating_option_bg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            selected && label.startsWith("18+") -> MaterialTheme.colorScheme.onErrorContainer
            selected -> MaterialTheme.colorScheme.onPrimary
            locked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "rating_option_fg"
    )
    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = if (selected) {
            if (label.startsWith("18+")) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null
        } else {
            BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * Settings card displaying automatic Google age verification status and Family Mode controls.
 * Family Mode defaults to ON and is locked ON for under-18 or unverified accounts.
 */
@Composable
fun AgeAndFamilyModeCard(
    birthYear: Long,
    ageVerificationSource: String = AgeSafetyPolicy.SOURCE_UNSET,
    familyMode: Boolean,
    isGuestMode: Boolean = false,
    isCheckingGoogleAge: Boolean = false,
    googleAgeCheckMessage: String? = null,
    onCheckAgeWithGoogle: (() -> Unit)? = null,
    onToggleFamilyMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val age = AgeSafetyPolicy.ageFromBirthYear(birthYear)
    val isAdult = AgeSafetyPolicy.isAdult(birthYear)
    val isGoogleVerified = AgeSafetyPolicy.isGoogleVerifiedSource(ageVerificationSource) && age != null
    val effectiveFamilyMode = if (isAdult) familyMode else true

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = if (age != null && !isAdult) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Age Verification",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when {
                            googleAgeCheckMessage != null -> googleAgeCheckMessage
                            isGuestMode -> "Sign in with Google to verify your age automatically."
                            isGoogleVerified && isAdult -> "18+ confirmed automatically by Google"
                            isGoogleVerified && !isAdult -> "Under 18 confirmed by Google · 18+ uploads blocked"
                            isAdult -> "18+ verified · Tap below to re-confirm with Google"
                            age != null -> "Under 18 · 18+ uploads blocked"
                            else -> "Verify automatically with your Google account birthday."
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (age != null && !isAdult) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (!isGuestMode && onCheckAgeWithGoogle != null) {
                    OutlinedButton(
                        onClick = {
                            AppSoundManager.playClick()
                            onCheckAgeWithGoogle()
                        },
                        enabled = !isCheckingGoogleAge,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("google_age_check_button")
                    ) {
                        if (isCheckingGoogleAge) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verifying with Google…")
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isGoogleVerified) "Re-check with Google" else "Verify with Google",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (isAdult) {
                            onToggleFamilyMode(!effectiveFamilyMode)
                        } else {
                            AppSoundManager.playDenied()
                            if (!isGuestMode && onCheckAgeWithGoogle != null) {
                                onCheckAgeWithGoogle()
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isAdult) Icons.Outlined.FamilyRestroom else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = if (effectiveFamilyMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Family Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!isAdult) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Locked ON",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val subtitle = when {
                        !isAdult && age != null -> "Always ON for under-18 accounts to block all 18+ posts."
                        isGuestMode -> "Hides all 18+ posts. Sign in with Google to verify age."
                        !isAdult -> "Hides all 18+ posts. Verify with Google above to unlock."
                        effectiveFamilyMode -> "ON · Hides all 18+ posts from Home, Explore, Saved & Related."
                        else -> "OFF · All artwork, including 18+ mature posts, is visible."
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = effectiveFamilyMode,
                    enabled = isAdult,
                    onCheckedChange = { next ->
                        if (isAdult) {
                            onToggleFamilyMode(next)
                        } else {
                            AppSoundManager.playDenied()
                            if (!isGuestMode && onCheckAgeWithGoogle != null) {
                                onCheckAgeWithGoogle()
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("toggle_family_mode")
                )
            }
        }
    }
}
