package com.ak.launcher.feature.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.ak.launcher.core.system.AkAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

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
    val canWriteSystemSettings: Boolean = false,
    val autoBrightnessEnabled: Boolean = false,
    val brightnessFraction: Float = 0.5f,
    val ringerMode: AkRingerMode = AkRingerMode.NORMAL,
    val volumeFraction: Float = 0.5f,
    val ringVolumeFraction: Float = 0.5f,
    val notificationVolumeFraction: Float = 0.5f,
    val alarmVolumeFraction: Float = 0.5f,
)

@Singleton
class SystemPanelController @Inject constructor(
    @ApplicationContext private val context: Context,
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
            canWriteSystemSettings = canWrite,
            autoBrightnessEnabled = autoBrightness,
            brightnessFraction = rawBrightness / 255f,
            ringerMode = ringerMode,
            volumeFraction = streamFraction(AudioManager.STREAM_MUSIC),
            ringVolumeFraction = streamFraction(AudioManager.STREAM_RING),
            notificationVolumeFraction = streamFraction(AudioManager.STREAM_NOTIFICATION),
            alarmVolumeFraction = streamFraction(AudioManager.STREAM_ALARM),
        )
    }

    val snapshotChangesFlow: Flow<SystemControlsSnapshot> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(readSnapshot())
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
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        trySend(readSnapshot())
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun toggleDnd(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            openDndPolicySettings()
            return false
        }
        val nm = notificationManager ?: return false
        return Api23Controls.toggleDnd(nm, onNeedPolicyAccess = ::openDndPolicySettings)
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

    fun openMobileDataSettings() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Api29Controls.internetConnectivityPanelIntent()
        } else {
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
        }
        startSettingsWithFallback(primary, Intent(Settings.ACTION_WIRELESS_SETTINGS))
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

    fun openBatterySaverSettings() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            Api22Controls.batterySaverSettingsIntent()
        } else {
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        }
        startSettingsWithFallback(primary, Intent(Settings.ACTION_SETTINGS))
    }

    fun openHotspotSettings() {
        startSettingsWithFallback(
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openSystemSettings() {
        startSettingsWithFallback(Intent(Settings.ACTION_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    }

    fun openSystemQuickSettingsShade(): Boolean {
        return AkAccessibilityService.openSystemQuickSettings()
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
    }
}
