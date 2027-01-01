package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Selectable launcher app icon variants for Artspace.
 * Each option maps to a dedicated `<activity-alias>` in `AndroidManifest.xml`.
 */
enum class AppIconOption(
    val storageValue: String,
    val label: String,
    val subtitle: String,
    val aliasClassName: String,
    @param:DrawableRes val previewDrawableRes: Int,
    val previewBgHex: Long
) {
    DEFAULT(
        storageValue = "default",
        label = "Default",
        subtitle = "Classic Artspace mark",
        aliasClassName = "com.example.LauncherDefault",
        previewDrawableRes = R.drawable.ic_artspace_symbol,
        previewBgHex = 0xFFFFFFFF
    ),
    COSMIC(
        storageValue = "cosmic",
        label = "Cosmic",
        subtitle = "Violet orbit & starlight",
        aliasClassName = "com.example.LauncherCosmic",
        previewDrawableRes = R.drawable.ic_app_icon_cosmic,
        previewBgHex = 0xFF000000
    ),
    NATURE(
        storageValue = "nature",
        label = "Botanical",
        subtitle = "Green leaf studio crest",
        aliasClassName = "com.example.LauncherNature",
        previewDrawableRes = R.drawable.ic_app_icon_nature,
        previewBgHex = 0xFFFDFBEE
    ),
    NOIR(
        storageValue = "noir",
        label = "Noir Ring",
        subtitle = "Crisp white crest on black",
        aliasClassName = "com.example.LauncherNoir",
        previewDrawableRes = R.drawable.ic_app_icon_noir,
        previewBgHex = 0xFF000000
    ),
    PLAYFUL(
        storageValue = "playful",
        label = "Pop Smile",
        subtitle = "Warm splash & happy badge",
        aliasClassName = "com.example.LauncherPlayful",
        previewDrawableRes = R.drawable.ic_app_icon_playful,
        previewBgHex = 0xFFFEFEFE
    ),
    SPORT(
        storageValue = "sport",
        label = "Striker",
        subtitle = "Red arc & football emblem",
        aliasClassName = "com.example.LauncherSport",
        previewDrawableRes = R.drawable.ic_app_icon_sport,
        previewBgHex = 0xFF000000
    ),
    MUSIC(
        storageValue = "music",
        label = "Beats",
        subtitle = "Headphones & music groove",
        aliasClassName = "com.example.LauncherMusic",
        previewDrawableRes = R.drawable.ic_app_icon_music,
        previewBgHex = 0xFF000000
    ),
    CAMO(
        storageValue = "camo",
        label = "Tactical",
        subtitle = "Olive camo & star emblem",
        aliasClassName = "com.example.LauncherCamo",
        previewDrawableRes = R.drawable.ic_app_icon_camo,
        previewBgHex = 0xFF111B03
    );

    companion object {
        fun fromStorage(raw: String?): AppIconOption =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * Manages the active launcher app icon via `<activity-alias>` components and SharedPreferences.
 */
object AppIconManager {
    private const val PREFS_NAME = "artspace_app_icon_prefs"
    private const val KEY_SELECTED_ICON = "selected_app_icon"

    private val _selectedIcon = MutableStateFlow(AppIconOption.DEFAULT)
    val selectedIcon: StateFlow<AppIconOption> = _selectedIcon.asStateFlow()

    fun init(context: Context) {
        val appContext = context.applicationContext
        val detected = detectActiveAlias(appContext)
        if (detected != null) {
            _selectedIcon.value = detected
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED_ICON, detected.storageValue)
                .apply()
        } else {
            val saved = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SELECTED_ICON, AppIconOption.DEFAULT.storageValue)
            _selectedIcon.value = AppIconOption.fromStorage(saved)
        }
    }

    /**
     * Switches the home screen app icon to [option] without killing the running process.
     * Enables the target `<activity-alias>` first so the launcher always sees at least one
     * active entry point, then disables the remaining aliases.
     */
    fun selectIcon(context: Context, option: AppIconOption): Boolean {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkgName = appContext.packageName

        val switched = runCatching {
            val targetComponent = ComponentName(pkgName, option.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconOption.entries.forEach { candidate ->
                if (candidate != option) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkgName, candidate.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }.isSuccess

        _selectedIcon.value = option
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_ICON, option.storageValue)
            .apply()

        return switched
    }

    private fun detectActiveAlias(context: Context): AppIconOption? {
        val pm = context.packageManager
        val pkgName = context.packageName
        return runCatching {
            // Check explicitly enabled aliases first
            AppIconOption.entries.firstOrNull { option ->
                pm.getComponentEnabledSetting(ComponentName(pkgName, option.aliasClassName)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: AppIconOption.DEFAULT.takeIf { option ->
                pm.getComponentEnabledSetting(ComponentName(pkgName, option.aliasClassName)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
        }.getOrNull()
    }
}
