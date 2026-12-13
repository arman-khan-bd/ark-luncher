package com.ak.launcher

import com.ak.launcher.feature.keyboard.KeyboardLayouts
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardLayoutsTest {
    @Test
    fun primaryRowsMatchExactSpec() {
        assertEquals(
            listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
            KeyboardLayouts.englishRow1.map { it.primary },
        )
        assertEquals(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            KeyboardLayouts.englishRow1.map { it.hint },
        )

        assertEquals(
            listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
            KeyboardLayouts.englishRow2.map { it.primary },
        )
        assertEquals(
            listOf("@", "*", "+", "-", ":", "/", "#", "(", ")"),
            KeyboardLayouts.englishRow2.map { it.hint },
        )

        assertEquals(
            listOf("Z", "X", "C", "V", "B", "N", "M"),
            KeyboardLayouts.englishRow3Letters.map { it.primary },
        )
        assertEquals(
            listOf("$", "|", "'", ",", ".", "!", "&"),
            KeyboardLayouts.englishRow3Letters.map { it.hint },
        )
    }
}
