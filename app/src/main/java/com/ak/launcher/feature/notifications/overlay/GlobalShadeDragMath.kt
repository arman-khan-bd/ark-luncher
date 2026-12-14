package com.ak.launcher.feature.notifications.overlay

import kotlin.math.abs

/**
 * Pure Kotlin finger-tracking and snap-threshold calculations for the global status-bar overlay shade.
 */
object GlobalShadeDragMath {

    const val MAX_SHEET_HEIGHT_FRACTION = 0.88f
    private const val FLING_VELOCITY_THRESHOLD = 450f
    private const val OPEN_DISTANCE_FRACTION = 0.22f
    private const val DISMISS_DISTANCE_FRACTION = 0.16f

    fun computeSheetHeightPx(screenHeightPx: Int): Int {
        return (screenHeightPx * MAX_SHEET_HEIGHT_FRACTION).toInt().coerceAtLeast(1)
    }

    fun shouldBeginPullDown(dx: Float, dy: Float, touchSlopPx: Float): Boolean {
        return dy > touchSlopPx && dy >= abs(dx) * 0.9f
    }

    fun computePullDownTranslationY(dragOffsetY: Float, panelHeightPx: Float): Float {
        if (panelHeightPx <= 0f) return 0f
        return (dragOffsetY - panelHeightPx).coerceIn(-panelHeightPx, 0f)
    }

    fun computeSwipeUpTranslationY(deltaYFromOpen: Float, panelHeightPx: Float): Float {
        if (panelHeightPx <= 0f) return 0f
        return deltaYFromOpen.coerceIn(-panelHeightPx, 0f)
    }

    fun computeScrimAlpha(
        translationY: Float,
        panelHeightPx: Float,
        maxAlpha: Float = 0.72f,
    ): Float {
        if (panelHeightPx <= 0f) return 0f
        val openFraction = (1f + translationY / panelHeightPx).coerceIn(0f, 1f)
        return (openFraction * maxAlpha).coerceIn(0f, maxAlpha)
    }

    fun shouldSnapOpenAfterPullDown(
        dragDistanceY: Float,
        panelHeightPx: Float,
        velocityYPxPerSec: Float,
    ): Boolean {
        if (velocityYPxPerSec > FLING_VELOCITY_THRESHOLD) return true
        if (velocityYPxPerSec < -FLING_VELOCITY_THRESHOLD) return false
        if (panelHeightPx <= 0f) return false
        return dragDistanceY >= panelHeightPx * OPEN_DISTANCE_FRACTION
    }

    fun shouldDismissAfterSwipeUp(
        currentTranslationY: Float,
        panelHeightPx: Float,
        velocityYPxPerSec: Float = 0f,
    ): Boolean {
        if (velocityYPxPerSec < -FLING_VELOCITY_THRESHOLD) return true
        if (velocityYPxPerSec > FLING_VELOCITY_THRESHOLD) return false
        if (panelHeightPx <= 0f) return true
        return -currentTranslationY >= panelHeightPx * DISMISS_DISTANCE_FRACTION
    }

    fun panelBackgroundAlpha(transparencyPercent: Int): Float {
        val clean = transparencyPercent.coerceIn(0, 55)
        return (1f - (clean / 100f)).coerceIn(0.45f, 0.98f)
    }

    fun scrimMaxAlpha(transparencyPercent: Int): Float {
        val clean = transparencyPercent.coerceIn(0, 55)
        return (0.76f - (clean / 100f) * 0.45f).coerceIn(0.32f, 0.76f)
    }
}
