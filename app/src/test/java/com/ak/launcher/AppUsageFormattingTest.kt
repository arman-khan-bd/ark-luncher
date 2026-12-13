package com.ak.launcher

import com.ak.launcher.feature.widgets.data.AppUsageFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUsageFormattingTest {
    @Test
    fun formatsMinutesAndGaugeFraction() {
        assertEquals("0m", AppUsageFormatter.formatMinutes(0))
        assertEquals("45m", AppUsageFormatter.formatMinutes(45))
        assertEquals("2h 15m", AppUsageFormatter.formatMinutes(135))
        assertEquals(0.5f, AppUsageFormatter.gaugeFraction(120, 240), 0.001f)
        assertEquals(1.0f, AppUsageFormatter.gaugeFraction(360, 240), 0.001f)
    }
}
