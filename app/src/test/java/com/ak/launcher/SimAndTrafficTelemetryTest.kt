package com.ak.launcher

import android.telephony.TelephonyManager
import com.ak.launcher.core.system.TrafficSpeedFormatter
import com.ak.launcher.core.system.defaultTwoSimSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SimAndTrafficTelemetryTest {

    @Test
    fun trafficSpeedFormatterHandlesNegativeBytesKilobytesAndMegabytes() {
        assertEquals("0B/s", TrafficSpeedFormatter.formatRate(-250L))
        assertEquals("0B/s", TrafficSpeedFormatter.formatRate(0L))
        assertEquals("512B/s", TrafficSpeedFormatter.formatRate(512L))
        assertEquals("1K/s", TrafficSpeedFormatter.formatRate(1024L))
        assertEquals("250K/s", TrafficSpeedFormatter.formatRate(250L * 1024L))
        assertEquals("1.5M/s", TrafficSpeedFormatter.formatRate(1572864L))
    }

    @Test
    fun networkTypeShortMapsGenerationsAndUnknownSafely() {
        assertEquals("5G", TrafficSpeedFormatter.networkTypeShort(20))
        assertEquals("4G", TrafficSpeedFormatter.networkTypeShort(TelephonyManager.NETWORK_TYPE_LTE))
        assertEquals("3G", TrafficSpeedFormatter.networkTypeShort(TelephonyManager.NETWORK_TYPE_UMTS))
        assertEquals("2G", TrafficSpeedFormatter.networkTypeShort(TelephonyManager.NETWORK_TYPE_EDGE))
        assertEquals("", TrafficSpeedFormatter.networkTypeShort(0))
    }

    @Test
    fun defaultTwoSimSlotsProvidesSlotsOneAndTwoUnactivated() {
        val slots = defaultTwoSimSlots()
        assertEquals(2, slots.size)
        assertEquals(listOf(1, 2), slots.map { it.slotNumber })
        slots.forEach { slot ->
            assertFalse(slot.isPresent)
            assertFalse(slot.isDataActive)
            assertEquals(0, slot.signalLevel)
        }
    }
}
