package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared dark frosted-glass transparency system used by the floating bottom navigation pill
 * and upper Home screen buttons/chips for a cohesive Instagram-inspired look.
 */
private val GlassBaseTop = Color(0xD61C1C20)
private val GlassBaseBottom = Color(0xCC111114)
private val GlassSelectedTop = Color(0xEB2F2F36)
private val GlassSelectedBottom = Color(0xE0202026)
private val GlassBorderTop = Color.White.copy(alpha = 0.28f)
private val GlassBorderMid = Color.White.copy(alpha = 0.10f)
private val GlassBorderBottom = Color.White.copy(alpha = 0.15f)
private val GlassSelectedBorderTop = Color.White.copy(alpha = 0.55f)
private val GlassSelectedBorderBottom = Color.White.copy(alpha = 0.26f)
private val ActiveIndicatorFillTop = Color.White.copy(alpha = 0.22f)
private val ActiveIndicatorFillBottom = Color.White.copy(alpha = 0.12f)
private val ActiveIndicatorRim = Color.White.copy(alpha = 0.22f)
private val InactiveIconTint = Color.White.copy(alpha = 0.88f)
val SoftPinkHomeAccent = Color(0xFFFF8FAB)

/**
 * Applies the shared dark semi-transparent glassmorphic surface (gradient tint, upper specular
 * sheen, hairline frosted border, and soft ambient shadow).
 */
fun Modifier.artspaceGlassPill(
    shape: Shape = CircleShape,
    selected: Boolean = false,
    shadowElevation: Dp = 10.dp
): Modifier = this
    .shadow(
        elevation = shadowElevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = 0.34f),
        spotColor = Color.Black.copy(alpha = 0.44f)
    )
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = if (selected) {
                listOf(GlassSelectedTop, GlassSelectedBottom)
            } else {
                listOf(GlassBaseTop, GlassBaseBottom)
            }
        ),
        shape = shape
    )
    .drawBehind {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (selected) 0.20f else 0.14f),
                    Color.White.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.58f
            ),
            topLeft = Offset(1f, 1f),
            size = Size((size.width - 2f).coerceAtLeast(0f), size.height * 0.58f),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
    }
    .border(
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = if (selected) {
                    listOf(GlassSelectedBorderTop, GlassBorderMid, GlassSelectedBorderBottom)
                } else {
                    listOf(GlassBorderTop, GlassBorderMid, GlassBorderBottom)
                }
            )
        ),
        shape = shape
    )

/**
 * Lighter, more transparent, and luminous frosted glass modifier used when the Home
 * header floats over scrolling artwork so the heading and upper buttons stay vibrant.
 */
fun Modifier.artspaceVibrantGlassPill(
    shape: Shape = CircleShape,
    selected: Boolean = false,
    shadowElevation: Dp = 12.dp
): Modifier = this
    .shadow(
        elevation = shadowElevation,
        shape = shape,
        clip = false,
        ambientColor = SoftPinkHomeAccent.copy(alpha = 0.24f),
        spotColor = Color.Black.copy(alpha = 0.36f)
    )
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = if (selected) {
                listOf(Color(0x8A331C30), Color(0x751B1424))
            } else {
                listOf(Color(0x661E1624), Color(0x5212101A))
            }
        ),
        shape = shape
    )
    .drawBehind {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (selected) 0.34f else 0.26f),
                    SoftPinkHomeAccent.copy(alpha = if (selected) 0.14f else 0.08f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.65f
            ),
            topLeft = Offset(1f, 1f),
            size = Size((size.width - 2f).coerceAtLeast(0f), size.height * 0.65f),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
    }
    .border(
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = if (selected) {
                    listOf(
                        SoftPinkHomeAccent.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.65f),
                        SoftPinkHomeAccent.copy(alpha = 0.55f)
                    )
                } else {
                    listOf(
                        SoftPinkHomeAccent.copy(alpha = 0.72f),
                        Color.White.copy(alpha = 0.54f),
                        Color.White.copy(alpha = 0.22f)
                    )
                }
            )
        ),
        shape = shape
    )

/**
 * Navigation item descriptor for the floating Instagram-style glass pill bar.
 */
data class FloatingNavItem(
    val route: String,
    val label: String,
    val testTag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val activeTint: Color,
    val showAvatar: Boolean = false,
    val avatarUrl: String = "",
    val avatarUsername: String = "Artist"
)

/**
 * Single floating rounded-pill bottom navigation bar with dark semi-transparent glassmorphism,
 * sliding active indicator, white inactive icons, soft pink active Home accent, mini user
 * profile photo on the Profile tab, and no text labels.
 */
@Composable
fun FloatingGlassNavBar(
    items: List<FloatingNavItem>,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val selectedIndex = items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .height(62.dp)
                .artspaceGlassPill(shape = CircleShape, selected = false, shadowElevation = 18.dp)
                .padding(horizontal = 7.dp, vertical = 7.dp)
                .testTag("floating_bottom_nav_bar")
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val itemCount = items.size
                val slotWidth = maxWidth / itemCount
                val indicatorHorizontalInset = 4.dp
                val indicatorWidth = (slotWidth - indicatorHorizontalInset * 2).coerceAtLeast(48.dp)
                val targetOffsetX = slotWidth * selectedIndex + (slotWidth - indicatorWidth) / 2f

                val animatedOffsetX by animateDpAsState(
                    targetValue = targetOffsetX,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "floating_nav_indicator_x"
                )

                // Single sliding frosted glass active pill highlight
                Box(
                    modifier = Modifier
                        .offset(x = animatedOffsetX)
                        .width(indicatorWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(ActiveIndicatorFillTop, ActiveIndicatorFillBottom)
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            color = ActiveIndicatorRim,
                            shape = CircleShape
                        )
                )

                // Five evenly spaced, vertically centered icons with zero labels
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val isSelected = selectedRoute == item.route
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) item.activeTint else InactiveIconTint,
                            animationSpec = tween(durationMillis = 220),
                            label = "floating_nav_tint_${item.testTag}"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "floating_nav_scale_${item.testTag}"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .semantics {
                                    selected = isSelected
                                    role = Role.Tab
                                    contentDescription = item.label
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelect(item.route) }
                                )
                                .testTag(item.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.showAvatar) {
                                val ringColor by animateColorAsState(
                                    targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.55f),
                                    animationSpec = tween(durationMillis = 200),
                                    label = "floating_nav_avatar_ring"
                                )
                                val ringWidth by animateDpAsState(
                                    targetValue = if (isSelected) 2.dp else 1.dp,
                                    animationSpec = tween(durationMillis = 200),
                                    label = "floating_nav_avatar_ring_width"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                        .clip(CircleShape)
                                        .border(ringWidth, ringColor, CircleShape)
                                        .padding(2.dp)
                                        .testTag("nav_profile_avatar"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CreatorAvatarCircle(
                                        username = item.avatarUsername,
                                        avatarUrl = item.avatarUrl,
                                        size = 26.dp,
                                        backgroundColor = Color.White.copy(alpha = 0.22f),
                                        contentColor = Color.White
                                    )
                                }
                            } else {
                                Crossfade(
                                    targetState = isSelected,
                                    animationSpec = tween(durationMillis = 180),
                                    label = "floating_nav_icon_${item.testTag}"
                                ) { active ->
                                    Icon(
                                        imageVector = if (active) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier
                                            .size(25.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
