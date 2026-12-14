package com.ak.launcher.feature.notifications.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.ak.launcher.MainActivity
import com.ak.launcher.R
import com.ak.launcher.core.system.AkAccessibilityService

/**
 * Foreground overlay service providing system-wide HUD status bar and pull-down shade
 * via `SYSTEM_ALERT_WINDOW` (`TYPE_APPLICATION_OVERLAY` / `TYPE_PHONE`) whenever
 * [AkAccessibilityService] is not connected.
 */
class AkStatusOverlayService : Service() {

    private var overlayHost: GlobalShadeOverlayHost? = null

    override fun onCreate() {
        super.onCreate()
        promoteToForeground()
        if (!AkAccessibilityService.isConnected() && GlobalStatusOverlayCoordinator.canDrawOverlays(this)) {
            overlayHost = GlobalShadeOverlayHost(
                serviceContext = this,
                useAccessibilityOverlay = false,
            ).also { host ->
                GlobalStatusOverlayCoordinator.registerAppOverlayHost(host)
                host.start()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (AkAccessibilityService.isConnected() || !GlobalStatusOverlayCoordinator.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        promoteToForeground()
        val host = overlayHost ?: GlobalShadeOverlayHost(
            serviceContext = this,
            useAccessibilityOverlay = false,
        ).also { created ->
            overlayHost = created
            GlobalStatusOverlayCoordinator.registerAppOverlayHost(created)
            created.start()
        }
        host.ensureTriggerAttached()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayHost?.onConfigurationChanged(newConfig)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        GlobalStatusOverlayCoordinator.registerAppOverlayHost(null)
        overlayHost?.destroy()
        overlayHost = null
        super.onDestroy()
    }

    private fun promoteToForeground() {
        val notification = buildForegroundNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Api34Foreground.start(this, NOTIFICATION_ID, notification)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildForegroundNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26Channel.ensureChannel(this)
        }
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(this, 102, launchIntent, pendingFlags)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26Channel.build(this, pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("ak luncher HUD Bar Active")
                .setContentText("Custom status bar active over apps")
                .setPriority(Notification.PRIORITY_MIN)
                .setOngoing(true)
                .setContentIntent(pendingIntent)
                .build()
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26Channel {
        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HUD Status Bar Overlay",
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = "Keeps the ak luncher status bar overlay active across apps"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }

        fun build(context: Context, contentIntent: PendingIntent): Notification {
            return Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("ak luncher HUD Bar")
                .setContentText("Showing status bar over apps")
                .setOngoing(true)
                .setContentIntent(contentIntent)
                .build()
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private object Api34Foreground {
        fun start(service: Service, id: Int, notification: Notification) {
            service.startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        }
    }

    companion object {
        private const val CHANNEL_ID = "ak_hud_status_overlay"
        private const val NOTIFICATION_ID = 4109

        fun startIfPermitted(context: Context) {
            if (!GlobalStatusOverlayCoordinator.canDrawOverlays(context)) return
            val intent = Intent(context.applicationContext, AkStatusOverlayService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stopIfRunning(context: Context) {
            val intent = Intent(context.applicationContext, AkStatusOverlayService::class.java)
            runCatching {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
