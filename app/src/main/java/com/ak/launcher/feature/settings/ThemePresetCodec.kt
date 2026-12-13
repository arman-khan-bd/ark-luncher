package com.ak.launcher.feature.settings

import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.WallpaperStyle
import org.json.JSONObject

/**
 * Pure JSON encoder/decoder for shareable ak luncher theme presets (.aktheme.json).
 */
object ThemePresetCodec {
    private const val FORMAT_ID = "ak-luncher-theme"
    private const val FORMAT_VERSION = 1

    fun encode(prefs: LauncherPreferences): String {
        val obj = JSONObject().apply {
            put("format", FORMAT_ID)
            put("version", FORMAT_VERSION)
            put("themeMode", prefs.themeMode.name)
            put("accentPreset", prefs.accentPreset.name)
            put("wallpaperStyle", prefs.wallpaperStyle.name)
            put("glowEnabled", prefs.glowEnabled)
            put("fontPreset", prefs.fontPreset.name)
            put("textScale", prefs.textScale.toDouble())
            put("animationSpeed", prefs.animationSpeed.name)
            put("gaugeStyle", prefs.gaugeStyle.name)
            put("showSecondsInClock", prefs.showSecondsInClock)
            put("keyboardCircleKeys", prefs.keyboardCircleKeys)
            put("keyboardKeyHeightDp", prefs.keyboardKeyHeightDp)
            put("gridColumns", prefs.gridColumns)
            put("appMenuCyanTintedIcons", prefs.appMenuCyanTintedIcons)
            put("selectedIconPackPackage", prefs.selectedIconPackPackage ?: "")
        }
        return obj.toString(2)
    }

    fun applyDecodedTheme(jsonText: String, base: LauncherPreferences): LauncherPreferences {
        val obj = JSONObject(jsonText)
        require(obj.optString("format") == FORMAT_ID) { "Invalid ak luncher theme file" }

        val iconPackRaw = obj.optString("selectedIconPackPackage").trim().ifEmpty { null }
        return base.copy(
            themeMode = enumOr(obj.optString("themeMode"), base.themeMode),
            accentPreset = enumOr(obj.optString("accentPreset"), base.accentPreset),
            wallpaperStyle = enumOr(obj.optString("wallpaperStyle"), base.wallpaperStyle),
            glowEnabled = obj.optBoolean("glowEnabled", base.glowEnabled),
            fontPreset = enumOr(obj.optString("fontPreset"), base.fontPreset),
            textScale = obj.optDouble("textScale", base.textScale.toDouble()).toFloat().coerceIn(0.85f, 1.25f),
            animationSpeed = enumOr(obj.optString("animationSpeed"), base.animationSpeed),
            gaugeStyle = enumOr(obj.optString("gaugeStyle"), base.gaugeStyle),
            showSecondsInClock = obj.optBoolean("showSecondsInClock", base.showSecondsInClock),
            keyboardCircleKeys = obj.optBoolean("keyboardCircleKeys", base.keyboardCircleKeys),
            keyboardKeyHeightDp = obj.optInt("keyboardKeyHeightDp", base.keyboardKeyHeightDp).coerceIn(38, 60),
            gridColumns = obj.optInt("gridColumns", base.gridColumns).coerceIn(3, 5),
            appMenuCyanTintedIcons = obj.optBoolean("appMenuCyanTintedIcons", base.appMenuCyanTintedIcons),
            selectedIconPackPackage = iconPackRaw,
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, default: T): T {
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
