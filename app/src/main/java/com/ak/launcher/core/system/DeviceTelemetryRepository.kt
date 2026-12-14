package com.ak.launcher.core.system

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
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
    val batteryTempC: Float = 0f,
    val dayOfMonth: Int = 1,
    val monthShort: String = "JAN",
    val dayOfWeekShort: String = "MON",
    val dateProgress: Float = 0f,
    val storageUsedPercent: Int = 0,
    val storageUsedFraction: Float = 0f,
    val storageFreeGb: Int = 0,
    val memoryUsedPercent: Int = 0,
    val memoryBars: List<Float> = listOf(0f, 0f, 0f, 0f),
    val hour: Int = 0,
    val minute: Int = 0,
    val second: Int = 0,
    val deviceModel: String = Build.MODEL.orEmpty(),
    val androidVersion: String = Build.VERSION.RELEASE.orEmpty(),
    val networkLabel: String = "CHECKING",
    val simSlots: List<SimSlotTelemetry> = defaultTwoSimSlots(),
    val hasPhonePermission: Boolean = false,
    val wifiConnected: Boolean = false,
    val wifiSignalLevel: Int = -1,
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L,
)

@Singleton
class DeviceTelemetryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val simTelemetryRepository: SimTelemetryRepository,
) {
    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    @Volatile
    private var lastStorageReadMs = 0L
    @Volatile
    private var cachedStorage = StorageSnapshot(0, 0f, 0)
    @Volatile
    private var lastMemoryReadMs = 0L
    @Volatile
    private var cachedMemory = MemorySnapshot(0, listOf(0f, 0f, 0f, 0f))
    @Volatile
    private var lastSignalReadMs = 0L
    @Volatile
    private var lastSignalTransport = ""
    @Volatile
    private var cachedSignals = NetworkSignalSnapshot()

    private data class BatteryReading(
        val percent: Int,
        val charging: Boolean,
        val tempC: Float,
    )

    private val batteryFlow: Flow<BatteryReading> = callbackFlow {
        fun readBattery(intent: Intent?): BatteryReading {
            if (intent == null) return BatteryReading(0, false, 0f)
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            return BatteryReading(
                percent = pct.coerceIn(0, 100),
                charging = charging,
                tempC = if (tempTenths > 0) tempTenths / 10f else 0f,
            )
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                return NetworkApi23.readTransport(cm)
            }
            @Suppress("DEPRECATION")
            val info = runCatching { cm.activeNetworkInfo }.getOrNull() ?: return "OFFLINE"
            @Suppress("DEPRECATION")
            if (!info.isConnected) return "OFFLINE"
            @Suppress("DEPRECATION")
            return when (info.type) {
                ConnectivityManager.TYPE_WIFI -> "WIFI"
                ConnectivityManager.TYPE_MOBILE -> "CELLULAR"
                ConnectivityManager.TYPE_ETHERNET -> "ETHERNET"
                ConnectivityManager.TYPE_VPN -> "VPN"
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
        runCatching {
            val cm = connectivityManager ?: return@runCatching
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(callback)
            } else {
                cm.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
            }
        }
        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    private data class ClockSnapshot(
        val dayOfMonth: Int,
        val monthShort: String,
        val dayOfWeekShort: String,
        val dateProgress: Float,
        val hour: Int,
        val minute: Int,
        val second: Int,
        val rxBytesPerSec: Long,
        val txBytesPerSec: Long,
    )

    private val tickFlow: Flow<ClockSnapshot> = flow {
        var prevRx = runCatching { TrafficStats.getTotalRxBytes() }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
        var prevTx = runCatching { TrafficStats.getTotalTxBytes() }.getOrDefault(TrafficStats.UNSUPPORTED.toLong())
        var prevSampleElapsedMs = SystemClock.elapsedRealtime()

        while (true) {
            val screenOn = runCatching { powerManager?.isInteractive != false }.getOrDefault(true)
            val nowElapsed = SystemClock.elapsedRealtime()
            val curRx = if (screenOn) runCatching { TrafficStats.getTotalRxBytes() }.getOrDefault(-1L) else -1L
            val curTx = if (screenOn) runCatching { TrafficStats.getTotalTxBytes() }.getOrDefault(-1L) else -1L
            val dtMs = (nowElapsed - prevSampleElapsedMs).coerceAtLeast(1L)
            val rxRate = if (curRx >= 0L && prevRx >= 0L && curRx >= prevRx) {
                ((curRx - prevRx) * 1000L) / dtMs
            } else {
                0L
            }
            val txRate = if (curTx >= 0L && prevTx >= 0L && curTx >= prevTx) {
                ((curTx - prevTx) * 1000L) / dtMs
            } else {
                0L
            }
            if (curRx >= 0L) prevRx = curRx
            if (curTx >= 0L) prevTx = curTx
            prevSampleElapsedMs = nowElapsed

            val cal = Calendar.getInstance()
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            val monthIdx = cal.get(Calendar.MONTH)
            val dowIdx = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
            emit(
                ClockSnapshot(
                    dayOfMonth = day,
                    monthShort = MONTH_SHORT_NAMES.getOrElse(monthIdx) { "JAN" },
                    dayOfWeekShort = DAY_OF_WEEK_NAMES.getOrElse(dowIdx) { "MON" },
                    dateProgress = day.toFloat() / daysInMonth.toFloat(),
                    hour = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE),
                    second = cal.get(Calendar.SECOND),
                    rxBytesPerSec = rxRate,
                    txBytesPerSec = txRate,
                ),
            )
            delay(if (screenOn) 1_000L else 10_000L)
        }
    }

    val telemetryFlow: Flow<DeviceTelemetry> = combine(
        batteryFlow,
        networkFlow,
        tickFlow,
    ) { battery, networkLabel, clock ->
        val storage = readStorageStats()
        val memory = readMemoryStats()
        val signals = readSignalsCached(networkLabel)
        val rawModel = Build.MODEL.orEmpty()
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
        val modelName = when {
            manufacturer.isBlank() -> rawModel.ifBlank { "Android" }
            rawModel.startsWith(manufacturer, ignoreCase = true) -> rawModel
            rawModel.isBlank() -> manufacturer
            else -> "$manufacturer $rawModel"
        }

        DeviceTelemetry(
            batteryPercent = battery.percent,
            isCharging = battery.charging,
            batteryTempC = battery.tempC,
            dayOfMonth = clock.dayOfMonth,
            monthShort = clock.monthShort,
            dayOfWeekShort = clock.dayOfWeekShort,
            dateProgress = clock.dateProgress,
            storageUsedPercent = storage.usedPercent,
            storageUsedFraction = storage.usedFraction,
            storageFreeGb = storage.freeGb,
            memoryUsedPercent = memory.usedPercent,
            memoryBars = memory.bars,
            hour = clock.hour,
            minute = clock.minute,
            second = clock.second,
            deviceModel = modelName,
            androidVersion = "Android ${Build.VERSION.RELEASE.orEmpty()}",
            networkLabel = networkLabel,
            simSlots = signals.simSlots,
            hasPhonePermission = signals.hasPhonePermission,
            wifiConnected = signals.wifiConnected,
            wifiSignalLevel = signals.wifiSignalLevel,
            rxBytesPerSec = clock.rxBytesPerSec,
            txBytesPerSec = clock.txBytesPerSec,
        )
    }.flowOn(Dispatchers.Default)

    private fun readSignalsCached(networkLabel: String): NetworkSignalSnapshot {
        val now = SystemClock.elapsedRealtime()
        if (lastSignalReadMs > 0L && networkLabel == lastSignalTransport && now - lastSignalReadMs < SIGNAL_TTL_MS) {
            return cachedSignals
        }
        return runCatching {
            simTelemetryRepository.readSnapshot(networkLabel).also {
                cachedSignals = it
                lastSignalTransport = networkLabel
                lastSignalReadMs = now
            }
        }.getOrDefault(cachedSignals)
    }

    private companion object {
        const val STORAGE_TTL_MS = 30_000L
        const val MEMORY_TTL_MS = 5_000L
        const val SIGNAL_TTL_MS = 3_000L
        val MONTH_SHORT_NAMES = listOf(
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
            "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
        )
        val DAY_OF_WEEK_NAMES = listOf(
            "SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT",
        )
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private object NetworkApi23 {
        fun readTransport(cm: ConnectivityManager): String {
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
    }

    private data class StorageSnapshot(
        val usedPercent: Int,
        val usedFraction: Float,
        val freeGb: Int,
    )

    private fun readStorageStats(): StorageSnapshot {
        val now = SystemClock.elapsedRealtime()
        if (lastStorageReadMs > 0L && now - lastStorageReadMs < STORAGE_TTL_MS) {
            return cachedStorage
        }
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
            ).also {
                cachedStorage = it
                lastStorageReadMs = now
            }
        }.getOrDefault(cachedStorage)
    }

    private data class MemorySnapshot(
        val usedPercent: Int,
        val bars: List<Float>,
    )

    private fun readMemoryStats(): MemorySnapshot {
        val now = SystemClock.elapsedRealtime()
        if (lastMemoryReadMs > 0L && now - lastMemoryReadMs < MEMORY_TTL_MS) {
            return cachedMemory
        }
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
                bars = listOf(usedFrac, freeFrac, thresholdFrac, heapFrac),
            ).also {
                cachedMemory = it
                lastMemoryReadMs = now
            }
        }.getOrDefault(cachedMemory)
    }
}
