package com.ak.launcher

import com.ak.launcher.feature.home.FocusPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusModePolicyTest {
    @Test
    fun blocksOnlyWhenFocusEnabledAndPackageListed() {
        val blocked = setOf("com.example.social", "com.example.video")
        assertFalse(FocusPolicy.isPackageBlocked(false, "com.example.social", blocked))
        assertTrue(FocusPolicy.isPackageBlocked(true, "com.example.social", blocked))
        assertFalse(FocusPolicy.isPackageBlocked(true, "com.example.notes", blocked))
    }

    @Test
    fun formatsElapsedFocusDuration() {
        assertEquals("00:00", FocusPolicy.formatElapsed(0L, 5000L))
        assertEquals("02:05", FocusPolicy.formatElapsed(1_000L, 126_000L))
    }
}
