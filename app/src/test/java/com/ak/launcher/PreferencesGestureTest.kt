package com.ak.launcher

import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.model.GestureAction
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesGestureTest {
    @Test
    fun defaultGesturesIncludeLockAndSwipes() {
        val prefs = LauncherPreferences()
        assertEquals(GestureAction.SYSTEM_LOG, prefs.swipeDownAction)
        assertEquals(GestureAction.APP_MENU, prefs.swipeUpAction)
        assertEquals(GestureAction.WIDGETS, prefs.swipeLeftAction)
        assertEquals(GestureAction.UNIVERSAL_SEARCH, prefs.swipeRightAction)
        assertEquals(GestureAction.LOCK_SCREEN, prefs.doubleTapAction)
    }
}
