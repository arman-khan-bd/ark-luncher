package com.ak.launcher.feature.notifications.overlay

import kotlin.math.abs
import kotlin.math.roundToInt

data class ShadeTriggerGeometry(
    val widthPx: Int,
    val heightPx: Int,
    val touchSlopMultiplier: Float,
)

/**
 * Pure Kotlin finger-tracking, responsive geometry, and snap-threshold calculations
 * for the global status-bar overlay shade.
 */
object GlobalShadeDragMath {

    const val MAX_SHEET_HEIGHT_FRACTION = 0.88f
    const val MAX_LANDSCAPE_SHEET_HEIGHT_FRACTION = 0.94f
    const val MAX_SHEET_WIDTH_DP = 580f
    private const val FLING_VELOCITY_THRESHOLD = 450f
    private const val OPEN_DISTANCE_FRACTION = 0.22f
    private const val DISMISS_DISTANCE_FRACTION = 0.16f

    fun computeSheetHeightPx(
        screenHeightPx: Int,
        isLandscape: Boolean = false,
    ): Int {
        val fraction = if (isLandscape) MAX_LANDSCAPE_SHEET_HEIGHT_FRACTION else MAX_SHEET_HEIGHT_FRACTION
        return (screenHeightPx * fraction).toInt().coerceAtLeast(1)
    }

    fun computeSheetWidthPx(
        screenWidthPx: Int,
        density: Float,
        isLandscape: Boolean,
    ): Int {
        val safeWidth = screenWidthPx.coerceAtLeast(1)
        if (!isLandscape) return safeWidth
        val maxLandscapePx = (MAX_SHEET_WIDTH_DP * density.coerceAtLeast(1f)).roundToInt()
        return minOf(safeWidth, maxLandscapePx).coerceAtLeast(1)
    }

    /**
     * Computes non-blocking trigger dimensions for normal apps, landscape, and full-screen
     * immersive games/video so top-corner back/close/HUD controls remain clickable.
     */
    fun computeTriggerGeometry(
        screenWidthPx: Int,
        requestedHeightPx: Int,
        statusBarHeightPx: Int,
        density: Float,
        isLandscape: Boolean,
        isFullscreenImmersive: Boolean,
        compactInFullscreen: Boolean = true,
        fullWidthCustomStatusBar: Boolean = false,
    ): ShadeTriggerGeometry {
        val safeW = screenWidthPx.coerceAtLeast(1)
        val safeDensity = density.coerceAtLeast(1f)
        val minTapPx = (16f * safeDensity).roundToInt()

        if (isFullscreenImmersive && compactInFullscreen) {
            val handleWidth = minOf((safeW * 0.34f).roundToInt(), (128f * safeDensity).roundToInt())
                .coerceAtLeast((72f * safeDensity).roundToInt().coerceAtMost(safeW))
            val handleHeight = requestedHeightPx.coerceIn(minTapPx, (20f * safeDensity).roundToInt())
            return ShadeTriggerGeometry(
                widthPx = handleWidth,
                heightPx = handleHeight,
                touchSlopMultiplier = 1.8f,
            )
        }

        val statusBound = if (statusBarHeightPx > 0) statusBarHeightPx else (24f * safeDensity).roundToInt()
        if (fullWidthCustomStatusBar) {
            return ShadeTriggerGeometry(
                widthPx = safeW,
                heightPx = maxOf(requestedHeightPx, statusBound),
                touchSlopMultiplier = if (isLandscape) 1.15f else 1.0f,
            )
        }
        if (isLandscape) {
            // Leave outer top-left/right corners free in landscape so video players & app bars work
            val landscapeWidth = (safeW * 0.72f).roundToInt().coerceAtLeast(minOf(safeW, (180f * safeDensity).roundToInt()))
            val landscapeHeight = requestedHeightPx.coerceIn(minTapPx, statusBound)
            return ShadeTriggerGeometry(
                widthPx = landscapeWidth,
                heightPx = landscapeHeight,
                touchSlopMultiplier = 1.15f,
            )
        }

        // Portrait normal app: if trigger is taller than status bar, inset side corners to avoid blocking Back/Menu buttons
        val portraitHeight = maxOf(requestedHeightPx, minTapPx)
        val overlapsActionBar = portraitHeight > statusBound + (4f * safeDensity).roundToInt()
        val portraitWidth = if (overlapsActionBar) {
            (safeW * 0.76f).roundToInt().coerceAtLeast(minOf(safeW, (200f * safeDensity).roundToInt()))
        } else {
            safeW
        }
        return ShadeTriggerGeometry(
            widthPx = portraitWidth,
            heightPx = portraitHeight,
            touchSlopMultiplier = 1.0f,
        )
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
        isCancelAction: Boolean = false,
    ): Boolean {
        if (isCancelAction) return false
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

    fun shouldQuickFlingDismissFromFeed(
        atBottomEdge: Boolean,
        unconsumedVelocityY: Float,
        draggedUpDistancePx: Float,
    ): Boolean {
        if (draggedUpDistancePx >= 40f && unconsumedVelocityY <= -280f) return true
        return atBottomEdge && unconsumedVelocityY <= -650f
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
