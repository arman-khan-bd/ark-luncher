package com.ak.launcher.feature.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

data class SystemControlsSnapshot(
    val dndEnabled: Boolean = false,
    val dndAccessGranted: Boolean = false,
    val autoRotateEnabled: Boolean = false,
    val canWriteSystemSettings: Boolean = false,
    val brightnessFraction: Float = 0.5f,
    val volumeFraction: Float = 0.5f,
)

@Singleton
class SystemPanelController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun readSnapshot(): SystemControlsSnapshot {
        val (dndAccess, dndOn) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.readDnd(notificationManager)
        } else {
            false to false
        }
        val canWrite = canWriteSystemSettingsCompat()
        val autoRotate = Settings.System.getInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0,
        ) == 1
        val rawBrightness = Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS,
            128,
        ).coerceIn(0, 255)

        val maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
        val curVol = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0).coerceIn(0, maxVol)

        return SystemControlsSnapshot(
            dndEnabled = dndOn,
            dndAccessGranted = dndAccess,
            autoRotateEnabled = autoRotate,
            canWriteSystemSettings = canWrite,
            brightnessFraction = rawBrightness / 255f,
            volumeFraction = curVol.toFloat() / maxVol.toFloat(),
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
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        trySend(readSnapshot())
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    /**
     * Toggles Do Not Disturb if policy access is granted; otherwise opens DND access settings.
     * Returns true if toggled directly, false if user settings was opened.
     */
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

    /**
     * Toggles system Auto-Rotation if WRITE_SETTINGS is granted; otherwise opens Write Settings page.
     */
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

    private fun canWriteSystemSettingsCompat(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Controls.canWrite(context)
        } else {
            // Granted at install time on Android 5.0/5.1 (API 21-22) via manifest permission
            true
        }
    }

    fun setMusicVolume(fraction: Float) {
        val am = audioManager ?: return
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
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
}
