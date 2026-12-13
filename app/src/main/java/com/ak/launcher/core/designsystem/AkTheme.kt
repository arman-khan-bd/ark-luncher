package com.ak.launcher.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.WallpaperStyle

@Immutable
data class AkHudTokens(
    val mode: LauncherThemeMode = LauncherThemeMode.CONSOLE,
    val backgroundColor: Color = AkColors.Background,
    val panelColor: Color = AkColors.PanelTranslucent,
    val navyColor: Color = AkColors.NavyTranslucent,
    val lineColor: Color = AkColors.Line,
    val accentColor: Color = AkColors.Cyan,
    val softAccentColor: Color = AkColors.SoftCyan,
    val dangerColor: Color = AkColors.Red,
    val textColor: Color = AkColors.Text,
    val wallpaperStyle: WallpaperStyle = WallpaperStyle.BLURRED_ARCS,
    val glowEnabled: Boolean = true,
    val animationDurationScale: Float = 1.0f,
    val gaugeStyle: GaugeStyle = GaugeStyle.RING,
    val showSecondsInClock: Boolean = true,
)

val LocalAkHudTokens = staticCompositionLocalOf { AkHudTokens() }

@Composable
fun AkLauncherTheme(
    preferences: LauncherPreferences = LauncherPreferences(),
    themeMode: LauncherThemeMode = preferences.themeMode,
    content: @Composable () -> Unit,
) {
    val accent = Color(preferences.accentPreset.colorHex)
    val tokens = AkHudTokens(
        mode = themeMode,
        panelColor = if (themeMode == LauncherThemeMode.CONSOLE) {
            AkColors.PanelTranslucent
        } else {
            AkColors.NavyTranslucent
        },
        lineColor = AkColors.Line,
        accentColor = accent,
        wallpaperStyle = preferences.wallpaperStyle,
        glowEnabled = preferences.glowEnabled,
        animationDurationScale = preferences.animationSpeed.durationMultiplier,
        gaugeStyle = preferences.gaugeStyle,
        showSecondsInClock = preferences.showSecondsInClock,
    )

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = AkColors.Background,
        secondary = AkColors.SoftCyan,
        onSecondary = AkColors.Background,
        background = AkColors.Background,
        onBackground = AkColors.Text,
        surface = AkColors.Panel,
        onSurface = AkColors.Text,
        surfaceVariant = AkColors.Navy,
        onSurfaceVariant = AkColors.SoftCyan,
        outline = AkColors.Line,
        error = AkColors.Red,
        onError = AkColors.Text,
    )

    val textStyles = buildAkTextStyles(
        fontPreset = preferences.fontPreset,
        textScale = preferences.textScale,
    )

    CompositionLocalProvider(
        LocalAkHudTokens provides tokens,
        LocalAkTextStyles provides textStyles,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AkTypography,
            content = content,
        )
    }
}
