package com.ak.launcher.feature.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.util.LruCache
import androidx.annotation.RequiresApi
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

data class NotificationButtonAction(
    val index: Int,
    val label: String,
    val actionIntent: PendingIntent,
)

data class NotificationEntryModel(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val subText: String = "",
    val text: String,
    val textLines: List<String> = emptyList(),
    val postTimeMs: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean = false,
    val progress: Int = 0,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val contentIntent: PendingIntent?,
    val replyAction: NotificationReplyAction?,
    val buttonActions: List<NotificationButtonAction> = emptyList(),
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

    private val _mutedPackages = MutableStateFlow<Set<String>>(emptySet())
    val mutedPackages: StateFlow<Set<String>> = _mutedPackages.asStateFlow()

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

    fun triggerActionButton(action: NotificationButtonAction): Boolean {
        return runCatching {
            action.actionIntent.send()
            true
        }.getOrDefault(false)
    }

    fun copyNotificationText(entry: NotificationEntryModel): Boolean {
        val formatted = NotificationShadeLogic.formatClipboardText(
            appName = entry.appName,
            title = entry.title,
            text = entry.text,
            textLines = entry.textLines,
        )
        if (formatted.isBlank()) return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(entry.appName, formatted))
            true
        }.getOrDefault(false)
    }

    fun toggleMutePackage(packageName: String) {
        val current = _mutedPackages.value
        _mutedPackages.value = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
    }

    fun clearMutedPackages() {
        _mutedPackages.value = emptySet()
    }

    fun openAppNotificationSettings(packageName: String) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Api26NotificationSettings.intentForPackage(packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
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
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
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
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?: emptyList()
        val text = bigText.ifEmpty { body }

        if (title.isEmpty() && text.isEmpty() && textLines.isEmpty()) return null

        val progress = extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0
        val progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
        val progressIndeterminate = extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false
        val isOngoing = (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 || !sbn.isClearable

        val actions = sbn.notification.actions.orEmpty()
        val replyAction = actions.firstNotNullOfOrNull { action ->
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

        val buttonActions = actions.mapIndexedNotNull { idx, action ->
            val pi = action.actionIntent
            val label = action.title?.toString()?.trim().orEmpty()
            val hasRemote = !action.remoteInputs.isNullOrEmpty()
            if (pi != null && label.isNotEmpty() && !hasRemote) {
                NotificationButtonAction(index = idx, label = label, actionIntent = pi)
            } else {
                null
            }
        }.take(3)

        return NotificationEntryModel(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = loadAppLabel(sbn.packageName),
            title = title.ifEmpty { loadAppLabel(sbn.packageName) },
            subText = subText,
            text = text,
            textLines = textLines,
            postTimeMs = sbn.postTime,
            isClearable = sbn.isClearable,
            isOngoing = isOngoing,
            progress = progress,
            progressMax = progressMax,
            progressIndeterminate = progressIndeterminate,
            contentIntent = sbn.notification.contentIntent,
            replyAction = replyAction,
            buttonActions = buttonActions,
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

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26NotificationSettings {
        fun intentForPackage(packageName: String): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
    }
}
