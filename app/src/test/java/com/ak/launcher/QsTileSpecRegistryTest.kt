package com.ak.launcher

import com.ak.launcher.feature.notifications.QsTileId
import com.ak.launcher.feature.notifications.QsTileSpecRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QsTileSpecRegistryTest {

    @Test
    fun defaultTilesCoverAllSupportedQuickSettingsControlsAndShizukuFlags() {
        val defaults = QsTileSpecRegistry.DEFAULT_ACTIVE_TILES
        assertEquals(QsTileId.entries.size, defaults.size)
        assertEquals(QsTileId.entries.toSet(), defaults.toSet())

        val shizukuCapable = QsTileId.entries.filter { it.supportsShizukuDirect }.toSet()
        assertEquals(
            setOf(
                QsTileId.WIFI,
                QsTileId.BLUETOOTH,
                QsTileId.MOBILE_DATA,
                QsTileId.DARK_MODE,
                QsTileId.LOCATION,
                QsTileId.HOTSPOT,
                QsTileId.NFC,
                QsTileId.BATTERY_SAVER,
                QsTileId.AIRPLANE,
            ),
            shizukuCapable,
        )
    }

    @Test
    fun parseAndSerializeHandleBlankSentinelUnknownAndDeduplication() {
        assertEquals(QsTileSpecRegistry.DEFAULT_ACTIVE_TILES, QsTileSpecRegistry.parseTileIds(""))
        assertEquals(QsTileSpecRegistry.DEFAULT_ACTIVE_TILES, QsTileSpecRegistry.parseTileIds("   "))
        assertEquals(QsTileSpecRegistry.DEFAULT_ACTIVE_TILES, QsTileSpecRegistry.parseTileIds("unknown_tile,foo"))

        val emptySerialized = QsTileSpecRegistry.serializeTileIds(emptyList())
        assertEquals(QsTileSpecRegistry.EMPTY_SENTINEL, emptySerialized)
        assertTrue(QsTileSpecRegistry.parseTileIds(emptySerialized).isEmpty())

        val parsed = QsTileSpecRegistry.parseTileIds("torch, wifi, torch, bogus, power")
        assertEquals(listOf(QsTileId.TORCH, QsTileId.WIFI, QsTileId.POWER), parsed)

        val roundTripped = QsTileSpecRegistry.parseTileIds(QsTileSpecRegistry.serializeTileIds(parsed))
        assertEquals(parsed, roundTripped)
    }

    @Test
    fun moveTileRespectsBoundariesAndHandlesMissingIdsSafely() {
        val initial = listOf(QsTileId.WIFI, QsTileId.TORCH, QsTileId.LOCK)

        assertEquals(initial, QsTileSpecRegistry.moveTile(initial, QsTileId.WIFI, -1))
        assertEquals(initial, QsTileSpecRegistry.moveTile(initial, QsTileId.LOCK, 1))
        assertEquals(initial, QsTileSpecRegistry.moveTile(initial, QsTileId.TORCH, 0))
        assertEquals(initial, QsTileSpecRegistry.moveTile(initial, QsTileId.NFC, 1))

        assertEquals(
            listOf(QsTileId.TORCH, QsTileId.WIFI, QsTileId.LOCK),
            QsTileSpecRegistry.moveTile(initial, QsTileId.TORCH, -1),
        )
        assertEquals(
            listOf(QsTileId.WIFI, QsTileId.LOCK, QsTileId.TORCH),
            QsTileSpecRegistry.moveTile(initial, QsTileId.TORCH, 1),
        )
    }

    @Test
    fun addRemoveAndAvailableToAddTrackTileCustomizationsAccurately() {
        val subset = listOf(QsTileId.WIFI, QsTileId.TORCH)

        // Adding duplicate returns identical sequence
        assertEquals(subset, QsTileSpecRegistry.addTile(subset, QsTileId.WIFI))

        // Adding new tile appends cleanly
        val added = QsTileSpecRegistry.addTile(subset, QsTileId.SCREENSHOT)
        assertEquals(listOf(QsTileId.WIFI, QsTileId.TORCH, QsTileId.SCREENSHOT), added)

        // Removing removes only matching tile
        val removed = QsTileSpecRegistry.removeTile(added, QsTileId.TORCH)
        assertEquals(listOf(QsTileId.WIFI, QsTileId.SCREENSHOT), removed)

        // availableToAdd matches complement without duplicates
        val available = QsTileSpecRegistry.availableToAdd(removed)
        assertEquals(QsTileId.entries.size - 2, available.size)
        assertFalse(QsTileId.WIFI in available)
        assertFalse(QsTileId.SCREENSHOT in available)
        assertTrue(QsTileId.TORCH in available)
        assertTrue(QsTileId.POWER in available)
    }
}
