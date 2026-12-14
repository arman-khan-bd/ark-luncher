package com.ak.launcher.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Singleton
class PreferencesManager @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val WALLPAPER_STYLE = stringPreferencesKey("wallpaper_style")
        val GLOW_ENABLED = booleanPreferencesKey("glow_enabled")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val ANIMATION_SPEED = stringPreferencesKey("animation_speed")
        val GAUGE_STYLE = stringPreferencesKey("gauge_style")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds_in_clock")
        val SHOW_BOOT_ANIM = booleanPreferencesKey("show_boot_anim")
        val CUSTOM_KEYBOARD = booleanPreferencesKey("custom_keyboard_enabled")
        val TELEMETRY_POLLING = booleanPreferencesKey("telemetry_polling_enabled")
        val KEYBOARD_HEIGHT_DP = intPreferencesKey("keyboard_height_dp")
        val KEYBOARD_VIBRATION = booleanPreferencesKey("keyboard_vibration")
        val KEYBOARD_SECOND_LANG = stringPreferencesKey("keyboard_second_lang")
        val KEYBOARD_CIRCLE_KEYS = booleanPreferencesKey("keyboard_circle_keys")
        val KEYBOARD_LEARNING = booleanPreferencesKey("keyboard_learning")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val APP_MENU_TILE_VIEW = booleanPreferencesKey("app_menu_tile_view")
        val APP_MENU_CYAN_ICONS = booleanPreferencesKey("app_menu_cyan_icons")
        val ICON_PACK_PKG = stringPreferencesKey("selected_icon_pack_pkg")
        val SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        val SWIPE_UP_ACTION = stringPreferencesKey("swipe_up_action")
        val SWIPE_LEFT_ACTION = stringPreferencesKey("swipe_left_action")
        val SWIPE_RIGHT_ACTION = stringPreferencesKey("swipe_right_action")
        val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
        val FOCUS_ENABLED = booleanPreferencesKey("focus_mode_enabled")
        val FOCUS_STARTED_AT = longPreferencesKey("focus_started_at_ms")
        val FOCUS_BLOCKED_PKGS = stringSetPreferencesKey("focus_blocked_packages")
        val NOTIF_PANEL_ENABLED = booleanPreferencesKey("notif_panel_enabled")
        val NOTIF_PANEL_SLIDERS = booleanPreferencesKey("notif_panel_sliders")
        val GLOBAL_SHADE_OVERLAY = booleanPreferencesKey("global_shade_overlay_enabled")
        val SHADE_TRIGGER_HEIGHT_DP = intPreferencesKey("shade_trigger_height_dp")
        val SHADE_TRANSPARENCY_PCT = intPreferencesKey("shade_transparency_pct")
        val SHADE_ACCENT_PRESET = stringPreferencesKey("shade_accent_preset")
        val SHADE_QS_COLUMNS = intPreferencesKey("shade_qs_columns")
        val SHADE_VIBRATION = booleanPreferencesKey("shade_vibration_enabled")
        val SHADE_ALLOW_LOCKSCREEN = booleanPreferencesKey("shade_allow_lockscreen")
        val SHADE_COMPACT_FULLSCREEN = booleanPreferencesKey("shade_compact_fullscreen")
        val STATUS_BAR_ENABLED = booleanPreferencesKey("status_bar_enabled")
        val HIDE_SYSTEM_STATUS_BAR = booleanPreferencesKey("hide_system_status_bar")
        val STATUS_BAR_NOTIF_ICONS = booleanPreferencesKey("status_bar_notif_icons")
        val PANEL_ACTION_BAR_POS = stringPreferencesKey("panel_action_bar_pos")
        val PANEL_ACTION_ORDER = stringPreferencesKey("panel_action_order")
        val QS_TILE_ORDER = stringPreferencesKey("qs_tile_order")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
    }

    fun defaultSnapshot(): LauncherPreferences = LauncherPreferences()

    val preferencesFlow: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            LauncherPreferences(
                themeMode = enumOrDefault(prefs[Keys.THEME_MODE], LauncherThemeMode.CONSOLE),
                accentPreset = enumOrDefault(prefs[Keys.ACCENT_PRESET], AccentPreset.CYAN),
                wallpaperStyle = enumOrDefault(prefs[Keys.WALLPAPER_STYLE], WallpaperStyle.BLURRED_ARCS),
                glowEnabled = prefs[Keys.GLOW_ENABLED] ?: true,
                fontPreset = enumOrDefault(prefs[Keys.FONT_PRESET], FontPreset.RAJDHANI_MONO),
                textScale = (prefs[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.25f),
                animationSpeed = enumOrDefault(prefs[Keys.ANIMATION_SPEED], AnimationSpeed.NORMAL),
                gaugeStyle = enumOrDefault(prefs[Keys.GAUGE_STYLE], GaugeStyle.RING),
                showSecondsInClock = prefs[Keys.SHOW_SECONDS] ?: true,
                showBootAnimation = prefs[Keys.SHOW_BOOT_ANIM] ?: true,
                customKeyboardEnabled = prefs[Keys.CUSTOM_KEYBOARD] ?: true,
                telemetryPollingEnabled = prefs[Keys.TELEMETRY_POLLING] ?: true,
                keyboardKeyHeightDp = (prefs[Keys.KEYBOARD_HEIGHT_DP] ?: 46).coerceIn(38, 60),
                keyboardVibrationEnabled = prefs[Keys.KEYBOARD_VIBRATION] ?: true,
                keyboardSecondLanguage = enumOrDefault(prefs[Keys.KEYBOARD_SECOND_LANG], SecondLanguage.SPANISH),
                keyboardCircleKeys = prefs[Keys.KEYBOARD_CIRCLE_KEYS] ?: false,
                keyboardLearningEnabled = prefs[Keys.KEYBOARD_LEARNING] ?: true,
                gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(3, 5),
                appMenuTileView = prefs[Keys.APP_MENU_TILE_VIEW] ?: true,
                appMenuCyanTintedIcons = prefs[Keys.APP_MENU_CYAN_ICONS] ?: true,
                selectedIconPackPackage = prefs[Keys.ICON_PACK_PKG]?.ifBlank { null },
                swipeDownAction = enumOrDefault(prefs[Keys.SWIPE_DOWN_ACTION], GestureAction.SYSTEM_LOG),
                swipeUpAction = enumOrDefault(prefs[Keys.SWIPE_UP_ACTION], GestureAction.APP_MENU),
                swipeLeftAction = enumOrDefault(prefs[Keys.SWIPE_LEFT_ACTION], GestureAction.WIDGETS),
                swipeRightAction = enumOrDefault(prefs[Keys.SWIPE_RIGHT_ACTION], GestureAction.UNIVERSAL_SEARCH),
                doubleTapAction = enumOrDefault(prefs[Keys.DOUBLE_TAP_ACTION], GestureAction.LOCK_SCREEN),
                focusModeEnabled = prefs[Keys.FOCUS_ENABLED] ?: false,
                focusModeStartedAtMs = prefs[Keys.FOCUS_STARTED_AT] ?: 0L,
                focusBlockedPackages = prefs[Keys.FOCUS_BLOCKED_PKGS] ?: emptySet(),
                notificationPanelEnabled = prefs[Keys.NOTIF_PANEL_ENABLED] ?: true,
                notificationPanelShowSliders = prefs[Keys.NOTIF_PANEL_SLIDERS] ?: true,
                globalShadeOverlayEnabled = prefs[Keys.GLOBAL_SHADE_OVERLAY] ?: true,
                shadeTriggerHeightDp = (prefs[Keys.SHADE_TRIGGER_HEIGHT_DP] ?: 28).coerceIn(16, 56),
                shadeTransparencyPercent = (prefs[Keys.SHADE_TRANSPARENCY_PCT] ?: 6).coerceIn(0, 55),
                shadeAccentPreset = prefs[Keys.SHADE_ACCENT_PRESET]?.takeIf { it.isNotBlank() }?.let { raw ->
                    runCatching { enumValueOf<AccentPreset>(raw) }.getOrNull()
                },
                shadeQsColumns = (prefs[Keys.SHADE_QS_COLUMNS] ?: 4).coerceIn(3, 5),
                shadeVibrationEnabled = prefs[Keys.SHADE_VIBRATION] ?: true,
                shadeAllowOnLockScreen = prefs[Keys.SHADE_ALLOW_LOCKSCREEN] ?: true,
                shadeCompactInFullscreen = prefs[Keys.SHADE_COMPACT_FULLSCREEN] ?: false,
                statusBarEnabled = prefs[Keys.STATUS_BAR_ENABLED] ?: true,
                hideSystemStatusBar = prefs[Keys.HIDE_SYSTEM_STATUS_BAR] ?: true,
                statusBarShowNotifIcons = prefs[Keys.STATUS_BAR_NOTIF_ICONS] ?: true,
                panelActionBarPosition = enumOrDefault(prefs[Keys.PANEL_ACTION_BAR_POS], PanelActionBarPosition.TOP),
                panelActionOrderSerialized = prefs[Keys.PANEL_ACTION_ORDER].orEmpty(),
                qsTileOrderSerialized = prefs[Keys.QS_TILE_ORDER].orEmpty(),
                weatherLat = prefs[Keys.WEATHER_LAT],
                weatherLon = prefs[Keys.WEATHER_LON],
                weatherCityLabel = prefs[Keys.WEATHER_CITY],
            )
        }

    suspend fun setThemeMode(mode: LauncherThemeMode) = update(Keys.THEME_MODE, mode.name)
    suspend fun setAccentPreset(preset: AccentPreset) = update(Keys.ACCENT_PRESET, preset.name)
    suspend fun setWallpaperStyle(style: WallpaperStyle) = update(Keys.WALLPAPER_STYLE, style.name)
    suspend fun setGlowEnabled(enabled: Boolean) = update(Keys.GLOW_ENABLED, enabled)
    suspend fun setFontPreset(preset: FontPreset) = update(Keys.FONT_PRESET, preset.name)
    suspend fun setTextScale(scale: Float) = update(Keys.TEXT_SCALE, scale.coerceIn(0.85f, 1.25f))
    suspend fun setAnimationSpeed(speed: AnimationSpeed) = update(Keys.ANIMATION_SPEED, speed.name)
    suspend fun setGaugeStyle(style: GaugeStyle) = update(Keys.GAUGE_STYLE, style.name)
    suspend fun setShowSeconds(enabled: Boolean) = update(Keys.SHOW_SECONDS, enabled)
    suspend fun setShowBootAnimation(enabled: Boolean) = update(Keys.SHOW_BOOT_ANIM, enabled)
    suspend fun setCustomKeyboardEnabled(enabled: Boolean) = update(Keys.CUSTOM_KEYBOARD, enabled)
    suspend fun setKeyboardHeightDp(heightDp: Int) = update(Keys.KEYBOARD_HEIGHT_DP, heightDp.coerceIn(38, 60))
    suspend fun setKeyboardVibrationEnabled(enabled: Boolean) = update(Keys.KEYBOARD_VIBRATION, enabled)
    suspend fun setKeyboardSecondLanguage(language: SecondLanguage) = update(Keys.KEYBOARD_SECOND_LANG, language.name)
    suspend fun setKeyboardCircleKeys(circle: Boolean) = update(Keys.KEYBOARD_CIRCLE_KEYS, circle)
    suspend fun setKeyboardLearningEnabled(enabled: Boolean) = update(Keys.KEYBOARD_LEARNING, enabled)
    suspend fun setGridColumns(columns: Int) = update(Keys.GRID_COLUMNS, columns.coerceIn(3, 5))
    suspend fun setAppMenuTileView(tileView: Boolean) = update(Keys.APP_MENU_TILE_VIEW, tileView)
    suspend fun setAppMenuCyanTintedIcons(cyanTinted: Boolean) = update(Keys.APP_MENU_CYAN_ICONS, cyanTinted)
    suspend fun setSwipeDownAction(action: GestureAction) = update(Keys.SWIPE_DOWN_ACTION, action.name)
    suspend fun setSwipeUpAction(action: GestureAction) = update(Keys.SWIPE_UP_ACTION, action.name)
    suspend fun setSwipeLeftAction(action: GestureAction) = update(Keys.SWIPE_LEFT_ACTION, action.name)
    suspend fun setSwipeRightAction(action: GestureAction) = update(Keys.SWIPE_RIGHT_ACTION, action.name)
    suspend fun setDoubleTapAction(action: GestureAction) = update(Keys.DOUBLE_TAP_ACTION, action.name)
    suspend fun setNotificationPanelEnabled(enabled: Boolean) = update(Keys.NOTIF_PANEL_ENABLED, enabled)
    suspend fun setNotificationPanelShowSliders(show: Boolean) = update(Keys.NOTIF_PANEL_SLIDERS, show)
    suspend fun setGlobalShadeOverlayEnabled(enabled: Boolean) = update(Keys.GLOBAL_SHADE_OVERLAY, enabled)
    suspend fun setShadeTriggerHeightDp(dp: Int) = update(Keys.SHADE_TRIGGER_HEIGHT_DP, dp.coerceIn(16, 56))
    suspend fun setShadeTransparencyPercent(percent: Int) = update(Keys.SHADE_TRANSPARENCY_PCT, percent.coerceIn(0, 55))
    suspend fun setShadeQsColumns(columns: Int) = update(Keys.SHADE_QS_COLUMNS, columns.coerceIn(3, 5))
    suspend fun setShadeVibrationEnabled(enabled: Boolean) = update(Keys.SHADE_VIBRATION, enabled)
    suspend fun setShadeAllowOnLockScreen(allow: Boolean) = update(Keys.SHADE_ALLOW_LOCKSCREEN, allow)
    suspend fun setShadeCompactInFullscreen(compact: Boolean) = update(Keys.SHADE_COMPACT_FULLSCREEN, compact)
    suspend fun setStatusBarEnabled(enabled: Boolean) = update(Keys.STATUS_BAR_ENABLED, enabled)
    suspend fun setHideSystemStatusBar(hide: Boolean) = update(Keys.HIDE_SYSTEM_STATUS_BAR, hide)
    suspend fun setStatusBarShowNotifIcons(show: Boolean) = update(Keys.STATUS_BAR_NOTIF_ICONS, show)
    suspend fun setPanelActionBarPosition(pos: PanelActionBarPosition) = update(Keys.PANEL_ACTION_BAR_POS, pos.name)
    suspend fun setPanelActionOrderSerialized(serialized: String) = update(Keys.PANEL_ACTION_ORDER, serialized)
    suspend fun setQsTileOrderSerialized(serialized: String) = update(Keys.QS_TILE_ORDER, serialized)

    suspend fun setShadeAccentPreset(preset: AccentPreset?) {
        dataStore.edit {
            if (preset == null) it.remove(Keys.SHADE_ACCENT_PRESET)
            else it[Keys.SHADE_ACCENT_PRESET] = preset.name
        }
    }

    suspend fun setSelectedIconPack(packageName: String?) {
        dataStore.edit {
            if (packageName.isNullOrBlank()) it.remove(Keys.ICON_PACK_PKG)
            else it[Keys.ICON_PACK_PKG] = packageName
        }
    }

    suspend fun setFocusMode(enabled: Boolean) {
        dataStore.edit {
            it[Keys.FOCUS_ENABLED] = enabled
            it[Keys.FOCUS_STARTED_AT] = if (enabled) System.currentTimeMillis() else 0L
        }
    }

    suspend fun toggleFocusBlockedPackage(packageName: String) {
        dataStore.edit {
            val current = it[Keys.FOCUS_BLOCKED_PKGS] ?: emptySet()
            it[Keys.FOCUS_BLOCKED_PKGS] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun setWeatherLocation(lat: Double, lon: Double, cityLabel: String) {
        dataStore.edit {
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
            it[Keys.WEATHER_CITY] = cityLabel
        }
    }

    suspend fun restoreFromSnapshot(prefs: LauncherPreferences) {
        dataStore.edit {
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.ACCENT_PRESET] = prefs.accentPreset.name
            it[Keys.WALLPAPER_STYLE] = prefs.wallpaperStyle.name
            it[Keys.GLOW_ENABLED] = prefs.glowEnabled
            it[Keys.FONT_PRESET] = prefs.fontPreset.name
            it[Keys.TEXT_SCALE] = prefs.textScale
            it[Keys.ANIMATION_SPEED] = prefs.animationSpeed.name
            it[Keys.GAUGE_STYLE] = prefs.gaugeStyle.name
            it[Keys.SHOW_SECONDS] = prefs.showSecondsInClock
            it[Keys.SHOW_BOOT_ANIM] = prefs.showBootAnimation
            it[Keys.CUSTOM_KEYBOARD] = prefs.customKeyboardEnabled
            it[Keys.KEYBOARD_HEIGHT_DP] = prefs.keyboardKeyHeightDp
            it[Keys.KEYBOARD_VIBRATION] = prefs.keyboardVibrationEnabled
            it[Keys.KEYBOARD_SECOND_LANG] = prefs.keyboardSecondLanguage.name
            it[Keys.KEYBOARD_CIRCLE_KEYS] = prefs.keyboardCircleKeys
            it[Keys.KEYBOARD_LEARNING] = prefs.keyboardLearningEnabled
            it[Keys.GRID_COLUMNS] = prefs.gridColumns
            it[Keys.APP_MENU_TILE_VIEW] = prefs.appMenuTileView
            it[Keys.APP_MENU_CYAN_ICONS] = prefs.appMenuCyanTintedIcons
            if (prefs.selectedIconPackPackage.isNullOrBlank()) {
                it.remove(Keys.ICON_PACK_PKG)
            } else {
                it[Keys.ICON_PACK_PKG] = prefs.selectedIconPackPackage
            }
            it[Keys.SWIPE_DOWN_ACTION] = prefs.swipeDownAction.name
            it[Keys.SWIPE_UP_ACTION] = prefs.swipeUpAction.name
            it[Keys.SWIPE_LEFT_ACTION] = prefs.swipeLeftAction.name
            it[Keys.SWIPE_RIGHT_ACTION] = prefs.swipeRightAction.name
            it[Keys.DOUBLE_TAP_ACTION] = prefs.doubleTapAction.name
            it[Keys.FOCUS_ENABLED] = prefs.focusModeEnabled
            it[Keys.FOCUS_STARTED_AT] = prefs.focusModeStartedAtMs
            it[Keys.FOCUS_BLOCKED_PKGS] = prefs.focusBlockedPackages
            it[Keys.NOTIF_PANEL_ENABLED] = prefs.notificationPanelEnabled
            it[Keys.NOTIF_PANEL_SLIDERS] = prefs.notificationPanelShowSliders
            it[Keys.GLOBAL_SHADE_OVERLAY] = prefs.globalShadeOverlayEnabled
            it[Keys.SHADE_TRIGGER_HEIGHT_DP] = prefs.shadeTriggerHeightDp
            it[Keys.SHADE_TRANSPARENCY_PCT] = prefs.shadeTransparencyPercent
            if (prefs.shadeAccentPreset == null) {
                it.remove(Keys.SHADE_ACCENT_PRESET)
            } else {
                it[Keys.SHADE_ACCENT_PRESET] = prefs.shadeAccentPreset.name
            }
            it[Keys.SHADE_QS_COLUMNS] = prefs.shadeQsColumns
            it[Keys.SHADE_VIBRATION] = prefs.shadeVibrationEnabled
            it[Keys.SHADE_ALLOW_LOCKSCREEN] = prefs.shadeAllowOnLockScreen
            it[Keys.SHADE_COMPACT_FULLSCREEN] = prefs.shadeCompactInFullscreen
            it[Keys.STATUS_BAR_ENABLED] = prefs.statusBarEnabled
            it[Keys.HIDE_SYSTEM_STATUS_BAR] = prefs.hideSystemStatusBar
            it[Keys.STATUS_BAR_NOTIF_ICONS] = prefs.statusBarShowNotifIcons
            it[Keys.PANEL_ACTION_BAR_POS] = prefs.panelActionBarPosition.name
            it[Keys.PANEL_ACTION_ORDER] = prefs.panelActionOrderSerialized
            it[Keys.QS_TILE_ORDER] = prefs.qsTileOrderSerialized
            if (prefs.weatherLat != null && prefs.weatherLon != null) {
                it[Keys.WEATHER_LAT] = prefs.weatherLat
                it[Keys.WEATHER_LON] = prefs.weatherLon
            }
            if (prefs.weatherCityLabel != null) {
                it[Keys.WEATHER_CITY] = prefs.weatherCityLabel
            }
        }
    }

    suspend fun resetAllLocalPreferences() {
        dataStore.edit { it.clear() }
    }

    private suspend fun <T> update(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
