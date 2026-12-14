package com.ak.launcher

import com.ak.launcher.feature.notifications.PanelActionBarPosition
import com.ak.launcher.feature.notifications.PanelActionId
import com.ak.launcher.feature.notifications.PanelActionSpecRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelActionSpecRegistryTest {

    @Test
    fun parseActionIdsDefaultsWhenBlankOrAllInvalid() {
        assertEquals(
            PanelActionSpecRegistry.DEFAULT_ACTIVE_ACTIONS,
            PanelActionSpecRegistry.parseActionIds(""),
        )
        assertEquals(
            PanelActionSpecRegistry.DEFAULT_ACTIVE_ACTIONS,
            PanelActionSpecRegistry.parseActionIds("   "),
        )
        assertEquals(
            PanelActionSpecRegistry.DEFAULT_ACTIVE_ACTIONS,
            PanelActionSpecRegistry.parseActionIds("unknown_action,does_not_exist"),
        )
    }

    @Test
    fun parseActionIdsRespectsEmptySentinelAndDeduplicates() {
        assertEquals(
            emptyList<PanelActionId>(),
            PanelActionSpecRegistry.parseActionIds(PanelActionSpecRegistry.EMPTY_SENTINEL),
        )
        assertEquals(
            listOf(PanelActionId.LOCK, PanelActionId.SYS_PANEL, PanelActionId.SETTINGS),
            PanelActionSpecRegistry.parseActionIds("lock,sys_panel,lock,bad_token,settings"),
        )
    }

    @Test
    fun serializeActionIdsHandlesEmptyAndDistinctRoundTrip() {
        assertEquals(
            PanelActionSpecRegistry.EMPTY_SENTINEL,
            PanelActionSpecRegistry.serializeActionIds(emptyList()),
        )
        val ordered = listOf(PanelActionId.SEARCH_NOTIFS, PanelActionId.QUICK_NOTE, PanelActionId.LOCK)
        val serialized = PanelActionSpecRegistry.serializeActionIds(ordered + PanelActionId.LOCK)
        assertEquals("search_notifs,quick_note,lock", serialized)
        assertEquals(ordered, PanelActionSpecRegistry.parseActionIds(serialized))
    }

    @Test
    fun moveAddRemoveAndAvailableToAddWorkCorrectly() {
        val start = listOf(PanelActionId.EXPAND_QS, PanelActionId.EDIT_QS, PanelActionId.CLEAR_ALL)
        val movedUp = PanelActionSpecRegistry.moveAction(start, PanelActionId.CLEAR_ALL, -1)
        assertEquals(listOf(PanelActionId.EXPAND_QS, PanelActionId.CLEAR_ALL, PanelActionId.EDIT_QS), movedUp)

        val clamped = PanelActionSpecRegistry.moveAction(start, PanelActionId.EXPAND_QS, -5)
        assertEquals(start, clamped)

        val added = PanelActionSpecRegistry.addAction(start, PanelActionId.SCREENSHOT)
        assertEquals(start + PanelActionId.SCREENSHOT, added)
        assertEquals(added, PanelActionSpecRegistry.addAction(added, PanelActionId.SCREENSHOT))

        val removed = PanelActionSpecRegistry.removeAction(added, PanelActionId.EDIT_QS)
        assertEquals(listOf(PanelActionId.EXPAND_QS, PanelActionId.CLEAR_ALL, PanelActionId.SCREENSHOT), removed)

        val remaining = PanelActionSpecRegistry.availableToAdd(removed)
        assertEquals(PanelActionId.entries.size - removed.size, remaining.size)
        assertTrue(PanelActionId.EDIT_QS in remaining)
    }

    @Test
    fun panelActionBarPositionsContainAllExpectedSlots() {
        assertEquals(
            listOf(
                PanelActionBarPosition.TOP,
                PanelActionBarPosition.MIDDLE,
                PanelActionBarPosition.BOTTOM,
                PanelActionBarPosition.HIDDEN,
            ),
            PanelActionBarPosition.entries,
        )
    }
}
