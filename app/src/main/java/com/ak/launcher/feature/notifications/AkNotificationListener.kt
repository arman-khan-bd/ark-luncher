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
 * Supports expand/collapse extras, images, conversations, silent ranking, ongoing/progress,
 * inline replies, actions, snoozing, local history, and per-app pin/hide rules.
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
        refreshAll(safeCurrentRanking())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        refreshAll(rankingMap ?: safeCurrentRanking())
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { repository.recordNotificationRemoved(it.key, reason = -1) }
        refreshAll(safeCurrentRanking())
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
        reason: Int,
    ) {
        sbn?.let { repository.recordNotificationRemoved(it.key, reason = reason) }
        refreshAll(rankingMap ?: safeCurrentRanking())
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        refreshAll(rankingMap ?: safeCurrentRanking())
    }

    private fun refreshAll(rankingMap: RankingMap?) {
        runCatching {
            val active = activeNotifications
            repository.refreshFromNotifications(active, rankingMap)
        }
    }

    private fun safeCurrentRanking(): RankingMap? = runCatching { currentRanking }.getOrNull()
}
