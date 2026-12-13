package com.ak.launcher

import com.ak.launcher.core.model.LauncherThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherThemeModeTest {
    @Test
    fun themeModesIncludeConsoleAndGrid() {
        assertEquals(
            listOf(LauncherThemeMode.CONSOLE, LauncherThemeMode.GRID),
            LauncherThemeMode.entries,
        )
    }
}
