package com.ak.launcher

import com.ak.launcher.feature.notifications.overlay.GlobalShadeDragMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalShadeDragMathTest {

    @Test
    fun pullDownBeginsOnlyAfterCrossingTouchSlopDownward() {
        assertFalse(GlobalShadeDragMath.shouldBeginPullDown(dx = 0f, dy = 8f, touchSlopPx = 12f))
        assertFalse(GlobalShadeDragMath.shouldBeginPullDown(dx = 40f, dy = 18f, touchSlopPx = 12f))
        assertTrue(GlobalShadeDragMath.shouldBeginPullDown(dx = 5f, dy = 20f, touchSlopPx = 12f))
    }

    @Test
    fun translationFollowsFingerBetweenHiddenAndFullyOpen() {
        val height = GlobalShadeDragMath.computeSheetHeightPx(2000).toFloat()
        assertEquals(1760f, height, 0.5f)

        assertEquals(-height, GlobalShadeDragMath.computePullDownTranslationY(0f, height), 0.1f)
        assertEquals(-height + 500f, GlobalShadeDragMath.computePullDownTranslationY(500f, height), 0.1f)
        assertEquals(0f, GlobalShadeDragMath.computePullDownTranslationY(2200f, height), 0.1f)

        assertEquals(0f, GlobalShadeDragMath.computeSwipeUpTranslationY(60f, height), 0.1f)
        assertEquals(-320f, GlobalShadeDragMath.computeSwipeUpTranslationY(-320f, height), 0.1f)
        assertEquals(-height, GlobalShadeDragMath.computeSwipeUpTranslationY(-3000f, height), 0.1f)
    }

    @Test
    fun scrimAlphaScalesWithOpenFraction() {
        val height = 1000f
        assertEquals(0f, GlobalShadeDragMath.computeScrimAlpha(-1000f, height, maxAlpha = 0.8f), 0.01f)
        assertEquals(0.4f, GlobalShadeDragMath.computeScrimAlpha(-500f, height, maxAlpha = 0.8f), 0.01f)
        assertEquals(0.8f, GlobalShadeDragMath.computeScrimAlpha(0f, height, maxAlpha = 0.8f), 0.01f)
    }

    @Test
    fun snapOpenAndSwipeUpDismissThresholdsHandleDistanceAndVelocity() {
        val height = 1000f

        assertTrue(GlobalShadeDragMath.shouldSnapOpenAfterPullDown(50f, height, velocityYPxPerSec = 900f))
        assertFalse(GlobalShadeDragMath.shouldSnapOpenAfterPullDown(600f, height, velocityYPxPerSec = -900f))
        assertFalse(GlobalShadeDragMath.shouldSnapOpenAfterPullDown(150f, height, velocityYPxPerSec = 0f))
        assertTrue(GlobalShadeDragMath.shouldSnapOpenAfterPullDown(240f, height, velocityYPxPerSec = 0f))

        assertTrue(GlobalShadeDragMath.shouldDismissAfterSwipeUp(-40f, height, velocityYPxPerSec = -900f))
        assertFalse(GlobalShadeDragMath.shouldDismissAfterSwipeUp(-500f, height, velocityYPxPerSec = 900f))
        assertFalse(GlobalShadeDragMath.shouldDismissAfterSwipeUp(-100f, height, velocityYPxPerSec = 0f))
        assertTrue(GlobalShadeDragMath.shouldDismissAfterSwipeUp(-200f, height, velocityYPxPerSec = 0f))
    }

    @Test
    fun panelAndScrimAlphaClampTransparencyPercentSafely() {
        assertEquals(0.98f, GlobalShadeDragMath.panelBackgroundAlpha(-10), 0.001f)
        assertEquals(0.94f, GlobalShadeDragMath.panelBackgroundAlpha(6), 0.001f)
        assertEquals(0.45f, GlobalShadeDragMath.panelBackgroundAlpha(55), 0.001f)
        assertEquals(0.45f, GlobalShadeDragMath.panelBackgroundAlpha(90), 0.001f)

        assertTrue(GlobalShadeDragMath.scrimMaxAlpha(0) > GlobalShadeDragMath.scrimMaxAlpha(55))
        assertEquals(0.76f, GlobalShadeDragMath.scrimMaxAlpha(0), 0.001f)
    }

    @Test
    fun triggerGeometryPreventsBlockedTouchesAcrossAppsLandscapeAndFullscreen() {
        val density = 3f
        val statusBarPx = 72 // 24dp

        // Portrait within status bar -> full width, standard slop
        val portraitNormal = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 1080,
            requestedHeightPx = 72,
            statusBarHeightPx = statusBarPx,
            density = density,
            isLandscape = false,
            isFullscreenImmersive = false,
            compactInFullscreen = true,
        )
        assertEquals(1080, portraitNormal.widthPx)
        assertEquals(1.0f, portraitNormal.touchSlopMultiplier, 0.01f)

        // Portrait oversized trigger (48dp = 144px) -> insets corners to protect Back / Overflow buttons
        val portraitTall = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 1080,
            requestedHeightPx = 144,
            statusBarHeightPx = statusBarPx,
            density = density,
            isLandscape = false,
            isFullscreenImmersive = false,
            compactInFullscreen = true,
        )
        assertTrue(portraitTall.widthPx < 1080)

        // Landscape -> capped height & inset corners
        val landscapeNormal = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 2400,
            requestedHeightPx = 120,
            statusBarHeightPx = statusBarPx,
            density = density,
            isLandscape = true,
            isFullscreenImmersive = false,
            compactInFullscreen = true,
        )
        assertTrue(landscapeNormal.widthPx < 2400)
        assertTrue(landscapeNormal.heightPx <= statusBarPx)
        assertTrue(landscapeNormal.touchSlopMultiplier > 1.0f)

        // Fullscreen game/video -> compact center pill <= 128dp, higher pull threshold
        val fullscreen = GlobalShadeDragMath.computeTriggerGeometry(
            screenWidthPx = 2400,
            requestedHeightPx = 144,
            statusBarHeightPx = statusBarPx,
            density = density,
            isLandscape = true,
            isFullscreenImmersive = true,
            compactInFullscreen = true,
        )
        assertEquals(384, fullscreen.widthPx) // 128dp * 3
        assertEquals(60, fullscreen.heightPx) // 20dp * 3
        assertEquals(1.8f, fullscreen.touchSlopMultiplier, 0.01f)
    }

    @Test
    fun responsiveSheetSizingAndActionCancelPreventStuckOverlays() {
        val portraitH = GlobalShadeDragMath.computeSheetHeightPx(2000, isLandscape = false)
        val landscapeH = GlobalShadeDragMath.computeSheetHeightPx(1000, isLandscape = true)
        assertEquals(1760, portraitH)
        assertEquals(940, landscapeH)

        assertEquals(1080, GlobalShadeDragMath.computeSheetWidthPx(1080, density = 3f, isLandscape = false))
        assertEquals(1740, GlobalShadeDragMath.computeSheetWidthPx(2400, density = 3f, isLandscape = true))

        // ACTION_CANCEL must never snap the overlay open regardless of velocity or distance
        assertFalse(
            GlobalShadeDragMath.shouldSnapOpenAfterPullDown(
                dragDistanceY = 900f,
                panelHeightPx = 1000f,
                velocityYPxPerSec = 2500f,
                isCancelAction = true,
            ),
        )
    }
}
