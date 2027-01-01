package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppAccentPalette
import com.example.data.AppThemeMode

/**
 * Dedicated accent strictly for small symbols, icons, and indicator signs.
 * All general UI controls, buttons, pills, borders, and text stay neutral grey/charcoal.
 */
val LocalSymbolRed = staticCompositionLocalOf { SymbolRedLight }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val ArtspaceLightColorScheme = lightColorScheme(
    primary = NeutralGreyPrimary,
    onPrimary = PureCanvas,
    primaryContainer = LightNeutralContainer,
    onPrimaryContainer = LightOnNeutralContainer,
    secondary = InkCharcoal,
    onSecondary = PureCanvas,
    secondaryContainer = LightGallerySecondary,
    onSecondaryContainer = LightGalleryText,
    tertiary = LightGalleryTextSecondary,
    onTertiary = PureCanvas,
    tertiaryContainer = LightGallerySurface,
    onTertiaryContainer = LightGalleryText,
    background = LightGalleryBg,
    onBackground = LightGalleryText,
    surface = LightGalleryBg,
    onSurface = LightGalleryText,
    surfaceVariant = LightGallerySecondary,
    onSurfaceVariant = LightGalleryTextSecondary,
    surfaceContainerLowest = PureCanvas,
    surfaceContainerLow = LightGallerySecondary,
    surfaceContainer = LightGallerySurface,
    surfaceContainerHigh = LightGallerySurfaceHigh,
    surfaceContainerHighest = LightGallerySurfaceHighest,
    outline = LightGalleryOutline,
    outlineVariant = LightGalleryOutlineVariant,
    error = ErrorLight,
    onError = PureCanvas,
    errorContainer = ErrorLightContainer,
    onErrorContainer = OnErrorLightContainer
)

private val ArtspaceDarkColorScheme = darkColorScheme(
    primary = DarkNeutralPrimary,
    onPrimary = DarkOnNeutralPrimary,
    primaryContainer = DarkNeutralContainer,
    onPrimaryContainer = DarkOnNeutralContainer,
    secondary = DarkGalleryText,
    onSecondary = DarkGalleryBg,
    secondaryContainer = DarkGallerySurface,
    onSecondaryContainer = DarkGalleryText,
    tertiary = DarkGalleryTextSecondary,
    onTertiary = DarkGalleryBg,
    tertiaryContainer = DarkGallerySurfaceHigh,
    onTertiaryContainer = DarkGalleryText,
    background = DarkGalleryBg,
    onBackground = DarkGalleryText,
    surface = DarkGalleryBg,
    onSurface = DarkGalleryText,
    surfaceVariant = DarkGallerySurface,
    onSurfaceVariant = DarkGalleryTextSecondary,
    surfaceContainerLowest = DarkGalleryLowest,
    surfaceContainerLow = DarkGalleryLow,
    surfaceContainer = DarkGallerySurface,
    surfaceContainerHigh = DarkGallerySurfaceHigh,
    surfaceContainerHighest = DarkGallerySurfaceHighest,
    outline = DarkGalleryOutline,
    outlineVariant = DarkGalleryOutlineVariant,
    error = ErrorDark,
    onError = ErrorDarkContainer,
    errorContainer = ErrorDarkContainer,
    onErrorContainer = OnErrorDarkContainer
)

private val ArtspaceShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

const val GALLERY_TRANSITION_MS = 220

/**
 * Subtle vertical ambient wash for editorial landing screens.
 */
@Composable
fun galleryAmbientGradient(isDark: Boolean): Brush = Brush.verticalGradient(
    colors = if (isDark) {
        listOf(
            Color(0xFF181716),
            DarkGalleryBg,
            Color(0xFF0D0D0C)
        )
    } else {
        listOf(
            PureCanvas,
            PureCanvas,
            SoftStone
        )
    }
)

@Composable
private fun animateGalleryColor(target: Color, label: String): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS),
        label = label
    ).value

