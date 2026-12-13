package com.ak.launcher.feature.notifications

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
