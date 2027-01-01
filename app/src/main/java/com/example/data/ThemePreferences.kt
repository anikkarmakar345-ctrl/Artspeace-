package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * User-selectable appearance mode for Artspace.
 * Defaults to [SYSTEM] so the app follows the device theme automatically.
 */
enum class AppThemeMode(val storageValue: String, val label: String, val subtitle: String) {
    LIGHT(
        storageValue = "light",
        label = "Light",
        subtitle = "Clean white gallery with grey controls"
    ),
    DARK(
        storageValue = "dark",
        label = "Dark",
        subtitle = "Deep charcoal canvas with grey controls"
    ),
    SYSTEM(
        storageValue = "system",
        label = "Device",
        subtitle = "Matches your device theme setting"
    );

    companion object {
        fun fromStorage(raw: String?): AppThemeMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * User-selectable UI accent colour palette for Artspace.
 * Defaults to [ROSE] which pairs clean black/grey depth with eye-friendly velvet rose symbols.
 */
enum class AppAccentPalette(
    val storageValue: String,
    val label: String,
    val lightSwatchHex: Long,
    val darkSwatchHex: Long,
    val lightContainerHex: Long,
    val darkContainerHex: Long
) {
    ROSE(
        storageValue = "rose",
        label = "Default",
        lightSwatchHex = 0xFFC94A56,
        darkSwatchHex = 0xFFE57A86,
        lightContainerHex = 0xFFE6E5E0,
        darkContainerHex = 0xFF2D2C2A
    ),
    CRIMSON(
        storageValue = "crimson",
        label = "Red",
        lightSwatchHex = 0xFFD92638,
        darkSwatchHex = 0xFFF06472,
        lightContainerHex = 0xFFFBE9EB,
        darkContainerHex = 0xFF3E191E
    ),
    OCEAN(
        storageValue = "ocean",
        label = "Blue",
        lightSwatchHex = 0xFF1677FF,
        darkSwatchHex = 0xFF5CA9FF,
        lightContainerHex = 0xFFE7F1FF,
        darkContainerHex = 0xFF162C47
    ),
    FOREST(
        storageValue = "forest",
        label = "Green",
        lightSwatchHex = 0xFF2D7A5E,
        darkSwatchHex = 0xFF6EC7A5,
        lightContainerHex = 0xFFE6F3EE,
        darkContainerHex = 0xFF163329
    ),
    AMBER(
        storageValue = "amber",
        label = "Amber",
        lightSwatchHex = 0xFFB86B1A,
        darkSwatchHex = 0xFFF0AA58,
        lightContainerHex = 0xFFFAF0E3,
        darkContainerHex = 0xFF3A2914
    ),
    PLUM(
        storageValue = "plum",
        label = "Purple",
        lightSwatchHex = 0xFF7A4BA8,
        darkSwatchHex = 0xFFBF96E6,
        lightContainerHex = 0xFFF1EBF8,
        darkContainerHex = 0xFF2E1F3E
    ),
    MONO(
        storageValue = "mono",
        label = "Black",
        lightSwatchHex = 0xFF1C1C1C,
        darkSwatchHex = 0xFFE8E7E3,
        lightContainerHex = 0xFFE6E5E0,
        darkContainerHex = 0xFF2D2C2A
    );

    companion object {
        fun fromStorage(raw: String?): AppAccentPalette =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: ROSE
    }
}

/**
 * Lightweight local SharedPreferences store for the user's selected theme mode and UI colour.
 */
object ThemePreferences {
    private const val PREFS_NAME = "artspace_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_PALETTE = "accent_palette"

    private val _themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _accentPalette = MutableStateFlow(AppAccentPalette.ROSE)
    val accentPalette: StateFlow<AppAccentPalette> = _accentPalette.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _themeMode.value = AppThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.storageValue))
        _accentPalette.value = AppAccentPalette.fromStorage(prefs.getString(KEY_ACCENT_PALETTE, AppAccentPalette.ROSE.storageValue))
        initialized = true
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        _themeMode.value = mode
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.storageValue)
            .apply()
        initialized = true
    }

    fun setAccentPalette(context: Context, palette: AppAccentPalette) {
        _accentPalette.value = palette
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT_PALETTE, palette.storageValue)
            .apply()
        initialized = true
    }

    private const val KEY_SEASON_PREF = "season_heading_preference"

    private val _seasonPreference = MutableStateFlow(AppSeasonPreference.AUTO)
    val seasonPreference: StateFlow<AppSeasonPreference> = _seasonPreference.asStateFlow()

    fun setSeasonPreference(context: Context, pref: AppSeasonPreference) {
        _seasonPreference.value = pref
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEASON_PREF, pref.storageValue)
            .apply()
        initialized = true
    }

    fun loadSeasonPreference(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _seasonPreference.value = AppSeasonPreference.fromStorage(
            prefs.getString(KEY_SEASON_PREF, AppSeasonPreference.AUTO.storageValue)
        )
    }
}

enum class AppSeason(
    val displayName: String,
    val tagline: String,
    val authTagline: String
) {
    WINTER(
        displayName = "Winter",
        tagline = "Winter · Cozy studio creations",
        authTagline = "Winter Edition · Share cozy art, sketches, and calm visual inspiration."
    ),
    SPRING(
        displayName = "Spring",
        tagline = "Spring · Fresh blooms & sketches",
        authTagline = "Spring Edition · Discover blossoming ideas, color studies, and fresh art."
    ),
    SUMMER(
        displayName = "Summer",
        tagline = "Summer · Golden light & open skies",
        authTagline = "Summer Edition · Capture sunlit scenes, vibrant art, and creative reels."
    ),
    AUTUMN(
        displayName = "Autumn",
        tagline = "Autumn · Warm palettes & fallen leaves",
        authTagline = "Autumn Edition · Cozy earth tones, painterly stories, and seasonal craft."
    );

    companion object {
        fun fromMonth(calendarMonth: Int): AppSeason = when (calendarMonth) {
            java.util.Calendar.DECEMBER,
            java.util.Calendar.JANUARY,
            java.util.Calendar.FEBRUARY -> WINTER
            java.util.Calendar.MARCH,
            java.util.Calendar.APRIL,
            java.util.Calendar.MAY -> SPRING
            java.util.Calendar.JUNE,
            java.util.Calendar.JULY,
            java.util.Calendar.AUGUST -> SUMMER
            else -> AUTUMN
        }

        fun current(): AppSeason = fromMonth(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH))
    }
}

enum class AppSeasonPreference(
    val storageValue: String,
    val label: String
) {
    AUTO("auto", "Auto"),
    WINTER("winter", "Winter"),
    SPRING("spring", "Spring"),
    SUMMER("summer", "Summer"),
    AUTUMN("autumn", "Autumn");

    fun resolveSeason(): AppSeason = when (this) {
        AUTO -> AppSeason.current()
        WINTER -> AppSeason.WINTER
        SPRING -> AppSeason.SPRING
        SUMMER -> AppSeason.SUMMER
        AUTUMN -> AppSeason.AUTUMN
    }

    companion object {
        fun fromStorage(raw: String?): AppSeasonPreference =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

