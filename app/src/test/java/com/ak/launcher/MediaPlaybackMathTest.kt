package com.ak.launcher

import com.ak.launcher.feature.widgets.data.MediaPlaybackMath
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPlaybackMathTest {

    @Test
    fun computeLivePositionExtrapolatesWhilePlayingAndStopsWhenPaused() {
        // Paused: stays at clamped base
        assertEquals(
            45_000L,
            MediaPlaybackMath.computeLivePositionMs(
                basePositionMs = 45_000L,
                durationMs = 180_000L,
                isPlaying = false,
                playbackSpeed = 1f,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 11_000L,
            ),
        )

        // Playing at 1.0x after 5 seconds -> +5,000ms
        assertEquals(
            50_000L,
            MediaPlaybackMath.computeLivePositionMs(
                basePositionMs = 45_000L,
                durationMs = 180_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 6_000L,
            ),
        )

        // Playing at 1.5x after 10 seconds -> +15,000ms
        assertEquals(
            60_000L,
            MediaPlaybackMath.computeLivePositionMs(
                basePositionMs = 45_000L,
                durationMs = 180_000L,
                isPlaying = true,
                playbackSpeed = 1.5f,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 11_000L,
            ),
        )

        // Clamped at track duration
        assertEquals(
            180_000L,
            MediaPlaybackMath.computeLivePositionMs(
                basePositionMs = 175_000L,
                durationMs = 180_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastUpdateElapsedMs = 1_000L,
                nowElapsedMs = 30_000L,
            ),
        )
    }

    @Test
    fun fractionAndTargetSeekHandleBoundsSafely() {
        assertEquals(0f, MediaPlaybackMath.computeFraction(10_000L, 0L), 0.001f)
        assertEquals(0.25f, MediaPlaybackMath.computeFraction(30_000L, 120_000L), 0.001f)
        assertEquals(1f, MediaPlaybackMath.computeFraction(200_000L, 120_000L), 0.001f)

        assertEquals(0L, MediaPlaybackMath.targetPositionMs(-0.2f, 120_000L))
        assertEquals(60_000L, MediaPlaybackMath.targetPositionMs(0.5f, 120_000L))
        assertEquals(120_000L, MediaPlaybackMath.targetPositionMs(1.4f, 120_000L))
        assertEquals(0L, MediaPlaybackMath.targetPositionMs(0.5f, 0L))
    }

    @Test
    fun formatDurationFormatsMinutesHoursAndNegativeInputsCleanly() {
        assertEquals("00:00", MediaPlaybackMath.formatDurationMs(-5_000L))
        assertEquals("00:00", MediaPlaybackMath.formatDurationMs(0L))
        assertEquals("03:45", MediaPlaybackMath.formatDurationMs(225_000L))
        assertEquals("1:02:05", MediaPlaybackMath.formatDurationMs((3600 + 125) * 1000L))
    }
}
