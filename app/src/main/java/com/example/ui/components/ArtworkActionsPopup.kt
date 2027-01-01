package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.audio.AppSoundManager
import com.example.model.ReportReason
import com.example.ui.theme.LocalSymbolRed

/**
 * Compact, well-proportioned action popup anchored directly under the tapped three-dot
 * button on a post card (Save, Share, Download, Report, and optional Delete).
 */
@Composable
fun ArtworkActionsPopup(
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onToggleSave: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 10.dp.roundToPx() }
    val verticalGapPx = with(density) { 2.dp.roundToPx() }
    var placedBelow by remember { mutableStateOf(true) }

    val positionProvider = remember(edgeMarginPx, verticalGapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx)
                    .coerceAtLeast(edgeMarginPx)
                val preferredX = anchorBounds.right - popupContentSize.width
                val x = preferredX.coerceIn(edgeMarginPx, maxX)

                val preferredBelowY = anchorBounds.bottom + verticalGapPx
                val fitsBelow = preferredBelowY + popupContentSize.height + edgeMarginPx <= windowSize.height
                placedBelow = fitsBelow
                val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx)
                    .coerceAtLeast(edgeMarginPx)
                val y = if (fitsBelow) {
                    preferredBelowY.coerceIn(edgeMarginPx, maxY)
                } else {
                    (anchorBounds.top - popupContentSize.height - verticalGapPx).coerceIn(edgeMarginPx, maxY)
                }
                return IntOffset(x, y)
            }
        }
    }

    val visibleState = remember { MutableTransitionState(false) }.apply {
        targetState = true
    }
    val transition = rememberTransition(visibleState, label = "artwork_actions_popup")
    val animAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 140) },
        label = "actions_alpha"
    ) { shown -> if (shown) 1f else 0f }
    val animScale by transition.animateFloat(
        transitionSpec = {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        },
        label = "actions_scale"
    ) { shown -> if (shown) 1f else 0.88f }

    BackHandler(onBack = onDismiss)

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 10.dp,
            tonalElevation = 6.dp,
            border = BorderStroke(
                0.85.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            ),
            modifier = Modifier
                .width(176.dp)
                .graphicsLayer {
                    alpha = animAlpha
                    scaleX = animScale
                    scaleY = animScale
                    transformOrigin = TransformOrigin(
                        pivotFractionX = 0.9f,
                        pivotFractionY = if (placedBelow) 0f else 1f
                    )
                }
                .testTag("artwork_actions_popup")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                var needsDivider = false

                if (onToggleSave != null) {
                    ArtworkPopupActionRow(
                        icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = if (isSaved) "Saved" else "Save",
                        tint = if (isSaved) LocalSymbolRed.current else MaterialTheme.colorScheme.onSurface,
                        testTag = "artwork_action_save",
                        onClick = {
                            onDismiss()
                            onToggleSave()
                        }
                    )
                    needsDivider = true
                }

                if (onShare != null) {
                    if (needsDivider) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                    ArtworkPopupActionRow(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        tint = MaterialTheme.colorScheme.onSurface,
                        testTag = "artwork_action_share",
                        onClick = {
                            AppSoundManager.playClick()
                            onDismiss()
                            onShare()
                        }
                    )
                    needsDivider = true
                }

                if (onDownload != null) {
                    if (needsDivider) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                    ArtworkPopupActionRow(
                        icon = Icons.Outlined.Download,
                        label = "Download",
                        tint = MaterialTheme.colorScheme.onSurface,
                        testTag = "artwork_action_download",
                        onClick = {
                            AppSoundManager.playClick()
                            onDismiss()
                            onDownload()
                        }
                    )
                    needsDivider = true
                }

                if (onReport != null) {
                    if (needsDivider) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                    ArtworkPopupActionRow(
                        icon = Icons.Outlined.Flag,
                        label = "Report",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "artwork_action_report",
                        onClick = {
                            AppSoundManager.playClick()
                            onDismiss()
                            onReport()
                        }
                    )
                    needsDivider = true
                }

                if (onDelete != null) {
                    if (needsDivider) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                    ArtworkPopupActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Remove",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "artwork_action_delete",
                        onClick = {
                            AppSoundManager.playCancel()
                            onDismiss()
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtworkPopupActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun ReportArtworkDialog(
    artworkTitle: String,
    onDismiss: () -> Unit,
    onSubmit: (ReportReason, String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(ReportReason.COPYRIGHT) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Report Artwork", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Help us review \"$artworkTitle\":",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ReportReason.entries.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason }
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                        )
                        Text(reason.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 500) details = it },
                    label = { Text("Optional details") },
                    placeholder = { Text("Add context or original source link…") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Submit Report") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
