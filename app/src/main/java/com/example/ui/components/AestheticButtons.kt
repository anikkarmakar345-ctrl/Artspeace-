package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalSymbolRed

/**
 * Adds a tactile spring press-scale bounce to any interactive Artspace button.
 */
@Composable
fun Modifier.artspacePressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "artspace_press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Sculptural primary button with subtle vertical tonal gradient, luminous upper sheen,
 * hairline rim highlight, spring press bounce, ambient shadow, and inline pulse-dot loading state.
 */
@Composable
fun ArtspacePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingBadgeText: String? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    loadingText: String = "Loading…",
    shape: Shape = RoundedCornerShape(18.dp),
    minHeight: Dp = 54.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val accent = LocalSymbolRed.current
    val interactionSource = remember { MutableInteractionSource() }
    val isInteractive = enabled && !isLoading

    val topFill = lerp(containerColor, Color.White, 0.14f)
    val bottomFill = lerp(containerColor, Color.Black, 0.12f)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.42f),
            accent.copy(alpha = 0.36f),
            Color.White.copy(alpha = 0.14f)
        )
    )

    Box(
        modifier = modifier
            .artspacePressScale(interactionSource)
            .alpha(if (enabled || isLoading) 1f else 0.50f)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = accent.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(colors = listOf(topFill, containerColor, bottomFill)),
                shape = shape
            )
            .drawBehind {
                // Soft upper glass sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.52f
                    ),
                    topLeft = Offset(1f, 1f),
                    size = Size((size.width - 2f).coerceAtLeast(0f), size.height * 0.52f),
                    cornerRadius = CornerRadius(size.height * 0.34f, size.height * 0.34f)
                )
            }
            .border(BorderStroke(1.dp, rimBrush), shape)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.26f)),
                enabled = isInteractive,
                onClick = onClick
            )
            .heightIn(min = minHeight)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "primary_button_content"
        ) { loading ->
            if (loading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArtspacePulseDotsLoader(color = contentColor, dotSize = 6.dp, spacing = 4.dp)
                    Text(
                        text = loadingText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (leadingBadgeText != null) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(contentColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = leadingBadgeText,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = contentColor
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    } else if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Refined secondary frosted-glass button with gradient hairline outline, subtle inner sheen,
 * and tactile spring press bounce.
 */
@Composable
fun ArtspaceGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(18.dp),
    minHeight: Dp = 50.dp,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderTint: Color = MaterialTheme.colorScheme.outline,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val surfaceTop = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f)
    val surfaceBottom = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            borderTint.copy(alpha = 0.85f),
            borderTint.copy(alpha = 0.42f),
            LocalSymbolRed.current.copy(alpha = 0.24f)
        )
    )

    Row(
        modifier = modifier
            .artspacePressScale(interactionSource)
            .alpha(if (enabled) 1f else 0.50f)
            .shadow(
                elevation = if (enabled) 3.dp else 0.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(listOf(surfaceTop, surfaceBottom)),
                shape = shape
            )
            .drawBehind {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.5f
                    ),
                    topLeft = Offset(1f, 1f),
                    size = Size((size.width - 2f).coerceAtLeast(0f), size.height * 0.5f),
                    cornerRadius = CornerRadius(size.height * 0.34f, size.height * 0.34f)
                )
            }
            .border(BorderStroke(1.dp, rimBrush), shape)
            .semantics { role = Role.Button }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = contentColor.copy(alpha = 0.16f)),
                enabled = enabled,
                onClick = onClick
            )
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
