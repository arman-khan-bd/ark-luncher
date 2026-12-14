package com.ak.launcher

import com.ak.launcher.feature.notifications.overlay.GlobalShadeDragMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalShadeCustomStatusBarMathTest {

    @Test
    fun customStatusBarUsesFullWidthPortraitAndLandscapeWhenNotFullscreen() {
        val portrait = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 1080,
            requestedHeightPx = 120,
            statusBarHeightPx = 84,
            density = 3.0f,
            isLandscape = false,
            isFullscreenImmersive = false,
            compactInFullscreen = true,
            fullWidthCustomStatusBar = true,
        )
        assertEquals(1080, portrait.widthPx)
        assertEquals(120, portrait.heightPx)
        assertEquals(1.0f, portrait.touchSlopMultiplier, 0.001f)

        val landscape = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 2400,
            requestedHeightPx = 60,
            statusBarHeightPx = 72,
            density = 3.0f,
            isLandscape = true,
            isFullscreenImmersive = false,
            compactInFullscreen = true,
            fullWidthCustomStatusBar = true,
        )
        assertEquals(2400, landscape.widthPx)
        assertEquals(72, landscape.heightPx)
        assertEquals(1.15f, landscape.touchSlopMultiplier, 0.001f)
    }

    @Test
    fun fullscreenCompactModeStillShrinksTriggerEvenWhenCustomStatusBarEnabled() {
        val fullscreen = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 2400,
            requestedHeightPx = 84,
            statusBarHeightPx = 72,
            density = 3.0f,
            isLandscape = true,
            isFullscreenImmersive = true,
            compactInFullscreen = true,
            fullWidthCustomStatusBar = true,
        )
        assertTrue(fullscreen.widthPx < 2400)
        assertEquals((128f * 3.0f).toInt(), fullscreen.widthPx)
        assertEquals(60, fullscreen.heightPx)
        assertTrue(fullscreen.touchSlopMultiplier > 1.5f)
    }
}
