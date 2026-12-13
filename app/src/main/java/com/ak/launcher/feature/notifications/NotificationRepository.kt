package com.ak.launcher.feature.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotificationReplyAction(
    val label: String,
    val remoteInput: RemoteInput,
    val actionIntent: PendingIntent,
)

data class NotificationEntryModel(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long,
    val isClearable: Boolean,
    val contentIntent: PendingIntent?,
    val replyAction: NotificationReplyAction?,
)

data class AppNotificationGroup(
    val packageName: String,
    val appName: String,
    val appIcon: ImageBitmap?,
    val latestPostTimeMs: Long,
    val entries: List<NotificationEntryModel>,
)

@Singleton
class NotificationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val iconCache = LruCache<String, ImageBitmap>(60)
    private val labelCache = ConcurrentHashMap<String, String>()
    private var refreshJob: Job? = null

    @Volatile
    private var listenerRef: WeakReference<AkNotificationListener> = WeakReference(null)

    private val _listenerAccessEnabled = MutableStateFlow(checkListenerEnabledInSettings())
    val listenerAccessEnabled: StateFlow<Boolean> = _listenerAccessEnabled.asStateFlow()

    private val _groups = MutableStateFlow<List<AppNotificationGroup>>(emptyList())
    val groups: StateFlow<List<AppNotificationGroup>> = _groups.asStateFlow()

    fun attachListener(listener: AkNotificationListener) {
        listenerRef = WeakReference(listener)
        _listenerAccessEnabled.value = true
        refreshFromAttachedListener()
    }

    fun detachListener(listener: AkNotificationListener) {
        if (listenerRef.get() === listener) {
            listenerRef.clear()
        }
        refreshAccessStatus()
    }

    fun refreshAccessStatus() {
        val enabled = checkListenerEnabledInSettings()
        _listenerAccessEnabled.value = enabled
        if (enabled) {
            refreshFromAttachedListener()
        } else {
            _groups.value = emptyList()
        }
    }

    fun refreshFromAttachedListener() {
        val active = runCatching { listenerRef.get()?.activeNotifications }.getOrNull() ?: return
        refreshFromNotifications(active)
    }

    fun refreshFromNotifications(notifications: Array<StatusBarNotification>?) {
        val raw = notifications?.toList().orEmpty()
        refreshJob?.cancel()
        refreshJob = scope.launch {
            val childGroupKeys = raw
                .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
                .mapNotNull { it.groupKey }
                .toSet()

            val entries = raw
                .asSequence()
                .filter { sbn ->
                    val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                    !(isSummary && sbn.groupKey in childGroupKeys)
                }
                .mapNotNull { sbn -> toEntryModel(sbn) }
                .sortedByDescending { it.postTimeMs }
                .toList()

            val grouped = entries
                .groupBy { it.packageName }
                .map { (pkg, items) ->
                    AppNotificationGroup(
                        packageName = pkg,
                        appName = items.first().appName,
                        appIcon = loadAppIcon(pkg),
                        latestPostTimeMs = items.maxOf { it.postTimeMs },
                        entries = items,
                    )
                }
                .sortedByDescending { it.latestPostTimeMs }

            _groups.value = grouped
        }
    }

    fun openNotification(entry: NotificationEntryModel): Boolean {
        val intent = entry.contentIntent ?: return false
        return runCatching {
            intent.send()
            if (entry.isClearable) {
                listenerRef.get()?.cancelNotification(entry.key)
            }
            true
        }.getOrDefault(false)
    }

    fun dismissNotification(key: String) {
        runCatching { listenerRef.get()?.cancelNotification(key) }
    }

    fun clearAllNotifications() {
        runCatching { listenerRef.get()?.cancelAllNotifications() }
    }

    fun sendInlineReply(entry: NotificationEntryModel, message: String): Boolean {
        val reply = entry.replyAction ?: return false
        val clean = message.trim()
        if (clean.isEmpty()) return false
        return runCatching {
            val replyIntent = Intent()
            val results = Bundle().apply {
                putCharSequence(reply.remoteInput.resultKey, clean)
            }
            RemoteInput.addResultsToIntent(arrayOf(reply.remoteInput), replyIntent, results)
            reply.actionIntent.send(context, 0, replyIntent)
            true
        }.getOrDefault(false)
    }

    fun openNotificationListenerSettings() {
        val action = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP_MR1) {
            Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
        } else {
            "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
        }
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun checkListenerEnabledInSettings(): Boolean {
        val component = ComponentName(context, AkNotificationListener::class.java)
        val enabled = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull().orEmpty()
        return enabled.contains(component.flattenToString()) ||
            enabled.contains(component.flattenToShortString())
    }

    private fun toEntryModel(sbn: StatusBarNotification): NotificationEntryModel? {
        val extras = sbn.notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val text = bigText.ifEmpty { body }

        if (title.isEmpty() && text.isEmpty()) return null

        val replyAction = sbn.notification.actions?.firstNotNullOfOrNull { action ->
            val remote = action.remoteInputs?.firstOrNull()
            val pi = action.actionIntent
            if (remote != null && pi != null) {
                NotificationReplyAction(
                    label = action.title?.toString()?.ifBlank { "Reply" } ?: "Reply",
                    remoteInput = remote,
                    actionIntent = pi,
                )
            } else {
                null
            }
        }

        return NotificationEntryModel(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = loadAppLabel(sbn.packageName),
            title = title.ifEmpty { loadAppLabel(sbn.packageName) },
            text = text,
            postTimeMs = sbn.postTime,
            isClearable = sbn.isClearable,
            contentIntent = sbn.notification.contentIntent,
            replyAction = replyAction,
        )
    }

    private fun loadAppLabel(packageName: String): String {
        return labelCache.getOrPut(packageName) {
            runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString().trim()
            }.getOrDefault(packageName)
        }
    }

    private fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return runCatching {
            val bmp = context.packageManager.getApplicationIcon(packageName)
                .toBitmap(width = 64, height = 64)
                .asImageBitmap()
            iconCache.put(packageName, bmp)
            bmp
        }.getOrNull()
    }
}
