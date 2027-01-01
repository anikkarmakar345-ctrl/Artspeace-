package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.audio.AppSoundManager
import com.example.data.LinkSafetyHelper
import kotlin.math.roundToInt

/**
 * Floating popup anchored slightly above [localTapOffset] (inside the composable hosting this Popup)
 * whenever the user taps a post with an attached external website link.
 */
@Composable
fun TappedWebsiteLinkPopup(
    url: String,
    localTapOffset: Offset,
    onDismiss: () -> Unit,
    secondaryActionLabel: String? = null,
    useFullscreenIcon: Boolean = false,
    onSecondaryAction: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val safeUrl = remember(url) { LinkSafetyHelper.normalizeExternalUrlOrNull(url).orEmpty() }
    if (safeUrl.isEmpty()) return

    val domain = remember(safeUrl) { LinkSafetyHelper.extractDisplayDomain(safeUrl) }

    val edgeMarginPx = with(density) { 12.dp.roundToPx() }
    val topSafeMarginPx = with(density) { 36.dp.roundToPx() }
    val verticalGapPx = with(density) { 10.dp.roundToPx() }

    var placedAbove by remember(localTapOffset) { mutableStateOf(true) }
    var pointerRatio by remember(localTapOffset) { mutableStateOf(0.5f) }

    val positionProvider = remember(localTapOffset, edgeMarginPx, topSafeMarginPx, verticalGapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val tapWindowX = anchorBounds.left + localTapOffset.x.roundToInt()
                val tapWindowY = anchorBounds.top + localTapOffset.y.roundToInt()

                val maxX = (windowSize.width - popupContentSize.width - edgeMarginPx)
                    .coerceAtLeast(edgeMarginPx)
                val x = (tapWindowX - popupContentSize.width / 2)
                    .coerceIn(edgeMarginPx, maxX)

                val preferredAboveY = tapWindowY - popupContentSize.height - verticalGapPx
                val maxY = (windowSize.height - popupContentSize.height - edgeMarginPx)
                    .coerceAtLeast(topSafeMarginPx)
                val canPlaceAbove = preferredAboveY >= topSafeMarginPx
                val y = if (canPlaceAbove) {
                    preferredAboveY.coerceIn(topSafeMarginPx, maxY)
                } else {
                    (tapWindowY + verticalGapPx).coerceIn(topSafeMarginPx, maxY)
                }

                placedAbove = canPlaceAbove
                val rawRatio = if (popupContentSize.width > 0) {
                    (tapWindowX - x).toFloat() / popupContentSize.width.toFloat()
                } else {
                    0.5f
                }
                pointerRatio = rawRatio.coerceIn(0.16f, 0.84f)
                return IntOffset(x, y)
            }
        }
    }

    val visibleState = remember { MutableTransitionState(false) }.apply {
        targetState = true
    }
    val transition = rememberTransition(visibleState, label = "website_link_popup")
    val animAlpha by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 150) },
        label = "popup_alpha"
    ) { shown -> if (shown) 1f else 0f }
    val animScale by transition.animateFloat(
        transitionSpec = {
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
        },
        label = "popup_scale"
    ) { shown -> if (shown) 1f else 0.86f }

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)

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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 216.dp, max = 286.dp)
                .graphicsLayer {
                    alpha = animAlpha
                    scaleX = animScale
                    scaleY = animScale
                    transformOrigin = TransformOrigin(
                        pivotFractionX = pointerRatio,
                        pivotFractionY = if (placedAbove) 1f else 0f
                    )
                }
                .testTag("website_link_popup")
        ) {
            if (!placedAbove) {
                LinkPopupCaret(
                    pointUp = true,
                    pointerFraction = pointerRatio,
                    fillColor = surfaceColor,
                    strokeColor = borderColor
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = surfaceColor,
                shadowElevation = 10.dp,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                            .clickable {
                                AppSoundManager.playClick()
                                onDismiss()
                                LinkSafetyHelper.openExternalUrl(context, safeUrl)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("website_link_popup_visit"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = "Website link",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = safeUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = "Open website",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                                .clickable {
                                    AppSoundManager.playClick()
                                    onDismiss()
                                    onSecondaryAction()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("website_link_popup_secondary"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (useFullscreenIcon) {
                                    Icons.Outlined.OpenInFull
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Box(modifier = Modifier.width(6.dp))
                            Text(
                                text = secondaryActionLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (placedAbove) {
                LinkPopupCaret(
                    pointUp = false,
                    pointerFraction = pointerRatio,
                    fillColor = surfaceColor,
                    strokeColor = borderColor
                )
            }
        }
    }
}

@Composable
private fun LinkPopupCaret(
    pointUp: Boolean,
    pointerFraction: Float,
    fillColor: androidx.compose.ui.graphics.Color,
    strokeColor: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val tipX = (size.width * pointerFraction).coerceIn(18f, (size.width - 18f).coerceAtLeast(18f))
            val halfBase = 9.dp.toPx()
            val path = Path().apply {
                if (pointUp) {
                    moveTo(tipX - halfBase, size.height)
                    lineTo(tipX, 0f)
                    lineTo(tipX + halfBase, size.height)
                    close()
                } else {
                    moveTo(tipX - halfBase, 0f)
                    lineTo(tipX, size.height)
                    lineTo(tipX + halfBase, 0f)
                    close()
                }
            }
            drawPath(path = path, color = fillColor, style = Fill)

            val edgePath = Path().apply {
                if (pointUp) {
                    moveTo(tipX - halfBase, size.height)
                    lineTo(tipX, 0f)
                    lineTo(tipX + halfBase, size.height)
                } else {
                    moveTo(tipX - halfBase, 0f)
                    lineTo(tipX, size.height)
                    lineTo(tipX + halfBase, 0f)
                }
            }
            drawPath(
                path = edgePath,
                color = strokeColor,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}
