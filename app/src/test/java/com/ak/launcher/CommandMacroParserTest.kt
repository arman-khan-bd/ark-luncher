package com.ak.launcher

import com.ak.launcher.feature.home.MacroParser
import org.junit.Assert.assertEquals
import org.junit.Test

class CommandMacroParserTest {
    @Test
    fun parsesNewlineAndSemicolonSeparatedSteps() {
        val steps = MacroParser.parseSteps("  wifi ; torch on \n  \n focus on ;  ")
        assertEquals(listOf("wifi", "torch on", "focus on"), steps)
    }

    @Test
    fun filtersSelfRecursiveMacroSteps() {
        val safe = MacroParser.filterNonRecursiveSteps(
            macroName = "night",
            steps = listOf("torch off", "night", "macro night", "focus on"),
        )
        assertEquals(listOf("torch off", "focus on"), safe)
    }
}
