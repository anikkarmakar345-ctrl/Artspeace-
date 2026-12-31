package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalSymbolRed

/**
 * Editorial orbiting-ribbon loader inspired by a gallery spotlight & Artspace mark.
 * Uses two counter-rotating gradient arcs and a gently breathing luminous center dot.
 */
@Composable
fun ArtspaceOrbitLoader(
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    accentColor: Color = LocalSymbolRed.current
) {
    val transition = rememberInfiniteTransition(label = "artspace_orbit_loader")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_inner_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbit_center_pulse"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)

    Canvas(modifier = modifier.size(size)) {
        val strokeOuter = this.size.minDimension * 0.085f
        val strokeInner = this.size.minDimension * 0.065f
        val outerInset = strokeOuter / 2f
        val outerArcSize = this.size.minDimension - strokeOuter

        // Subtle base halo track
        drawCircle(
            color = trackColor,
            radius = (this.size.minDimension - strokeOuter) / 2f,
            style = Stroke(width = strokeOuter * 0.75f)
        )

        // Outer swept primary ribbon
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.55f to primaryColor.copy(alpha = 0.25f),
                0.88f to primaryColor,
                1f to accentColor
            ),
            startAngle = outerAngle,
            sweepAngle = 215f,
            useCenter = false,
            topLeft = Offset(outerInset, outerInset),
            size = Size(outerArcSize, outerArcSize),
            style = Stroke(width = strokeOuter, cap = StrokeCap.Round)
        )

        // Counter-rotating delicate accent arc
        val innerGap = this.size.minDimension * 0.22f
        val innerSize = (this.size.minDimension - innerGap * 2f).coerceAtLeast(4f)
        drawArc(
            brush = Brush.sweepGradient(
                0f to Color.Transparent,
                0.6f to accentColor.copy(alpha = 0.35f),
                1f to accentColor
            ),
            startAngle = innerAngle,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(innerGap, innerGap),
            size = Size(innerSize, innerSize),
            style = Stroke(width = strokeInner, cap = StrokeCap.Round)
        )

        // Breathing luminous center dot
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            color = accentColor.copy(alpha = 0.22f * pulse),
            radius = this.size.minDimension * 0.145f * pulse,
            center = center
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.92f),
            radius = this.size.minDimension * 0.072f * (0.85f + 0.15f * pulse),
            center = center
        )
    }
}

/**
 * Compact 3-dot wave indicator for buttons, snack/refresh pills, and inline media badges.
 */
@Composable
fun ArtspacePulseDotsLoader(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onPrimary,
    dotSize: Dp = 6.dp,
    spacing: Dp = 5.dp
) {
    val transition = rememberInfiniteTransition(label = "artspace_pulse_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 980, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_dots_phase"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val shifted = (phase - index * 0.18f).let { if (it < 0f) it + 1f else it }
            val wave = kotlin.math.sin(shifted * Math.PI).toFloat().coerceIn(0f, 1f)
            val scale = 0.68f + wave * 0.44f
            val alpha = 0.42f + wave * 0.58f
            val lift = -wave * 3.5f

            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationY = lift
                        this.alpha = alpha
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Silky diagonal shimmer brush used by staggered gallery skeleton cards.
 */
@Composable
fun rememberGalleryShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "gallery_shimmer")
    val translate by transition.animateFloat(
        initialValue = -380f,
        targetValue = 1150f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1280, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gallery_shimmer_x"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
    val softGlow = LocalSymbolRed.current.copy(alpha = 0.06f)

    return Brush.linearGradient(
        colors = listOf(base, highlight, softGlow, highlight, base),
        start = Offset(translate, translate * 0.35f),
        end = Offset(translate + 320f, translate * 0.35f + 260f)
    )
}

/**
 * Two-column staggered masonry shimmer skeleton giving an editorial preview while art loads.
 */
@Composable
fun ArtspaceGallerySkeletonGrid(
    modifier: Modifier = Modifier
) {
    val shimmer = rememberGalleryShimmerBrush()
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonArtworkCard(height = 178.dp, shimmer = shimmer, borderColor = borderColor)
            SkeletonArtworkCard(height = 132.dp, shimmer = shimmer, borderColor = borderColor)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonArtworkCard(height = 136.dp, shimmer = shimmer, borderColor = borderColor)
            SkeletonArtworkCard(height = 184.dp, shimmer = shimmer, borderColor = borderColor)
        }
    }
}

@Composable
private fun SkeletonArtworkCard(
    height: Dp,
    shimmer: Brush,
    borderColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(18.dp))
                .background(shimmer)
                .border(0.75.dp, borderColor, RoundedCornerShape(18.dp))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(11.dp)
                .clip(CircleShape)
                .background(shimmer)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(9.dp)
                .clip(CircleShape)
                .background(shimmer)
        )
    }
}

/**
 * Refined Artspace loading header with orbiting ribbon mark, softly breathing label,
 * and optional staggered gallery shimmer preview cards.
 */
@Composable
fun ArtspaceLoadingView(
    message: String = "Preparing gallery…",
    showSkeleton: Boolean = false,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "loading_text_pulse")
    val textAlpha by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loading_label_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (showSkeleton) 24.dp else 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ArtspaceOrbitLoader(size = 48.dp)
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alpha(textAlpha)
        )
        if (showSkeleton) {
            Spacer(Modifier.height(4.dp))
            ArtspaceGallerySkeletonGrid()
        }
    }
}
