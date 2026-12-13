package com.ak.launcher.core.system

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlin.math.roundToInt

data class DeviceTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val dayOfMonth: Int = 1,
    val monthShort: String = "JAN",
    val dateProgress: Float = 0f,
    val storageUsedPercent: Int = 0,
    val storageUsedFraction: Float = 0f,
    val storageFreeGb: Int = 0,
    val memoryUsedPercent: Int = 0,
    val memoryBars: List<Float> = listOf(0f, 0f, 0f, 0f),
    val hour: Int = 0,
    val minute: Int = 0,
    val second: Int = 0,
    val deviceModel: String = Build.MODEL,
    val androidVersion: String = Build.VERSION.RELEASE,
    val networkLabel: String = "CHECKING",
)

@Singleton
class DeviceTelemetryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val batteryFlow: Flow<Pair<Int, Boolean>> = callbackFlow {
        fun readBattery(intent: Intent?): Pair<Int, Boolean> {
            if (intent == null) return 0 to false
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return pct.coerceIn(0, 100) to charging
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(readBattery(intent))
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        trySend(readBattery(sticky))

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }.distinctUntilChanged()

    private val networkFlow: Flow<String> = callbackFlow {
        fun currentTransport(): String {
            val cm = connectivityManager ?: return "UNAVAILABLE"
            val network = cm.activeNetwork ?: return "OFFLINE"
            val caps = cm.getNetworkCapabilities(network) ?: return "OFFLINE"
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "ONLINE"
            }
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentTransport())
            }

            override fun onLost(network: Network) {
                trySend(currentTransport())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(currentTransport())
            }
        }

        trySend(currentTransport())
        runCatching { connectivityManager?.registerDefaultNetworkCallback(callback) }
        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private val tickFlow: Flow<Pair<LocalDate, LocalTime>> = flow {
        while (true) {
            emit(LocalDate.now() to LocalTime.now())
            delay(1_000L)
        }
    }

    val telemetryFlow: Flow<DeviceTelemetry> = combine(
        batteryFlow,
        networkFlow,
        tickFlow,
    ) { (batteryPct, charging), networkLabel, (date, time) ->
        val storage = readStorageStats()
        val memory = readMemoryStats()
        val manufacturer = Build.MANUFACTURER.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
        val modelName = if (Build.MODEL.startsWith(manufacturer, ignoreCase = true)) {
            Build.MODEL
        } else {
            "$manufacturer ${Build.MODEL}"
        }

        DeviceTelemetry(
            batteryPercent = batteryPct,
            isCharging = charging,
            dayOfMonth = date.dayOfMonth,
            monthShort = date.month.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(Locale.US),
            dateProgress = date.dayOfMonth.toFloat() / date.lengthOfMonth().coerceAtLeast(1),
            storageUsedPercent = storage.usedPercent,
            storageUsedFraction = storage.usedFraction,
            storageFreeGb = storage.freeGb,
            memoryUsedPercent = memory.usedPercent,
            memoryBars = memory.bars,
            hour = time.hour,
            minute = time.minute,
            second = time.second,
            deviceModel = modelName,
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            networkLabel = networkLabel,
        )
    }.flowOn(Dispatchers.Default)

    private data class StorageSnapshot(
        val usedPercent: Int,
        val usedFraction: Float,
        val freeGb: Int,
    )

    private fun readStorageStats(): StorageSnapshot {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val avail = stat.availableBytes.coerceIn(0L, total)
            val usedFraction = ((total - avail).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val freeGb = (avail / (1024L * 1024L * 1024L)).toInt()
            StorageSnapshot(
                usedPercent = (usedFraction * 100f).roundToInt(),
                usedFraction = usedFraction,
                freeGb = freeGb,
            )
        }.getOrDefault(StorageSnapshot(0, 0f, 0))
    }

    private data class MemorySnapshot(
        val usedPercent: Int,
        val bars: List<Float>,
    )

    private fun readMemoryStats(): MemorySnapshot {
        return runCatching {
            val memInfo = ActivityManager.MemoryInfo()
            activityManager?.getMemoryInfo(memInfo)
            val total = memInfo.totalMem.coerceAtLeast(1L)
            val avail = memInfo.availMem.coerceIn(0L, total)
            val usedFrac = ((total - avail).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val freeFrac = (avail.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val thresholdFrac = (memInfo.threshold.toFloat() / total.toFloat()).coerceIn(0f, 1f)

            val runtime = Runtime.getRuntime()
            val maxHeap = runtime.maxMemory().coerceAtLeast(1L)
            val usedHeap = (runtime.totalMemory() - runtime.freeMemory()).coerceIn(0L, maxHeap)
            val heapFrac = (usedHeap.toFloat() / maxHeap.toFloat()).coerceIn(0f, 1f)

            MemorySnapshot(
                usedPercent = (usedFrac * 100f).roundToInt(),
                bars = listOf(usedFrac, freeFrac, heapFrac, thresholdFrac),
            )
        }.getOrDefault(MemorySnapshot(0, listOf(0f, 0f, 0f, 0f)))
    }
}
