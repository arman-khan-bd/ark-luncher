package com.ak.launcher

import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.feature.settings.ThemePresetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ThemePresetCodecTest {
    @Test
    fun roundTripsThemePresetWithoutOverwritingNonThemeFields() {
        val original = LauncherPreferences(
            themeMode = LauncherThemeMode.GRID,
            accentPreset = AccentPreset.AMBER,
            wallpaperStyle = WallpaperStyle.TECH_GRID,
            glowEnabled = false,
            fontPreset = FontPreset.MONO_ONLY,
            textScale = 1.15f,
            selectedIconPackPackage = "com.example.iconpack",
        )
        val json = ThemePresetCodec.encode(original)
        val base = LauncherPreferences(weatherCityLabel = "Tokyo")
        val restored = ThemePresetCodec.applyDecodedTheme(json, base)

        assertEquals(LauncherThemeMode.GRID, restored.themeMode)
        assertEquals(AccentPreset.AMBER, restored.accentPreset)
        assertEquals(WallpaperStyle.TECH_GRID, restored.wallpaperStyle)
        assertFalse(restored.glowEnabled)
        assertEquals(FontPreset.MONO_ONLY, restored.fontPreset)
        assertEquals(1.15f, restored.textScale, 0.001f)
        assertEquals("com.example.iconpack", restored.selectedIconPackPackage)
        assertEquals("Tokyo", restored.weatherCityLabel)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonThemeJson() {
        ThemePresetCodec.applyDecodedTheme("""{"format":"other"}""", LauncherPreferences())
    }
}
