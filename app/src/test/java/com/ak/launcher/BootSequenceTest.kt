package com.ak.launcher

import com.ak.launcher.feature.home.boot.AkBootScript
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootSequenceTest {
    @Test
    fun bootScriptContainsOriginalTextWithoutCopiedBranding() {
        val joined = AkBootScript.lines().joinToString("\n")
        assertTrue(joined.contains("ak luncher", ignoreCase = true))
        assertFalse(joined.contains("Aris", ignoreCase = true))
        assertFalse(joined.contains("NETA", ignoreCase = true))
        assertFalse(joined.contains("SecurityGuard", ignoreCase = true))
    }
}
