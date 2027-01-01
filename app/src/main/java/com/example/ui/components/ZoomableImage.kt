package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Dual-mode image zoom container:
 * 1. Pinch-to-zoom tracks multi-finger gestures directly around the pinch centroid and smoothly
 *    springs back to 1x as soon as the user removes their fingers from the screen.
 * 2. Double-tap zooms directly into the tapped location and stays zoomed (allowing 1-finger
 *    panning) until the user double-taps again to return to 1x.
 */
@Composable
fun ZoomableImageBox(
    modifier: Modifier = Modifier,
    minScale: Float = 1f,
    maxScale: Float = 4.5f,
    doubleTapScale: Float = 2.5f,
    resetKey: Any? = Unit,
    externalResetSignal: Int = 0,
    initialFocusFraction: Offset? = null,
    showInlineHint: Boolean = false,
    showBuiltInResetChip: Boolean = true,
    onZoomStateChange: (Boolean) -> Unit = {},
    onPinchActiveChange: ((Boolean) -> Unit)? = null,
    onZoomTransformChange: (active: Boolean, scale: Float, offset: Offset) -> Unit = { _, _, _ -> },
    onDoubleTapZoomAt: ((Offset) -> Unit)? = null,
    onDoubleTapReset: (() -> Unit)? = null,
    onTap: (() -> Unit)? = null,
    onTapAt: ((Offset) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    var scale by remember(resetKey) { mutableFloatStateOf(1f) }
    var offset by remember(resetKey) { mutableStateOf(Offset.Zero) }
    var isDoubleTapLocked by remember(resetKey) { mutableStateOf(false) }
    var isPinchingActive by remember(resetKey) { mutableStateOf(false) }
    var isPanningActive by remember(resetKey) { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var hasAppliedInitialFocus by remember(resetKey, initialFocusFraction) { mutableStateOf(false) }

    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnTapAt by rememberUpdatedState(onTapAt)
    val currentOnZoomStateChange by rememberUpdatedState(onZoomStateChange)
    val currentOnPinchActiveChange by rememberUpdatedState(onPinchActiveChange)
    val currentOnZoomTransformChange by rememberUpdatedState(onZoomTransformChange)
    val currentOnDoubleTapZoomAt by rememberUpdatedState(onDoubleTapZoomAt)
    val currentOnDoubleTapReset by rememberUpdatedState(onDoubleTapReset)

    fun clampOffset(raw: Offset, currentScale: Float): Offset {
        if (currentScale <= 1.01f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = ((containerSize.width * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    fun resetZoom() {
        isDoubleTapLocked = false
        isPinchingActive = false
        isPanningActive = false
        scale = 1f
        offset = Offset.Zero
    }

    LaunchedEffect(containerSize, initialFocusFraction) {
        val focus = initialFocusFraction
        if (focus != null && !hasAppliedInitialFocus && containerSize.width > 0 && containerSize.height > 0) {
            hasAppliedInitialFocus = true
            val target = doubleTapScale.coerceIn(minScale, maxScale)
            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
            val focusPoint = Offset(
                containerSize.width * focus.x.coerceIn(0f, 1f),
                containerSize.height * focus.y.coerceIn(0f, 1f)
            )
            isDoubleTapLocked = true
            isPinchingActive = false
            isPanningActive = false
            scale = target
            offset = clampOffset((center - focusPoint) * (target - 1f), target)
        }
    }

    LaunchedEffect(externalResetSignal) {
        if (externalResetSignal > 0) {
            resetZoom()
        }
    }

    val immediateTracking = isPinchingActive || isPanningActive
    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = if (immediateTracking) {
            snap()
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "zoom_scale"
    )
    val animatedOffsetX by animateFloatAsState(
        targetValue = offset.x,
        animationSpec = if (immediateTracking) {
            snap()
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "zoom_offset_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = offset.y,
        animationSpec = if (immediateTracking) {
            snap()
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "zoom_offset_y"
    )

    val isZoomed = isDoubleTapLocked || isPinchingActive || scale > 1.03f
    LaunchedEffect(isZoomed) {
        currentOnZoomStateChange(isZoomed)
    }
    LaunchedEffect(isPinchingActive) {
        currentOnPinchActiveChange?.invoke(isPinchingActive)
    }
    LaunchedEffect(isZoomed, animatedScale, animatedOffsetX, animatedOffsetY) {
        currentOnZoomTransformChange(isZoomed, animatedScale, Offset(animatedOffsetX, animatedOffsetY))
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(resetKey, minScale, maxScale, doubleTapScale) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (isDoubleTapLocked || scale > 1.05f) {
                            resetZoom()
                            currentOnDoubleTapReset?.invoke()
                        } else if (currentOnDoubleTapZoomAt != null) {
                            val normX = (tapOffset.x / size.width.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            val normY = (tapOffset.y / size.height.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            currentOnDoubleTapZoomAt?.invoke(Offset(normX, normY))
                        } else {
                            val target = doubleTapScale.coerceIn(minScale, maxScale)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val focusDelta = (center - tapOffset) * (target - 1f)
                            isDoubleTapLocked = true
                            isPinchingActive = false
                            isPanningActive = false
                            scale = target
                            offset = clampOffset(focusDelta, target)
                        }
                    },
                    onTap = { tapOffset ->
                        currentOnTapAt?.invoke(tapOffset)
                        currentOnTap?.invoke()
                    }
                )
            }
            .pointerInput(resetKey, minScale, maxScale) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val pinchingNow = pressedCount >= 2

                        if (pinchingNow) {
                            isPinchingActive = true
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            val nextScale = (scale * zoomChange).coerceIn(minScale, maxScale)
                            val effectiveZoom = if (scale > 0.001f) nextScale / scale else 1f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val focalRawOffset = if (centroid.isSpecified) {
                                offset * effectiveZoom + (center - centroid) * (effectiveZoom - 1f) + panChange
                            } else {
                                offset * effectiveZoom + panChange
                            }

                            scale = nextScale
                            offset = clampOffset(focalRawOffset, nextScale)

                            event.changes.forEach { change ->
                                if (change.pressed || change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        } else if (isDoubleTapLocked && scale > 1.03f) {
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero) {
                                isPanningActive = true
                                offset = clampOffset(offset + panChange, scale)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            }
                        } else if (isPinchingActive) {
                            // One finger lifted while releasing a pinch; keep gesture active until all fingers leave.
                            val panChange = event.calculatePan()
                            if (panChange != Offset.Zero && scale > 1.01f) {
                                offset = clampOffset(offset + panChange, scale)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    isPanningActive = false
                    if (isDoubleTapLocked) {
                        if (isPinchingActive && scale <= 1.05f) {
                            resetZoom()
                            currentOnDoubleTapReset?.invoke()
                        }
                        isPinchingActive = false
                    } else if (isPinchingActive || scale > 1.01f) {
                        // Fingers lifted after pinch-zoom -> smoothly spring back to 1.0x normal.
                        isPinchingActive = false
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            }
            .testTag("zoomable_image_container")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationX = animatedOffsetX
                    translationY = animatedOffsetY
                },
            content = content
        )

        if (showInlineHint && !isZoomed) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomIn,
                        contentDescription = "Pinch or double-tap to zoom",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Zoom",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isDoubleTapLocked && showBuiltInResetChip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.72f),
                onClick = {
                    resetZoom()
                    currentOnDoubleTapReset?.invoke()
                },
                modifier = Modifier
                    .testTag("reset_zoom_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloseFullscreen,
                        contentDescription = "Reset zoom",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", animatedScale)}x · Reset",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}
