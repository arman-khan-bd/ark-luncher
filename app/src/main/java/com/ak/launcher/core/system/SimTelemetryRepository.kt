package com.ak.launcher.core.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class SimSlotTelemetry(
    val slotNumber: Int,
    val isPresent: Boolean = false,
    val isDataActive: Boolean = false,
    val signalLevel: Int = 0, // 0..4
    val carrierLabel: String = "",
    val networkTypeLabel: String = "",
)

data class NetworkSignalSnapshot(
    val simSlots: List<SimSlotTelemetry> = defaultTwoSimSlots(),
    val hasPhonePermission: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiSignalLevel: Int = -1, // -1 disconnected, 0..4 strength
)

fun defaultTwoSimSlots(): List<SimSlotTelemetry> = listOf(
    SimSlotTelemetry(slotNumber = 1),
    SimSlotTelemetry(slotNumber = 2),
)

object TrafficSpeedFormatter {
    fun formatRate(bytesPerSec: Long): String {
        val safe = bytesPerSec.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "${safe}B/s"
            safe < 1024L * 1024L -> "${safe / 1024L}K/s"
            else -> String.format(Locale.US, "%.1fM/s", safe / (1024.0 * 1024.0))
        }
    }

    fun networkTypeShort(networkType: Int): String = when (networkType) {
        20 -> "5G" // TelephonyManager.NETWORK_TYPE_NR (API 29)
        TelephonyManager.NETWORK_TYPE_LTE -> "4G"
        TelephonyManager.NETWORK_TYPE_UMTS,
        TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_EVDO_B,
        TelephonyManager.NETWORK_TYPE_EHRPD,
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_EDGE,
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT,
        TelephonyManager.NETWORK_TYPE_IDEN -> "2G"
        else -> ""
    }
}

@Singleton
class SimTelemetryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readSnapshot(currentTransportLabel: String): NetworkSignalSnapshot {
        val hasPerm = hasPhoneStatePermission()
        val cr = context.contentResolver
        val airplaneOn = runCatching {
            Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)
        val mobileDataSettingOn = runCatching {
            Settings.Global.getInt(cr, "mobile_data", 1) != 0
        }.getOrDefault(false)
        val dataActive = mobileDataSettingOn && !airplaneOn

        val wifiConnected = currentTransportLabel == "WIFI"
        val wifiLevel = if (wifiConnected) readWifiLevelSafe() else -1

        val slots = readSimSlots(
            hasPermission = hasPerm,
            airplaneOn = airplaneOn,
            mobileDataOn = dataActive,
            cellularConnected = currentTransportLabel == "CELLULAR",
        )

