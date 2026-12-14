package com.ak.launcher.feature.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.ak.launcher.core.system.AkAccessibilityService
import com.ak.launcher.core.system.DeviceActionController
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

enum class QsDispatchOutcome {
    UPDATED_LOCALLY,
    CLOSE_SHADE_AND_WAIT,
    OPENED_EXTERNAL_PAGE,
}

data class SystemControlsSnapshot(
    val wifiEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val dndEnabled: Boolean = false,
    val dndAccessGranted: Boolean = false,
    val autoRotateEnabled: Boolean = false,
    val airplaneModeEnabled: Boolean = false,
    val batterySaverEnabled: Boolean = false,
    val locationEnabled: Boolean = false,
    val hotspotEnabled: Boolean = false,
    val nfcEnabled: Boolean = false,
    val nfcSupported: Boolean = false,
    val darkModeEnabled: Boolean = false,
    val canWriteSystemSettings: Boolean = false,
    val autoBrightnessEnabled: Boolean = false,
    val brightnessFraction: Float = 0.5f,
    val ringerMode: AkRingerMode = AkRingerMode.NORMAL,
    val volumeFraction: Float = 0.5f,
    val ringVolumeFraction: Float = 0.5f,
    val notificationVolumeFraction: Float = 0.5f,
    val alarmVolumeFraction: Float = 0.5f,
    val accessibilityReady: Boolean = false,
    val screenshotSupported: Boolean = AkAccessibilityService.isScreenshotSupported(),
    val lockSupported: Boolean = AkAccessibilityService.isLockScreenSupported(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
)

@Singleton
class SystemPanelController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val actionController: DeviceActionController,
    private val shizukuBridge: ShizukuBridge,
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun readSnapshot(): SystemControlsSnapshot {
        val (dndAccess, dndOn) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.readDnd(notificationManager)
        } else {
            false to false
        }
        val canWrite = canWriteSystemSettingsCompat()
        val cr = context.contentResolver
        val autoRotate = runCatching {
            Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)

        val autoBrightness = runCatching {
            Settings.System.getInt(
                cr,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)

        val rawBrightness = runCatching {
            Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128).coerceIn(0, 255)

        val wifiOn = runCatching {
            Settings.Global.getInt(cr, Settings.Global.WIFI_ON, 0) != 0
        }.getOrDefault(false)

        val btOn = runCatching {
            Settings.Global.getInt(cr, Settings.Global.BLUETOOTH_ON, 0) != 0
        }.getOrDefault(false)

        val mobileDataOn = runCatching {
            Settings.Global.getInt(cr, "mobile_data", 1) != 0
        }.getOrDefault(false)

        val airplaneOn = runCatching {
            Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)

        val batterySaverOn = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)

        val locationOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Api28Controls.isLocationEnabled(locationManager)
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                Settings.Secure.getInt(cr, Settings.Secure.LOCATION_MODE, 0) != 0
            }.getOrDefault(false)
        }

        val nfcAdapter = if (hasNfcHardware) runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull() else null
        val nfcOn = runCatching { nfcAdapter?.isEnabled == true }.getOrDefault(false)

        val darkModeOn = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val hotspotOn = readStickyHotspotState()

        val ringerMode = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> AkRingerMode.VIBRATE
            AudioManager.RINGER_MODE_SILENT -> AkRingerMode.SILENT
            else -> AkRingerMode.NORMAL
        }

        return SystemControlsSnapshot(
            wifiEnabled = wifiOn,
            bluetoothEnabled = btOn,
            mobileDataEnabled = mobileDataOn,
            dndEnabled = dndOn,
            dndAccessGranted = dndAccess,
            autoRotateEnabled = autoRotate,
            airplaneModeEnabled = airplaneOn,
            batterySaverEnabled = batterySaverOn,
            locationEnabled = locationOn,
            hotspotEnabled = hotspotOn,
            nfcEnabled = nfcOn,
            nfcSupported = nfcAdapter != null,
            darkModeEnabled = darkModeOn,
            canWriteSystemSettings = canWrite,
            autoBrightnessEnabled = autoBrightness,
            brightnessFraction = rawBrightness / 255f,
            ringerMode = ringerMode,
            volumeFraction = streamFraction(AudioManager.STREAM_MUSIC),
            ringVolumeFraction = streamFraction(AudioManager.STREAM_RING),
            notificationVolumeFraction = streamFraction(AudioManager.STREAM_NOTIFICATION),
            alarmVolumeFraction = streamFraction(AudioManager.STREAM_ALARM),
            accessibilityReady = AkAccessibilityService.isConnected(),
            screenshotSupported = AkAccessibilityService.isScreenshotSupported(),
            lockSupported = AkAccessibilityService.isLockScreenSupported(),
            shizukuStatus = shizukuBridge.refreshStatus(),
        )
    }

    private fun readStickyHotspotState(): Boolean {
        return runCatching {
            val sticky = context.registerReceiver(null, IntentFilter(ACTION_WIFI_AP_STATE_CHANGED))
            sticky?.getIntExtra(EXTRA_WIFI_AP_STATE, -1) == WIFI_AP_STATE_ENABLED
        }.getOrDefault(false)
    }

    private val hasNfcHardware: Boolean by lazy {
        runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC) }.getOrDefault(false)
    }

    val snapshotChangesFlow: Flow<SystemControlsSnapshot> = callbackFlow {
        var latest = readSnapshot()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action
                latest = if (action == "android.media.VOLUME_CHANGED_ACTION") {
                    latest.copy(
                        volumeFraction = streamFraction(AudioManager.STREAM_MUSIC),
                        ringVolumeFraction = streamFraction(AudioManager.STREAM_RING),
                        notificationVolumeFraction = streamFraction(AudioManager.STREAM_NOTIFICATION),
                        alarmVolumeFraction = streamFraction(AudioManager.STREAM_ALARM),
                    )
                } else {
                    readSnapshot()
                }
                trySend(latest)
            }
        }
        val filter = IntentFilter().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Api23Controls.addDndFilterActions(this)
            }
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction("android.bluetooth.adapter.action.STATE_CHANGED")
            addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
            addAction(ACTION_WIFI_AP_STATE_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
        trySend(latest)
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // ---- Direct Controls ----

    fun toggleTorch() = actionController.toggleTorch()

    fun toggleDnd(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            openDndPolicySettings()
            return false
        }
        val nm = notificationManager ?: return false
        return Api23Controls.toggleDnd(nm, onNeedPolicyAccess = ::openDndPolicySettings)
    }

    fun toggleAutoRotate(): Boolean {
        if (!canWriteSystemSettingsCompat()) {
            openWriteSettingsPermission()
            return false
        }
        val current = Settings.System.getInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0,
        )
        val next = if (current == 1) 0 else 1
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next)
            true
        }.getOrDefault(false)
    }

    fun toggleAutoBrightness(): Boolean {
        if (!canWriteSystemSettingsCompat()) {
            openWriteSettingsPermission()
            return false
        }
        val current = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
        val next = if (current == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, next)
            true
        }.getOrDefault(false)
    }

    fun setSystemBrightness(fraction: Float): Boolean {
        if (!canWriteSystemSettingsCompat()) return false
        val value = (fraction.coerceIn(0.02f, 1f) * 255f).roundToInt().coerceIn(5, 255)
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            true
        }.getOrDefault(false)
    }

    fun cycleRingerMode(): AkRingerMode {
        val currentSnap = readSnapshot()
        val next = NotificationShadeLogic.nextRingerMode(
            current = currentSnap.ringerMode,
            dndPolicyGranted = currentSnap.dndAccessGranted,
        )
        val platformMode = when (next) {
            AkRingerMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
            AkRingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            AkRingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        }
        return runCatching {
            audioManager?.ringerMode = platformMode
            next
        }.getOrDefault(currentSnap.ringerMode)
    }

    fun setMusicVolume(fraction: Float) = setStreamVolume(AudioManager.STREAM_MUSIC, fraction)

    fun setRingVolume(fraction: Float) = setStreamVolume(AudioManager.STREAM_RING, fraction)

    fun setNotificationVolume(fraction: Float) = setStreamVolume(AudioManager.STREAM_NOTIFICATION, fraction)

    fun setAlarmVolume(fraction: Float) = setStreamVolume(AudioManager.STREAM_ALARM, fraction)

    private fun setStreamVolume(streamType: Int, fraction: Float) {
        val am = audioManager ?: return
        val maxVol = am.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching {
            am.setStreamVolume(streamType, target, 0)
        }
    }

    private fun streamFraction(streamType: Int): Float {
        val am = audioManager ?: return 0.5f
        val maxVol = am.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val curVol = am.getStreamVolume(streamType).coerceIn(0, maxVol)
        return curVol.toFloat() / maxVol.toFloat()
    }

    suspend fun triggerScreenshot(): Boolean {
        if (AkAccessibilityService.takeScreenshot()) return true
        if (shizukuBridge.isReady()) {
            return shizukuBridge.runShellCommand("input keyevent 120")
        }
        return false
    }

    suspend fun triggerLockScreen(): Boolean {
        if (AkAccessibilityService.lockScreen()) return true
        if (shizukuBridge.isReady()) {
            return shizukuBridge.runShellCommand("input keyevent 26")
        }
        return false
    }

    fun triggerPowerMenu(): Boolean = AkAccessibilityService.openPowerMenu()

    // ---- Optional Shizuku Direct Toggles (return true if switched directly) ----

    suspend fun toggleWifiDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().wifiEnabled
            if (shizukuBridge.runShellCommand("svc wifi ${if (target) "enable" else "disable"}")) {
                return true
            }
        }
        if (forceSettings) openWifiFullSettings() else actionController.openWifiPanel()
        return false
    }

    suspend fun toggleMobileDataDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().mobileDataEnabled
            if (shizukuBridge.runShellCommand("svc data ${if (target) "enable" else "disable"}")) {
                return true
            }
        }
        if (forceSettings) openMobileDataFullSettings() else openMobileDataSettings()
        return false
    }

    suspend fun toggleBluetoothDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().bluetoothEnabled
            val stateWord = if (target) "enable" else "disable"
            val ok = shizukuBridge.runShellCommand("svc bluetooth $stateWord || cmd bluetooth_manager $stateWord")
            if (ok) return true
        }
        actionController.openBluetoothPanel()
        return false
    }

    suspend fun toggleAirplaneDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().airplaneModeEnabled
            val cmd = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "cmd connectivity airplane-mode ${if (target) "enable" else "disable"}"
            } else {
                "settings put global airplane_mode_on ${if (target) 1 else 0} && " +
                    "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $target"
            }
            if (shizukuBridge.runShellCommand(cmd)) return true
        }
        openAirplaneSettings()
        return false
    }

    suspend fun toggleHotspotDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val cur = readSnapshot().hotspotEnabled
            val cmd = if (cur) "cmd wifi stop-softap" else "cmd wifi start-softap"
            if (shizukuBridge.runShellCommand(cmd)) return true
        }
        openHotspotSettings()
        return false
    }

    suspend fun toggleLocationDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().locationEnabled
            val cmd = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "cmd location set-location-enabled $target"
            } else {
                "settings put secure location_mode ${if (target) 3 else 0}"
            }
            if (shizukuBridge.runShellCommand(cmd)) return true
        }
        openLocationSettings()
        return false
    }

    suspend fun toggleNfcDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady() && readSnapshot().nfcSupported) {
            val target = !readSnapshot().nfcEnabled
            if (shizukuBridge.runShellCommand("svc nfc ${if (target) "enable" else "disable"}")) {
                return true
            }
        }
        openNfcSettings()
        return false
    }

    suspend fun toggleBatterySaverDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady()) {
            val target = !readSnapshot().batterySaverEnabled
            val num = if (target) 1 else 0
            val ok = shizukuBridge.runShellCommand("cmd power set-mode $num || settings put global low_power $num")
            if (ok) return true
        }
        openBatterySaverSettings()
        return false
    }

    suspend fun toggleDarkModeDirectOrSettings(forceSettings: Boolean = false): Boolean {
        if (!forceSettings && shizukuBridge.isReady() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val target = !readSnapshot().darkModeEnabled
            if (shizukuBridge.runShellCommand("cmd uimode night ${if (target) "yes" else "no"}")) {
                return true
            }
        }
        openDisplaySettings()
        return false
    }

    // ---- Settings Openers (Tap fallback + Long-Press Settings) ----

    fun openWifiFullSettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openBluetoothSettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openMobileDataSettings() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Api29Controls.internetConnectivityPanelIntent()
        } else {
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
        }
        startSettingsWithFallback(primary, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openMobileDataFullSettings() {
        startSettingsWithFallback(
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
    }

    fun openLocationSettings() {
        startSettingsWithFallback(
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openAirplaneSettings() {
        startSettingsWithFallback(
            Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
    }

    fun openNfcSettings() {
        startSettingsWithFallback(
            Intent(Settings.ACTION_NFC_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
    }

    fun openBatterySaverSettings() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            Api22Controls.batterySaverSettingsIntent()
        } else {
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        }
        startSettingsWithFallback(primary, Intent(Settings.ACTION_SETTINGS))
    }

    fun openHotspotSettings() {
        val tetherIntent = Intent().setClassName(
            "com.android.settings",
            "com.android.settings.TetherSettings",
        )
        startSettingsWithFallback(tetherIntent, Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }

    fun openDisplaySettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_DISPLAY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openVolumeOrSoundSettings() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Api29Controls.volumePanelIntent()
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }
        startSettingsWithFallback(primary, Intent(Settings.ACTION_SOUND_SETTINGS))
    }

    fun openSoundSettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_SOUND_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openSecuritySettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_SECURITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openAccessibilitySettings() {
        actionController.openAccessibilitySettings()
    }

    fun openDndPolicySettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.policySettingsIntent()
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWriteSettingsPermission() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.writeSettingsIntent(context.packageName)
        } else {
            Intent(Settings.ACTION_DISPLAY_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSystemSettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openClockAlarms() {
        startSettingsWithFallback(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(Settings.ACTION_DATE_SETTINGS),
        )
    }

    fun openCalendarApp() {
        val calendarIntent = runCatching {
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
        }.getOrElse {
            Intent(Settings.ACTION_DATE_SETTINGS)
        }
        startSettingsWithFallback(calendarIntent, Intent(Settings.ACTION_DATE_SETTINGS))
    }

    fun openBatteryUsage() {
        val primary = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            Api22Controls.batterySaverSettingsIntent()
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        startSettingsWithFallback(primary, fallback)
    }

    fun openSystemQuickSettingsShade(): Boolean {
        return AkAccessibilityService.openSystemQuickSettings()
    }

    fun requestOrOpenShizuku(): Boolean = shizukuBridge.requestPermissionOrOpenManager()

    /**
     * Executes a Quick Settings tile tap, prioritizing direct hardware/system APIs,
     * falling back to optional Shizuku commands where permitted, or opening the
     * matching system settings page / Internet connectivity panel cleanly.
     */
    suspend fun executeQsTileTap(
        tile: QsTileId,
        onShadeHiddenForGlobalAction: (() -> Unit)? = null,
    ): QsDispatchOutcome = when (tile) {
        QsTileId.WIFI -> if (toggleWifiDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.BLUETOOTH -> if (toggleBluetoothDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.TORCH -> {
            toggleTorch()
            QsDispatchOutcome.UPDATED_LOCALLY
        }
        QsTileId.DND -> if (toggleDnd()) QsDispatchOutcome.UPDATED_LOCALLY else QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        QsTileId.RINGER -> {
            cycleRingerMode()
            QsDispatchOutcome.UPDATED_LOCALLY
        }
        QsTileId.MOBILE_DATA -> if (toggleMobileDataDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.ROTATE -> if (toggleAutoRotate()) QsDispatchOutcome.UPDATED_LOCALLY else QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        QsTileId.AUTO_BRIGHTNESS -> if (toggleAutoBrightness()) QsDispatchOutcome.UPDATED_LOCALLY else QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        QsTileId.DARK_MODE -> if (toggleDarkModeDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.LOCATION -> if (toggleLocationDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.HOTSPOT -> if (toggleHotspotDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.NFC -> if (toggleNfcDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.BATTERY_SAVER -> if (toggleBatterySaverDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.AIRPLANE -> if (toggleAirplaneDirectOrSettings()) {
            delay(120L)
            QsDispatchOutcome.UPDATED_LOCALLY
        } else {
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
        QsTileId.SCREENSHOT -> {
            val canRun = (AkAccessibilityService.isScreenshotSupported() && AkAccessibilityService.isConnected()) ||
                shizukuBridge.isReady()
            if (canRun) {
                onShadeHiddenForGlobalAction?.invoke()
                delay(120L)
                triggerScreenshot()
                QsDispatchOutcome.CLOSE_SHADE_AND_WAIT
            } else {
                openAccessibilitySettings()
                QsDispatchOutcome.OPENED_EXTERNAL_PAGE
            }
        }
        QsTileId.LOCK -> {
            val canRun = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && AkAccessibilityService.isConnected()) ||
                shizukuBridge.isReady()
            if (canRun) {
                onShadeHiddenForGlobalAction?.invoke()
                delay(120L)
                triggerLockScreen()
                QsDispatchOutcome.CLOSE_SHADE_AND_WAIT
            } else {
                openAccessibilitySettings()
                QsDispatchOutcome.OPENED_EXTERNAL_PAGE
            }
        }
        QsTileId.POWER -> {
            if (AkAccessibilityService.isConnected()) {
                onShadeHiddenForGlobalAction?.invoke()
                delay(120L)
                triggerPowerMenu()
                QsDispatchOutcome.CLOSE_SHADE_AND_WAIT
            } else {
                openAccessibilitySettings()
                QsDispatchOutcome.OPENED_EXTERNAL_PAGE
            }
        }
        QsTileId.SETTINGS -> {
            openSystemSettings()
            QsDispatchOutcome.OPENED_EXTERNAL_PAGE
        }
    }

    /** Opens the relevant Android Settings screen when the user long-presses a QS tile. */
    fun openQsTileSettings(tile: QsTileId) {
        when (tile) {
            QsTileId.WIFI -> openWifiFullSettings()
            QsTileId.BLUETOOTH -> openBluetoothSettings()
            QsTileId.TORCH -> openDisplaySettings()
            QsTileId.DND -> openDndPolicySettings()
            QsTileId.RINGER -> openSoundSettings()
            QsTileId.MOBILE_DATA -> openMobileDataFullSettings()
            QsTileId.ROTATE -> openDisplaySettings()
            QsTileId.AUTO_BRIGHTNESS -> openDisplaySettings()
            QsTileId.DARK_MODE -> openDisplaySettings()
            QsTileId.LOCATION -> openLocationSettings()
            QsTileId.HOTSPOT -> openHotspotSettings()
            QsTileId.NFC -> openNfcSettings()
            QsTileId.BATTERY_SAVER -> openBatterySaverSettings()
            QsTileId.AIRPLANE -> openAirplaneSettings()
            QsTileId.SCREENSHOT -> openAccessibilitySettings()
            QsTileId.LOCK -> openSecuritySettings()
            QsTileId.POWER -> openAccessibilitySettings()
            QsTileId.SETTINGS -> openSystemSettings()
        }
    }

    private fun startSettingsWithFallback(primary: Intent, fallback: Intent) {
        val startedPrimary = runCatching {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(primary)
            true
        }.getOrDefault(false)
        if (!startedPrimary) {
            runCatching {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            }
        }
    }

    private fun canWriteSystemSettingsCompat(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.canWrite(context)
        } else {
            true
        }
    }

    @RequiresApi(Build.VERSION_CODES.LOLLIPOP_MR1)
    private object Api22Controls {
        fun batterySaverSettingsIntent(): Intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private object Api23Controls {
        fun readDnd(nm: NotificationManager?): Pair<Boolean, Boolean> {
            val access = nm?.isNotificationPolicyAccessGranted == true
            val on = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            return access to on
        }

        fun addDndFilterActions(filter: IntentFilter) {
            filter.addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            filter.addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED)
        }

        fun toggleDnd(nm: NotificationManager, onNeedPolicyAccess: () -> Unit): Boolean {
            if (!nm.isNotificationPolicyAccessGranted) {
                onNeedPolicyAccess()
                return false
            }
            val next = if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            return runCatching {
                nm.setInterruptionFilter(next)
                true
            }.getOrDefault(false)
        }

        fun policySettingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

        fun canWrite(context: Context): Boolean = Settings.System.canWrite(context)

        fun writeSettingsIntent(packageName: String): Intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName"),
        )
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private object Api28Controls {
        fun isLocationEnabled(lm: LocationManager?): Boolean = lm?.isLocationEnabled == true
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object Api29Controls {
        fun internetConnectivityPanelIntent(): Intent = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        fun volumePanelIntent(): Intent = Intent(Settings.Panel.ACTION_VOLUME)
    }

    private companion object {
        const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        const val EXTRA_WIFI_AP_STATE = "wifi_state"
        const val WIFI_AP_STATE_ENABLED = 13
    }
}
