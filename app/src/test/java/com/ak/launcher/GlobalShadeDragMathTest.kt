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
}
