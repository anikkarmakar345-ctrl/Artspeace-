package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AppSoundManager
import com.example.data.AppSeason
import com.example.data.AppSeasonPreference
import com.example.ui.theme.GALLERY_TRANSITION_MS
import com.example.ui.theme.LocalSymbolRed
import com.example.ui.theme.ManropeFamily
import com.example.ui.theme.AutumnMaple
import com.example.ui.theme.AutumnMapleDark
import com.example.ui.theme.AutumnOchre
import com.example.ui.theme.AutumnRust
import com.example.ui.theme.AutumnRustDark
import com.example.ui.theme.AutumnBadgeBg
import com.example.ui.theme.AutumnBadgeBgDark
import com.example.ui.theme.SpringBadgeBg
import com.example.ui.theme.SpringBadgeBgDark
import com.example.ui.theme.SpringBlossom
import com.example.ui.theme.SpringBlossomDark
import com.example.ui.theme.SpringMoss
import com.example.ui.theme.SpringSage
import com.example.ui.theme.SpringSageDark
import com.example.ui.theme.SummerAmber
import com.example.ui.theme.SummerBadgeBg
import com.example.ui.theme.SummerBadgeBgDark
import com.example.ui.theme.SummerCoral
import com.example.ui.theme.SummerCoralDark
import com.example.ui.theme.SummerGold
import com.example.ui.theme.SummerGoldDark
import com.example.ui.theme.WinterBadgeBg
import com.example.ui.theme.WinterBadgeBgDark
import com.example.ui.theme.WinterFrost
import com.example.ui.theme.WinterFrostDark
import com.example.ui.theme.WinterIce
import com.example.ui.theme.WinterIceDark
import com.example.ui.theme.WinterSlate

private data class SeasonStyleTokens(
    val gradientColors: List<Color>,
    val accentColor: Color,
    val badgeBg: Color,
    val icon: ImageVector,
    val fontStyle: FontStyle,
    val fontWeight: FontWeight,
    val letterSpacingSp: Float
)

@Composable
private fun seasonTokens(season: AppSeason, isDark: Boolean): SeasonStyleTokens = when (season) {
    AppSeason.WINTER -> SeasonStyleTokens(
        gradientColors = if (isDark) listOf(WinterFrostDark, WinterIceDark, WinterFrostDark)
        else listOf(WinterSlate, WinterFrost, WinterIce),
        accentColor = if (isDark) WinterIceDark else WinterFrost,
        badgeBg = if (isDark) WinterBadgeBgDark else WinterBadgeBg,
        icon = Icons.Outlined.AcUnit,
        fontStyle = FontStyle.Normal,
        fontWeight = FontWeight.SemiBold,
        letterSpacingSp = 0.8f
    )
    AppSeason.SPRING -> SeasonStyleTokens(
        gradientColors = if (isDark) listOf(SpringSageDark, SpringBlossomDark)
        else listOf(SpringSage, SpringMoss, SpringBlossom),
        accentColor = if (isDark) SpringBlossomDark else SpringBlossom,
        badgeBg = if (isDark) SpringBadgeBgDark else SpringBadgeBg,
        icon = Icons.Outlined.LocalFlorist,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.SemiBold,
        letterSpacingSp = 0.3f
    )
    AppSeason.SUMMER -> SeasonStyleTokens(
        gradientColors = if (isDark) listOf(SummerGoldDark, SummerCoralDark)
        else listOf(SummerAmber, SummerCoral, SummerGold),
        accentColor = if (isDark) SummerGoldDark else SummerAmber,
        badgeBg = if (isDark) SummerBadgeBgDark else SummerBadgeBg,
        icon = Icons.Outlined.WbSunny,
        fontStyle = FontStyle.Normal,
        fontWeight = FontWeight.Bold,
        letterSpacingSp = -0.3f
    )
    AppSeason.AUTUMN -> SeasonStyleTokens(
        gradientColors = if (isDark) listOf(AutumnRustDark, AutumnMapleDark)
        else listOf(AutumnRust, AutumnMaple, AutumnOchre),
        accentColor = if (isDark) AutumnMapleDark else AutumnRust,
        badgeBg = if (isDark) AutumnBadgeBgDark else AutumnBadgeBg,
        icon = Icons.Outlined.Eco,
        fontStyle = FontStyle.Normal,
        fontWeight = FontWeight.SemiBold,
        letterSpacingSp = 0.2f
    )
}

fun seasonIcon(season: AppSeason): ImageVector = when (season) {
    AppSeason.WINTER -> Icons.Outlined.AcUnit
    AppSeason.SPRING -> Icons.Outlined.LocalFlorist
    AppSeason.SUMMER -> Icons.Outlined.WbSunny
    AppSeason.AUTUMN -> Icons.Outlined.Eco
}

/**
 * Dynamic seasonal "Artspace" heading that transforms its gradient palette,
 * typography style, icon flourish, and tagline automatically every season
 * (Winter, Spring, Summer, Autumn).
 */