        return NetworkSignalSnapshot(
            simSlots = slots,
            hasPhonePermission = hasPerm,
            wifiConnected = wifiConnected,
            wifiSignalLevel = wifiLevel,
        )
    }

    private fun readSimSlots(
        hasPermission: Boolean,
        airplaneOn: Boolean,
        mobileDataOn: Boolean,
        cellularConnected: Boolean,
    ): List<SimSlotTelemetry> {
        if (hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            val apiSlots = Api22Sim.readTwoSlots(
                context = context,
                baseTm = telephonyManager,
                airplaneOn = airplaneOn,
                mobileDataOn = mobileDataOn,
                cellularConnected = cellularConnected,
            )
            if (apiSlots != null) return apiSlots
        }

        // Graceful fallback when READ_PHONE_STATE is denied or pre-API 22
        val ready = runCatching {
            telephonyManager?.simState == TelephonyManager.SIM_STATE_READY
        }.getOrDefault(false)
        val fallbackLevel = when {
            airplaneOn || !ready -> 0
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
                Api28Sim.readLevel(telephonyManager) ?: if (cellularConnected) 3 else 2
            cellularConnected -> 3
            else -> 2
        }
        val slot1 = SimSlotTelemetry(
            slotNumber = 1,
            isPresent = ready,
            isDataActive = ready && mobileDataOn && !airplaneOn,
            signalLevel = fallbackLevel,
            carrierLabel = if (ready) {
                runCatching { telephonyManager?.networkOperatorName.orEmpty() }.getOrDefault("")
            } else {
                ""
            },
        )
        return listOf(slot1, SimSlotTelemetry(slotNumber = 2))
    }

    @Suppress("DEPRECATION")
    private fun readWifiLevelSafe(): Int {
        val wm = wifiManager ?: return 2
        return runCatching {
            val info = wm.connectionInfo ?: return 2
            val rssi = info.rssi
            // On some OEMs without Location permission, rssi reads -127 while connected over Wi-Fi
            if (rssi <= -127) return 3
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Api30Wifi.level(wm, rssi)
            } else {
                WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
            }
        }.getOrDefault(2)
    }

    @RequiresApi(Build.VERSION_CODES.LOLLIPOP_MR1)
    private object Api22Sim {
        @SuppressLint("MissingPermission")
        fun readTwoSlots(
            context: Context,
            baseTm: TelephonyManager?,
            airplaneOn: Boolean,
            mobileDataOn: Boolean,
            cellularConnected: Boolean,
        ): List<SimSlotTelemetry>? {
            val sm = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                ?: return null
            val activeSubs = runCatching { sm.activeSubscriptionInfoList }.getOrNull() ?: return null
            val defaultDataSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Api24Sim.defaultDataSubId()
            } else {
                activeSubs.firstOrNull()?.subscriptionId ?: -1
            }

            val slotMap = mutableMapOf<Int, SimSlotTelemetry>()
            activeSubs.sortedBy { it.simSlotIndex }.forEach { info ->
                val slotNum = (info.simSlotIndex + 1).coerceIn(1, 2)
                val subId = info.subscriptionId
                val isPrimaryDataSub = if (defaultDataSubId > 0) {
                    subId == defaultDataSubId
                } else {
                    slotNum == 1
                }
                val subTm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    Api24Sim.forSubscription(baseTm, subId) ?: baseTm
                } else {
                    baseTm
                }
                val level = when {
                    airplaneOn -> 0
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
                        Api28Sim.readLevel(subTm) ?: if (isPrimaryDataSub && cellularConnected) 3 else 2
                    isPrimaryDataSub && cellularConnected -> 3
                    else -> 2
                }
                val netType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    Api24Sim.dataNetworkLabel(subTm)
                } else {
                    ""
                }
                if (!slotMap.containsKey(slotNum)) {
                    slotMap[slotNum] = SimSlotTelemetry(
                        slotNumber = slotNum,
                        isPresent = true,
                        isDataActive = mobileDataOn && isPrimaryDataSub && !airplaneOn,
                        signalLevel = level.coerceIn(0, 4),
                        carrierLabel = info.displayName?.toString().orEmpty(),
                        networkTypeLabel = netType,
                    )
                }
            }
            return listOf(
                slotMap[1] ?: SimSlotTelemetry(slotNumber = 1),
                slotMap[2] ?: SimSlotTelemetry(slotNumber = 2),
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private object Api24Sim {
        fun defaultDataSubId(): Int = runCatching {
            SubscriptionManager.getDefaultDataSubscriptionId()
        }.getOrDefault(-1)

        fun forSubscription(baseTm: TelephonyManager?, subId: Int): TelephonyManager? =
            runCatching { baseTm?.createForSubscriptionId(subId) }.getOrNull()

        @SuppressLint("MissingPermission")
        fun dataNetworkLabel(tm: TelephonyManager?): String {
            val code = runCatching { tm?.dataNetworkType ?: 0 }.getOrDefault(0)
            return TrafficSpeedFormatter.networkTypeShort(code)
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private object Api28Sim {
        fun readLevel(tm: TelephonyManager?): Int? {
            return runCatching { tm?.signalStrength?.level?.coerceIn(0, 4) }.getOrNull()
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private object Api30Wifi {
        fun level(wm: WifiManager, rssi: Int): Int {
            val max = wm.maxSignalLevel.coerceAtLeast(1)
            val raw = wm.calculateSignalLevel(rssi).coerceIn(0, max)
            return ((raw.toFloat() / max.toFloat()) * 4f).roundToInt().coerceIn(0, 4)
        }
    }
}
