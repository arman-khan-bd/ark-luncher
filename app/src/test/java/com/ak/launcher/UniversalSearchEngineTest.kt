package com.ak.launcher

import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.search.UniversalSearchEngine
import com.ak.launcher.feature.search.UniversalSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalSearchEngineTest {
    private val engine = UniversalSearchEngine()

    @Test
    fun evaluatesBasicArithmeticAndRejectsNonMath() {
        assertEquals("14", engine.evaluateMath("2 + 3 * 4"))
        assertEquals("12.5", engine.evaluateMath("25 / 2"))
        assertNull(engine.evaluateMath("youtube"))
        assertNull(engine.evaluateMath("10 / 0"))
    }

    @Test
    fun searchesAcrossAppsContactsMacrosAndNotes() {
        val results = engine.search(
            query = "cal",
            apps = listOf(InstalledApp("com.android.calculator2", "Calculator", "Main")),
            contacts = listOf(ContactEntry(1L, "k", "Caleb", listOf("555-0100"))),
            customCommands = listOf(CustomCommandEntity("callmom", "call mom", 1L)),
            macros = listOf(CommandMacroEntity("cal_macro", "wifi\ntorch", 1L)),
            quickNote = "Remember call at 15:00",
        )
        assertTrue(results.any { it is UniversalSearchResult.AppResult && it.title == "Calculator" })
        assertTrue(results.any { it is UniversalSearchResult.ContactResult && it.title == "Caleb" })
        assertTrue(results.any { it is UniversalSearchResult.MacroResult })
        assertTrue(results.any { it is UniversalSearchResult.NoteResult })
    }
}