@Composable
fun SeasonalArtspaceHeading(
    season: AppSeason,
    isDark: Boolean,
    baseTextStyle: TextStyle,
    centered: Boolean = false,
    showSubtitle: Boolean = true,
    vibrantMode: Boolean = false,
    onSeasonBadgeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = seasonTokens(season, isDark)
    val symbolRed = LocalSymbolRed.current
    val accentAnimated by animateColorAsState(
        targetValue = if (vibrantMode) lerp(tokens.accentColor, if (isDark) SoftPinkHomeAccent else symbolRed, 0.35f) else tokens.accentColor,
        animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS),
        label = "season_accent"
    )
    val badgeBgAnimated by animateColorAsState(
        targetValue = if (vibrantMode) {
            if (isDark) Color.White.copy(alpha = 0.22f) else Color(0x14111111)
        } else tokens.badgeBg,
        animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS),
        label = "season_badge_bg"
    )
    val headingColors = when {
        vibrantMode && isDark -> tokens.gradientColors.map { lerp(it, Color.White, 0.42f) } + SoftPinkHomeAccent
        vibrantMode -> tokens.gradientColors
        else -> tokens.gradientColors
    }

    Column(
        modifier = modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
            modifier = if (vibrantMode) {
                Modifier
                    .artspaceVibrantGlassPill(shape = CircleShape, selected = false, shadowElevation = 10.dp)
                    .padding(start = 14.dp, end = 8.dp, top = 5.dp, bottom = 5.dp)
            } else {
                Modifier
            }
        ) {
            Text(
                text = "Artspace",
                style = baseTextStyle.copy(
                    fontFamily = ManropeFamily,
                    fontWeight = tokens.fontWeight,
                    fontStyle = tokens.fontStyle,
                    letterSpacing = tokens.letterSpacingSp.sp,
                    brush = Brush.linearGradient(colors = headingColors)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("seasonal_artspace_heading")
            )
            Spacer(Modifier.width(7.dp))
            Box(
                modifier = Modifier
                    .size(if (centered) 30.dp else 24.dp)
                    .clip(CircleShape)
                    .background(badgeBgAnimated)
                    .then(
                        if (onSeasonBadgeClick != null) {
                            Modifier
                                .testTag("season_badge_button")
                                .clickable(onClick = onSeasonBadgeClick)
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tokens.icon,
                    contentDescription = "${season.displayName} theme",
                    tint = if (vibrantMode && isDark) SoftPinkHomeAccent else symbolRed,
                    modifier = Modifier.size(if (centered) 18.dp else 15.dp)
                )
            }
        }

        if (showSubtitle) {
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
                modifier = if (onSeasonBadgeClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSeasonBadgeClick)
                } else Modifier
            ) {
                Text(
                    text = season.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = accentAnimated.copy(alpha = 0.9f),
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start
                )
            }
        }
    }
}

/**
 * Compact selector for Settings & Safety -> Appearance so users can leave the
 * heading on Auto (changes by calendar season) or preview any season anytime.
 */
@Composable
fun SeasonSelectorCard(
    selectedPreference: AppSeasonPreference,
    isDark: Boolean,
    onSelectPreference: (AppSeasonPreference) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSeason = selectedPreference.resolveSeason()
    val tokens = seasonTokens(activeSeason, isDark)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Seasonal Heading",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (selectedPreference == AppSeasonPreference.AUTO) {
                            "Auto · Currently ${activeSeason.displayName}"
                        } else {
                            "Showing ${activeSeason.displayName} style"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(tokens.badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tokens.icon,
                        contentDescription = null,
                        tint = tokens.accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppSeasonPreference.entries.forEach { pref ->
                    val selected = pref == selectedPreference
                    val icon = when (pref) {
                        AppSeasonPreference.AUTO -> Icons.Outlined.CalendarMonth
                        AppSeasonPreference.WINTER -> Icons.Outlined.AcUnit
                        AppSeasonPreference.SPRING -> Icons.Outlined.LocalFlorist
                        AppSeasonPreference.SUMMER -> Icons.Outlined.WbSunny
                        AppSeasonPreference.AUTUMN -> Icons.Outlined.Eco
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            AppSoundManager.playClick()
                            onSelectPreference(pref)
                        },
                        label = { Text(pref.label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(icon, null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("season_pref_${pref.storageValue}")
                    )
                }
            }
        }
    }
}

/**
 * Quick dialog opened when tapping the seasonal icon beside the Home "Artspace" heading.
 */
@Composable
fun SeasonPickerDialog(
    selectedPreference: AppSeasonPreference,
    isDark: Boolean,
    onSelectPreference: (AppSeasonPreference) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Seasonal Heading", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Artspace changes its heading automatically every season. Leave on Auto or preview any season below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppSeasonPreference.entries.forEach { pref ->
                    val selected = pref == selectedPreference
                    val resolved = pref.resolveSeason()
                    val tokens = seasonTokens(resolved, isDark)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (selected) 1.25.dp else 0.75.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("season_dialog_${pref.storageValue}")
                            .clickable {
                                AppSoundManager.playAccept()
                                onSelectPreference(pref)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(tokens.badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (pref == AppSeasonPreference.AUTO) Icons.Outlined.CalendarMonth else tokens.icon,
                                    contentDescription = null,
                                    tint = tokens.accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (pref == AppSeasonPreference.AUTO) {
                                        "Auto (${AppSeason.current().displayName})"
                                    } else pref.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (pref == AppSeasonPreference.AUTO) {
                                        "Updates automatically each season"
                                    } else resolved.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