@Composable
private fun ColorScheme.animatedGallery(): ColorScheme = copy(
    primary = animateGalleryColor(primary, "gallery_primary"),
    onPrimary = animateGalleryColor(onPrimary, "gallery_on_primary"),
    primaryContainer = animateGalleryColor(primaryContainer, "gallery_primary_container"),
    onPrimaryContainer = animateGalleryColor(onPrimaryContainer, "gallery_on_primary_container"),
    secondary = animateGalleryColor(secondary, "gallery_secondary"),
    onSecondary = animateGalleryColor(onSecondary, "gallery_on_secondary"),
    secondaryContainer = animateGalleryColor(secondaryContainer, "gallery_secondary_container"),
    onSecondaryContainer = animateGalleryColor(onSecondaryContainer, "gallery_on_secondary_container"),
    tertiary = animateGalleryColor(tertiary, "gallery_tertiary"),
    onTertiary = animateGalleryColor(onTertiary, "gallery_on_tertiary"),
    tertiaryContainer = animateGalleryColor(tertiaryContainer, "gallery_tertiary_container"),
    onTertiaryContainer = animateGalleryColor(onTertiaryContainer, "gallery_on_tertiary_container"),
    background = animateGalleryColor(background, "gallery_background"),
    onBackground = animateGalleryColor(onBackground, "gallery_on_background"),
    surface = animateGalleryColor(surface, "gallery_surface"),
    onSurface = animateGalleryColor(onSurface, "gallery_on_surface"),
    surfaceVariant = animateGalleryColor(surfaceVariant, "gallery_surface_variant"),
    onSurfaceVariant = animateGalleryColor(onSurfaceVariant, "gallery_on_surface_variant"),
    surfaceContainerLowest = animateGalleryColor(surfaceContainerLowest, "gallery_sc_lowest"),
    surfaceContainerLow = animateGalleryColor(surfaceContainerLow, "gallery_sc_low"),
    surfaceContainer = animateGalleryColor(surfaceContainer, "gallery_sc"),
    surfaceContainerHigh = animateGalleryColor(surfaceContainerHigh, "gallery_sc_high"),
    surfaceContainerHighest = animateGalleryColor(surfaceContainerHighest, "gallery_sc_highest"),
    outline = animateGalleryColor(outline, "gallery_outline"),
    outlineVariant = animateGalleryColor(outlineVariant, "gallery_outline_variant"),
    error = animateGalleryColor(error, "gallery_error"),
    errorContainer = animateGalleryColor(errorContainer, "gallery_error_container"),
    onErrorContainer = animateGalleryColor(onErrorContainer, "gallery_on_error_container")
)

@Composable
fun resolveIsDarkTheme(themeMode: AppThemeMode): Boolean = when (themeMode) {
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun ArtspaceTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    accentPalette: AppAccentPalette = AppAccentPalette.ROSE,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDarkTheme(themeMode)
    val baseScheme = if (isDark) ArtspaceDarkColorScheme else ArtspaceLightColorScheme
    val swatch = Color(if (isDark) accentPalette.darkSwatchHex else accentPalette.lightSwatchHex)
    val containerTint = Color(if (isDark) accentPalette.darkContainerHex else accentPalette.lightContainerHex)
    val themedScheme = if (accentPalette == AppAccentPalette.ROSE) {
        // Default keeps crisp black/charcoal depth on controls with sweet velvet rose strictly for symbols
        baseScheme
    } else {
        baseScheme.copy(
            primary = swatch,
            onPrimary = if (isDark && accentPalette != AppAccentPalette.CRIMSON) DarkGalleryBg else PureCanvas,
            primaryContainer = containerTint,
            onPrimaryContainer = if (isDark) DarkGalleryText else LightGalleryText
        )
    }
    val animatedScheme = themedScheme.animatedGallery()
    val symbolRed = animateGalleryColor(
        target = swatch,
        label = "gallery_symbol_red"
    )
    CompositionLocalProvider(
        LocalSymbolRed provides symbolRed,
        LocalIsDarkTheme provides isDark
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = Typography,
            shapes = ArtspaceShapes,
            content = content
        )
    }
}
