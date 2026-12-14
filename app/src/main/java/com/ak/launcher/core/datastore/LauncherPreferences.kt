package com.ak.launcher.core.datastore

import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.feature.notifications.PanelActionBarPosition

data class LauncherPreferences(
    val themeMode: LauncherThemeMode = LauncherThemeMode.CONSOLE,
    val accentPreset: AccentPreset = AccentPreset.CYAN,
    val wallpaperStyle: WallpaperStyle = WallpaperStyle.BLURRED_ARCS,
    val glowEnabled: Boolean = true,
    val fontPreset: FontPreset = FontPreset.RAJDHANI_MONO,
    val textScale: Float = 1.0f,
    val animationSpeed: AnimationSpeed = AnimationSpeed.NORMAL,
    val gaugeStyle: GaugeStyle = GaugeStyle.RING,
    val showSecondsInClock: Boolean = true,
    val showBootAnimation: Boolean = true,
    val customKeyboardEnabled: Boolean = true,
    val telemetryPollingEnabled: Boolean = true,
    val keyboardKeyHeightDp: Int = 46,
    val keyboardVibrationEnabled: Boolean = true,
    val keyboardSecondLanguage: SecondLanguage = SecondLanguage.SPANISH,
    val keyboardCircleKeys: Boolean = false,
    val keyboardLearningEnabled: Boolean = true,
    val gridColumns: Int = 3,
    val appMenuTileView: Boolean = true,
    val appMenuCyanTintedIcons: Boolean = true,
    val selectedIconPackPackage: String? = null,
    val swipeDownAction: GestureAction = GestureAction.SYSTEM_LOG,
    val swipeUpAction: GestureAction = GestureAction.APP_MENU,
    val swipeLeftAction: GestureAction = GestureAction.WIDGETS,
    val swipeRightAction: GestureAction = GestureAction.UNIVERSAL_SEARCH,
    val doubleTapAction: GestureAction = GestureAction.LOCK_SCREEN,
    val focusModeEnabled: Boolean = false,
    val focusModeStartedAtMs: Long = 0L,
    val focusBlockedPackages: Set<String> = emptySet(),
    val notificationPanelEnabled: Boolean = true,
    val notificationPanelShowSliders: Boolean = true,
    val globalShadeOverlayEnabled: Boolean = true,
    val shadeTriggerHeightDp: Int = 28,
    val shadeTransparencyPercent: Int = 6,
    val shadeAccentPreset: AccentPreset? = null,
    val shadeQsColumns: Int = 4,
    val shadeVibrationEnabled: Boolean = true,
    val shadeAllowOnLockScreen: Boolean = true,
    val shadeCompactInFullscreen: Boolean = false,
    val statusBarEnabled: Boolean = true,
    val hideSystemStatusBar: Boolean = true,
    val statusBarShowNotifIcons: Boolean = true,
    val panelActionBarPosition: PanelActionBarPosition = PanelActionBarPosition.TOP,
    val panelActionOrderSerialized: String = "",
    val qsTileOrderSerialized: String = "",
    val weatherLat: Double? = null,
    val weatherLon: Double? = null,
    val weatherCityLabel: String? = null,
)
