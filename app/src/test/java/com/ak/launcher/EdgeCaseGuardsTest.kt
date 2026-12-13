package com.ak.launcher

import com.ak.launcher.feature.appmenu.IconPackComponentParser
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.home.FocusPolicy
import com.ak.launcher.feature.search.UniversalSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EdgeCaseGuardsTest {
    @Test
    fun contactInitialsHandleEmptyAndMalformedNamesWithoutCrashing() {
        assertEquals("?", ContactEntry(1L, "k", "").initials)
        assertEquals("?", ContactEntry(1L, "k", "   ").initials)
        assertEquals("AL", ContactEntry(1L, "k", "Alice").initials)
        assertEquals("JD", ContactEntry(1L, "k", "John   Doe").initials)
    }

    @Test
    fun mathEvaluatorRejectsMalformedOrZeroDivExpressionsSafely() {
        val engine = UniversalSearchEngine()
        assertNull(engine.evaluateMath(""))
        assertNull(engine.evaluateMath("("))
        assertNull(engine.evaluateMath(")"))
        assertNull(engine.evaluateMath("1++2"))
        assertNull(engine.evaluateMath("42/0"))
        assertNull(engine.evaluateMath("99/(3-3)"))
    }

    @Test
    fun iconPackParserRejectsBrokenComponentsWithoutCrashing() {
        assertNull(IconPackComponentParser.normalizeComponentKey(""))
        assertNull(IconPackComponentParser.normalizeComponentKey("/"))
        assertNull(IconPackComponentParser.normalizeComponentKey("pkg/"))
        assertNull(IconPackComponentParser.normalizeComponentKey("/cls"))
        assertNull(IconPackComponentParser.normalizeComponentKey("ComponentInfo{}"))
    }

    @Test
    fun focusTimerHandlesClockSkewSafely() {
        assertEquals("00:00", FocusPolicy.formatElapsed(5_000L, 1_000L))
        assertEquals("00:00", FocusPolicy.formatElapsed(-10L, 1_000L))
    }

    @Test
    fun legacyCategoryMapperMapsGameFlagWithoutAndroidOApis() {
        assertEquals(
            com.ak.launcher.feature.appmenu.AppCategory.GAMES,
            com.ak.launcher.feature.appmenu.AppCategory.fromLegacyFlags(isGameFlag = true),
        )
        assertEquals(
            com.ak.launcher.feature.appmenu.AppCategory.OTHER,
            com.ak.launcher.feature.appmenu.AppCategory.fromLegacyFlags(isGameFlag = false),
        )
    }
}
