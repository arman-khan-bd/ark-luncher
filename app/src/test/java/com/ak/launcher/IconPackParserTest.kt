package com.ak.launcher

import com.ak.launcher.feature.appmenu.IconPackComponentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconPackParserTest {
    @Test
    fun normalizesComponentInfoStrings() {
        assertEquals(
            "com.example.app/com.example.app.MainActivity",
            IconPackComponentParser.normalizeComponentKey("ComponentInfo{com.example.app/com.example.app.MainActivity}"),
        )
        assertEquals(
            "com.example.app/com.example.app.Home",
            IconPackComponentParser.normalizeComponentKey("ComponentInfo{com.example.app/.Home}"),
        )
        assertNull(IconPackComponentParser.normalizeComponentKey("invalid"))
    }
}
