package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.CopyrightDetector
import com.example.data.CopyrightWarningState

/**
 * Prominent modal warning shown after each detected copied upload:
 * - Strikes 1..2: Warning X of 3 with remaining count
 * - Strike 3: Final Warning (3 of 3) before permanent deletion
 * - Strike 4+: Non-dismissible Account Deleted dialog
 */
@Composable
fun CopyrightWarningDialog(
    warning: CopyrightWarningState,
    onDismiss: () -> Unit,
    onConfirmAccountDeleted: () -> Unit
) {
    val isDeleted = warning.accountDeleted
    val isFinal = !isDeleted && warning.strikeNumber >= CopyrightDetector.MAX_WARNINGS
    val remaining = (CopyrightDetector.MAX_WARNINGS - warning.strikeNumber).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = {
            if (!isDeleted) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDeleted,
            dismissOnClickOutside = !isDeleted
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDeleted || isFinal) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDeleted) Icons.Outlined.Block else Icons.Outlined.WarningAmber,
                    contentDescription = if (isDeleted) "Account deleted" else "Copyright warning",
                    tint = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Text(
                text = when {
                    isDeleted -> "Account Deleted"
                    isFinal -> "Final Copyright Warning (3 of 3)"
                    else -> "Copyright Warning ${warning.strikeNumber} of 3"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isDeleted) {
                        "Your account is being permanently deleted because you attempted to upload copied work again after receiving 3 copyright warnings."
                    } else {
                        "This upload was blocked because it matches existing artwork by another creator."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Matched original work",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "\"${warning.matchedTitle}\" by ${warning.matchedCreator}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Reason: ${warning.matchType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 3-strike visual meter
                StrikeMeterRow(
                    strikes = warning.strikeNumber.coerceAtMost(CopyrightDetector.MAX_WARNINGS),
                    exceeded = isDeleted
                )

                if (!isDeleted) {
                    Text(
                        text = if (isFinal) {
                            "This is your final warning. If you attempt to upload copied work one more time, your account and all your data will be permanently deleted."
                        } else {
                            "You have $remaining warning${if (remaining == 1) "" else "s"} remaining before your account is permanently deleted."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isFinal) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isDeleted) onConfirmAccountDeleted() else onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    contentColor = if (isDeleted || isFinal) MaterialTheme.colorScheme.onError
                    else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag(
                    if (isDeleted) "copyright_account_deleted_button" else "copyright_warning_ack_button"
                )
            ) {
                Text(if (isDeleted) "Close & Remove Account" else "I Understand")
            }
        }
    )
}

@Composable
private fun StrikeMeterRow(
    strikes: Int,
    exceeded: Boolean,
    maxWarnings: Int = CopyrightDetector.MAX_WARNINGS,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (i in 1..maxWarnings) {
            val active = exceeded || i <= strikes
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        when {
                            exceeded || (active && strikes >= maxWarnings) ->
                                MaterialTheme.colorScheme.error
                            active -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
    }
}

/**
 * Standing card displayed in Settings & Safety (and Profile when strikes > 0).
 */
@Composable
fun CopyrightStatusCard(
    strikes: Long,
    lastMatchTitle: String,
    lastMatchCreator: String,
    modifier: Modifier = Modifier
) {
    val count = strikes.toInt().coerceIn(0, CopyrightDetector.MAX_WARNINGS)
    val isClean = count == 0
    val isFinal = count >= CopyrightDetector.MAX_WARNINGS

    val containerColor = when {
        isClean -> MaterialTheme.colorScheme.surfaceContainerLow
        isFinal -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
    }
    val borderColor = when {
        isClean -> MaterialTheme.colorScheme.outlineVariant
        isFinal -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
    val iconTint = when {
        isClean -> MaterialTheme.colorScheme.primary
        isFinal -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (isClean) 0.75.dp else 1.25.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("copyright_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isClean) Icons.Outlined.VerifiedUser else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isClean -> "Good Standing"
                            isFinal -> "Final Copyright Warning (3/3)"
                            else -> "Copyright Warnings ($count/3)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isFinal) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            isClean -> "0 of 3 copyright warnings. Uploading copied work triggers a warning; the 4th offense deletes your account."
                            isFinal -> "One more copied upload will permanently delete your account."
                            else -> "${CopyrightDetector.MAX_WARNINGS - count} warning${if (CopyrightDetector.MAX_WARNINGS - count == 1) "" else "s"} left before automatic account deletion."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isClean) {
                Spacer(Modifier.height(2.dp))
                StrikeMeterRow(strikes = count, exceeded = false)
                if (lastMatchTitle.isNotBlank()) {
                    Text(
                        text = "Latest claim: \"$lastMatchTitle\"" +
                            if (lastMatchCreator.isNotBlank()) " by $lastMatchCreator" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Prominent modal warning shown when a user uploads 18+ content without turning on the 18+ toggle:
 * - Strikes 1..2: Warning X of 3 with remaining count
 * - Strike 3: Final Warning (3 of 3) before permanent deletion & Google account ban
 * - Strike 4+: Non-dismissible Account Deleted & Permanently Banned dialog
 */
@Composable
fun MatureWarningDialog(
    warning: com.example.data.MatureWarningState,
    onDismiss: () -> Unit,
    onConfirmAccountDeleted: () -> Unit
) {
    val maxWarnings = com.example.data.MatureEnforcement.MAX_WARNINGS
    val isDeleted = warning.accountDeleted
    val isFinal = !isDeleted && warning.strikeNumber >= maxWarnings
    val remaining = (maxWarnings - warning.strikeNumber).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = {
            if (!isDeleted) onDismiss()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isDeleted,
            dismissOnClickOutside = !isDeleted
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDeleted || isFinal) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDeleted) Icons.Outlined.Block else Icons.Outlined.WarningAmber,
                    contentDescription = if (isDeleted) "Account permanently banned" else "Unflagged 18+ warning",
                    tint = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Text(
                text = when {
                    isDeleted -> "Account Deleted & Banned"
                    isFinal -> "Final 18+ Safety Warning (3 of 3)"
                    else -> "18+ Warning ${warning.strikeNumber} of 3"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isDeleted) {
                        "Your account is being permanently deleted because you uploaded 18+ content without turning on the 18+ option again after 3 warnings. This Google account will not be able to log back in."
                    } else {
                        "This upload was blocked because 18+ content was detected without the 18+ option enabled."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Detection details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (warning.artworkTitle.isNotBlank()) {
                            Text(
                                text = "\"${warning.artworkTitle}\"",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Reason: ${warning.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                StrikeMeterRow(
                    strikes = warning.strikeNumber.coerceAtMost(maxWarnings),
                    exceeded = isDeleted,
                    maxWarnings = maxWarnings
                )

                if (!isDeleted) {
                    Text(
                        text = if (isFinal) {
                            "This is your final warning. Uploading unflagged 18+ content one more time will permanently delete your account and block your Google account from signing back in."
                        } else {
                            "You have $remaining warning${if (remaining == 1) "" else "s"} remaining before your account is permanently deleted and banned. Always turn on the 18+ option before uploading mature content."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (isFinal) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isDeleted) onConfirmAccountDeleted() else onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDeleted || isFinal) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    contentColor = if (isDeleted || isFinal) MaterialTheme.colorScheme.onError
                    else MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag(
                    if (isDeleted) "mature_account_deleted_button" else "mature_warning_ack_button"
                )
            ) {
                Text(if (isDeleted) "Close & Remove Account" else "I Understand")
            }
        }
    )
}
