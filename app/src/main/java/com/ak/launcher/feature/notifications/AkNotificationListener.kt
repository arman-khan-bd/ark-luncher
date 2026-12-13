package com.ak.launcher.feature.notifications

import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NotificationListenerEntryPoint {
    fun notificationRepository(): NotificationRepository
}

/**
 * Optional system notification listener feeding ak luncher's "System log" panel.
 * The launcher keeps working completely if notification access is not granted.
 */
class AkNotificationListener : NotificationListenerService() {

    private val repository: NotificationRepository by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            NotificationListenerEntryPoint::class.java,
        ).notificationRepository()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return super.onBind(intent).also {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                repository.attachListener(this)
            }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            repository.detachListener(this)
        }
        return super.onUnbind(intent)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        repository.attachListener(this)
    }

    override fun onListenerDisconnected() {
        repository.detachListener(this)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        repository.refreshFromNotifications(runCatching { activeNotifications }.getOrNull())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        repository.refreshFromNotifications(runCatching { activeNotifications }.getOrNull())
    }
}
