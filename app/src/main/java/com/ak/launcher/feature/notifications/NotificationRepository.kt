package com.ak.launcher.feature.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.app.RemoteInput
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.ak.launcher.core.database.dao.AppNotificationRuleDao
import com.ak.launcher.core.database.dao.NotificationHistoryDao
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class NotificationReplyAction(
    val label: String,
    val remoteInput: RemoteInput,
    val actionIntent: PendingIntent,
    val choices: List<String> = emptyList(),
)

data class NotificationButtonAction(
    val index: Int,
    val label: String,
    val actionIntent: PendingIntent,
)

data class NotificationMessageItem(
    val sender: String,
    val text: String,
    val timestampMs: Long,
)

data class NotificationEntryModel(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val subText: String = "",
    val conversationTitle: String = "",
    val text: String,
    val textLines: List<String> = emptyList(),
    val messages: List<NotificationMessageItem> = emptyList(),
    val largeIcon: ImageBitmap? = null,
    val smallIcon: ImageBitmap? = null,
    val bigPicture: ImageBitmap? = null,
    val postTimeMs: Long,
    val isClearable: Boolean,
    val isOngoing: Boolean = false,
    val isConversation: Boolean = false,
    val isSilent: Boolean = false,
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
    val isPinned: Boolean = false,
    val entries: List<NotificationEntryModel>,
)

data class SnoozedNotificationModel(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val snoozedAtMs: Long,
    val isSystemSnooze: Boolean = true,
)

data class StatusBarNotificationIcon(
    val packageName: String,
    val appName: String,
    val icon: ImageBitmap?,
    val smallIcon: ImageBitmap? = null,
    val count: Int,
)

@Singleton
class NotificationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val historyDao: NotificationHistoryDao,
    private val appRuleDao: AppNotificationRuleDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val iconCache = LruCache<String, ImageBitmap>(60)
    private val smallIconCache = LruCache<String, ImageBitmap>(60)
    private val avatarBitmapCache = LruCache<String, ImageBitmap>(50)
    private val pictureBitmapCache = LruCache<String, ImageBitmap>(20)
    private val labelCache = ConcurrentHashMap<String, String>()
    private val localSnoozeJobs = ConcurrentHashMap<String, Job>()
    private val localSnoozedEntries = ConcurrentHashMap<String, SnoozedNotificationModel>()
    private var refreshJob: Job? = null
    @Volatile
    private var lastRebindRequestElapsedMs: Long = 0L
    @Volatile
    private var lastHistoryDigest: String = ""
    @Volatile
    private var lastHistoryWriteElapsedMs: Long = 0L

    @Volatile
    private var listenerRef: WeakReference<AkNotificationListener> = WeakReference(null)

    private val _listenerAccessEnabled = MutableStateFlow(checkListenerEnabledInSettings())
    val listenerAccessEnabled: StateFlow<Boolean> = _listenerAccessEnabled.asStateFlow()

    private val _groups = MutableStateFlow<List<AppNotificationGroup>>(emptyList())
    val groups: StateFlow<List<AppNotificationGroup>> = _groups.asStateFlow()

    private val _statusBarIcons = MutableStateFlow<List<StatusBarNotificationIcon>>(emptyList())
    val statusBarIcons: StateFlow<List<StatusBarNotificationIcon>> = _statusBarIcons.asStateFlow()

    private val _snoozed = MutableStateFlow<List<SnoozedNotificationModel>>(emptyList())
    val snoozed: StateFlow<List<SnoozedNotificationModel>> = _snoozed.asStateFlow()

    private val _locallySnoozedKeys = MutableStateFlow<Set<String>>(emptySet())
    val locallySnoozedKeys: StateFlow<Set<String>> = _locallySnoozedKeys.asStateFlow()

    private val _mutedPackages = MutableStateFlow<Set<String>>(emptySet())
    val mutedPackages: StateFlow<Set<String>> = _mutedPackages.asStateFlow()

    private val _pinnedPackages = MutableStateFlow<Set<String>>(emptySet())
    val pinnedPackages: StateFlow<Set<String>> = _pinnedPackages.asStateFlow()

    val historyEntries: Flow<List<NotificationHistoryEntity>> = historyDao.observeRecent(150)
    val appRules: Flow<List<AppNotificationRuleEntity>> = appRuleDao.observeAll()

    init {
        scope.launch {
            appRuleDao.observeAll()
                .catch { /* keep defaults cleanly if storage unavailable */ }
                .collect { rules ->
                    _mutedPackages.value = rules.filter { it.isHidden }.map { it.packageName }.toSet()
                    _pinnedPackages.value = rules.filter { it.isPinned }.map { it.packageName }.toSet()
                    rebuildStatusBarIcons(_groups.value)
                }
        }
    }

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
            if (listenerRef.get() != null) {
                refreshFromAttachedListener()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val elapsed = SystemClock.elapsedRealtime()
                if (elapsed - lastRebindRequestElapsedMs > 4_000L) {
                    lastRebindRequestElapsedMs = elapsed
                    runCatching {
                        Api24Rebind.requestRebind(
                            ComponentName(context, AkNotificationListener::class.java),
                        )
                    }
                }
            }
        } else {
            _groups.value = emptyList()
            _statusBarIcons.value = emptyList()
            _snoozed.value = localSnoozedEntries.values.toList()
        }
    }

    fun refreshFromAttachedListener() {
        val listener = listenerRef.get() ?: return
        val active = runCatching { listener.activeNotifications }.getOrNull() ?: return
        val ranking = runCatching { listener.currentRanking }.getOrNull()
        refreshFromNotifications(active, ranking)
    }

    fun refreshFromNotifications(
        notifications: Array<StatusBarNotification>?,
        rankingMap: NotificationListenerService.RankingMap? = null,
    ) {
        val raw = notifications?.toList().orEmpty()
        val shouldCoalesce = _groups.value.isNotEmpty()
        refreshJob?.cancel()
        refreshJob = scope.launch {
            if (shouldCoalesce) delay(110L)
            val childGroupKeys = raw
                .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
                .mapNotNull { it.groupKey }
                .toSet()

            val rankingHolder = NotificationListenerService.Ranking()
            val entries = raw
                .asSequence()
                .filter { sbn ->
                    val isSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                    !(isSummary && sbn.groupKey in childGroupKeys)
                }
                .mapNotNull { sbn -> toEntryModel(sbn, rankingMap, rankingHolder) }
                .sortedByDescending { it.postTimeMs }
                .toList()

            val pinnedSet = _pinnedPackages.value
            val grouped = entries
                .groupBy { it.packageName }
                .map { (pkg, items) ->
                    AppNotificationGroup(
                        packageName = pkg,
                        appName = items.first().appName,
                        appIcon = loadAppIcon(pkg),
                        latestPostTimeMs = items.maxOf { it.postTimeMs },
                        isPinned = pkg in pinnedSet,
                        entries = items,
                    )
                }
                .sortedWith(
                    compareByDescending<AppNotificationGroup> { it.isPinned }
                        .thenByDescending { it.latestPostTimeMs },
                )

            _groups.value = grouped
            rebuildStatusBarIcons(grouped)
            refreshSnoozedSnapshot()
            persistActiveHistory(entries)
        }
    }

    private fun rebuildStatusBarIcons(grouped: List<AppNotificationGroup>) {
        val mutedSet = _mutedPackages.value
        val locallySnoozed = localSnoozedEntries.keys
        _statusBarIcons.value = grouped
            .filter { it.packageName !in mutedSet }
            .mapNotNull { group ->
                val visible = group.entries.filter { it.key !in locallySnoozed }
                if (visible.isEmpty()) {
                    null
                } else {
                    StatusBarNotificationIcon(
                        packageName = group.packageName,
                        appName = group.appName,
                        icon = group.appIcon,
                        smallIcon = visible.firstNotNullOfOrNull { it.smallIcon },
                        count = visible.size,
                    )
                }
            }
            .take(6)
    }

    private suspend fun persistActiveHistory(entries: List<NotificationEntryModel>) {
        if (entries.isEmpty()) return
        val digest = entries.joinToString("|") { "${it.key}@${it.postTimeMs}:${it.title}:${it.text.take(40)}" }
        val elapsedNow = SystemClock.elapsedRealtime()
        if (digest == lastHistoryDigest) return
        val onlyOngoingUpdate = entries.all { it.isOngoing } && (elapsedNow - lastHistoryWriteElapsedMs < 1_500L)
        if (onlyOngoingUpdate) return
        lastHistoryDigest = digest
        lastHistoryWriteElapsedMs = elapsedNow

        val now = System.currentTimeMillis()
        val entities = entries.map { entry ->
            val body = when {
                entry.messages.isNotEmpty() ->
                    entry.messages.joinToString("\n") { m ->
                        if (m.sender.isNotBlank()) "${m.sender}: ${m.text}" else m.text
                    }
                entry.textLines.isNotEmpty() -> entry.textLines.joinToString("\n")
                else -> entry.text
            }.take(600)
            NotificationHistoryEntity(
                historyKey = "${entry.key}@${entry.postTimeMs}",
                notificationKey = entry.key,
                packageName = entry.packageName,
                appName = entry.appName,
                title = entry.conversationTitle.ifBlank { entry.title },
                subText = entry.subText,
                bodyText = body,
                isConversation = entry.isConversation,
                isOngoing = entry.isOngoing,
                isSilent = entry.isSilent,
                postedAtMs = entry.postTimeMs,
                updatedAtMs = now,
                removedAtMs = 0L,
                status = "ACTIVE",
            )
        }
        runCatching {
            historyDao.upsertAll(entities)
            historyDao.trimOld(250)
        }
    }

    fun recordNotificationRemoved(key: String, reason: Int) {
        val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Api26Ranking.isSnoozedReason(reason)) {
            "SNOOZED"
        } else {
            "DISMISSED"
        }
        val now = System.currentTimeMillis()
        scope.launch {
            runCatching { historyDao.markStatusByKey(key, status, now) }
        }
    }

    fun openNotification(entry: NotificationEntryModel): Boolean {
        val intent = entry.contentIntent ?: return false
        return runCatching {
            intent.send()
            val now = System.currentTimeMillis()
            scope.launch { runCatching { historyDao.markStatusByKey(entry.key, "OPENED", now) } }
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
        val bodyLines = if (entry.messages.isNotEmpty()) {
            entry.messages.map { if (it.sender.isNotBlank()) "${it.sender}: ${it.text}" else it.text }
        } else {
            entry.textLines
        }
        val formatted = NotificationShadeLogic.formatClipboardText(
            appName = entry.appName,
            title = entry.conversationTitle.ifBlank { entry.title },
            text = entry.text,
            textLines = bodyLines,
        )
        if (formatted.isBlank()) return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(entry.appName, formatted))
            true
        }.getOrDefault(false)
    }

    fun copyHistoryItem(item: NotificationHistoryEntity): Boolean {
        val formatted = NotificationShadeLogic.formatClipboardText(
            appName = item.appName,
            title = item.title,
            text = item.bodyText,
            textLines = emptyList(),
        )
        if (formatted.isBlank()) return false
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(item.appName, formatted))
            true
        }.getOrDefault(false)
    }

    fun snoozeNotification(entry: NotificationEntryModel, durationMs: Long): Boolean {
        if (!entry.isClearable) return false
        val now = System.currentTimeMillis()
        val listener = listenerRef.get()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && listener != null) {
            val ok = runCatching {
                Api26Ranking.snooze(listener, entry.key, durationMs)
                true
            }.getOrDefault(false)
            if (ok) {
                scope.launch {
                    runCatching { historyDao.markStatusByKey(entry.key, "SNOOZED", now) }
                    refreshSnoozedSnapshot()
                }
                return true
            }
        }
        // Fallback for API 21-25 (before NotificationListenerService.snoozeNotification)
        localSnoozeJobs[entry.key]?.cancel()
        localSnoozedEntries[entry.key] = SnoozedNotificationModel(
            key = entry.key,
            packageName = entry.packageName,
            appName = entry.appName,
            title = entry.title,
            snoozedAtMs = now,
            isSystemSnooze = false,
        )
        _locallySnoozedKeys.value = localSnoozedEntries.keys.toSet()
        rebuildStatusBarIcons(_groups.value)
        refreshSnoozedSnapshot()
        localSnoozeJobs[entry.key] = scope.launch {
            runCatching { historyDao.markStatusByKey(entry.key, "SNOOZED", now) }
            delay(durationMs.coerceAtLeast(1_000L))
            releaseLocalSnooze(entry.key)
        }
        return true
    }

    fun releaseLocalSnooze(key: String) {
        localSnoozeJobs.remove(key)?.cancel()
        localSnoozedEntries.remove(key)
        _locallySnoozedKeys.value = localSnoozedEntries.keys.toSet()
        rebuildStatusBarIcons(_groups.value)
        refreshSnoozedSnapshot()
    }

    private fun refreshSnoozedSnapshot() {
        val sysSnoozed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            listenerRef.get()?.let { Api26Ranking.readSnoozed(it, ::loadAppLabel) }.orEmpty()
        } else {
            emptyList()
        }
        val combined = (sysSnoozed + localSnoozedEntries.values)
            .distinctBy { it.key }
            .sortedByDescending { it.snoozedAtMs }
        _snoozed.value = combined
    }

    fun togglePinPackage(packageName: String, appName: String? = null) {
        scope.launch {
            val existing = appRuleDao.getRule(packageName)
            val nextPinned = !(existing?.isPinned ?: false)
            val updated = AppNotificationRuleEntity(
                packageName = packageName,
                appName = appName ?: existing?.appName ?: loadAppLabel(packageName),
                isPinned = nextPinned,
                isHidden = if (nextPinned) false else (existing?.isHidden ?: false),
                updatedAtMs = System.currentTimeMillis(),
            )
            if (!updated.isPinned && !updated.isHidden) {
                appRuleDao.deleteRule(packageName)
            } else {
                appRuleDao.upsert(updated)
            }
        }
    }

    fun toggleMutePackage(packageName: String, appName: String? = null) {
        scope.launch {
            val existing = appRuleDao.getRule(packageName)
            val nextHidden = !(existing?.isHidden ?: false)
            val updated = AppNotificationRuleEntity(
                packageName = packageName,
                appName = appName ?: existing?.appName ?: loadAppLabel(packageName),
                isPinned = if (nextHidden) false else (existing?.isPinned ?: false),
                isHidden = nextHidden,
                updatedAtMs = System.currentTimeMillis(),
            )
            if (!updated.isPinned && !updated.isHidden) {
                appRuleDao.deleteRule(packageName)
            } else {
                appRuleDao.upsert(updated)
            }
        }
    }

    fun clearMutedPackages() {
        scope.launch { appRuleDao.unhideAll() }
    }

    fun deleteAppRule(packageName: String) {
        scope.launch { appRuleDao.deleteRule(packageName) }
    }

    fun clearHistory() {
        scope.launch { historyDao.clearAll() }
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
        val now = System.currentTimeMillis()
        scope.launch { runCatching { historyDao.markStatusByKey(key, "DISMISSED", now) } }
        runCatching { listenerRef.get()?.cancelNotification(key) }
    }

    fun clearAllNotifications() {
        val now = System.currentTimeMillis()
        scope.launch { runCatching { historyDao.markActiveClearableCleared(now) } }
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

    private fun toEntryModel(
        sbn: StatusBarNotification,
        rankingMap: NotificationListenerService.RankingMap?,
        rankingOut: NotificationListenerService.Ranking,
    ): NotificationEntryModel? = try {
        val notification = sbn.notification
        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?: emptyList()
        val ticker = notification.tickerText?.toString()?.trim().orEmpty()
        val text = bigText.ifEmpty { body }.ifEmpty { ticker }

        val conversationTitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && extras != null) {
            Api24Extras.conversationTitle(extras)
        } else {
            ""
        }
        val messages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && extras != null) {
            Api24Extras.extractMessages(extras)
        } else {
            emptyList()
        }

        if (title.isEmpty() && text.isEmpty() && textLines.isEmpty() && messages.isEmpty() && notification.contentIntent == null) {
            null
        } else {
            val progress = extras?.getInt(Notification.EXTRA_PROGRESS, 0) ?: 0
            val progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
            val progressIndeterminate = extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false
            val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 || !sbn.isClearable

            val actions = notification.actions.orEmpty()
            val replyAction = actions.firstNotNullOfOrNull { action ->
                val remote = action.remoteInputs?.firstOrNull()
                val pi = action.actionIntent
                if (remote != null && pi != null) {
                    val choices = remote.choices
                        ?.mapNotNull { it?.toString()?.trim()?.takeIf { c -> c.isNotEmpty() } }
                        ?.take(4)
                        ?: emptyList()
                    NotificationReplyAction(
                        label = action.title?.toString()?.ifBlank { "Reply" } ?: "Reply",
                        remoteInput = remote,
                        actionIntent = pi,
                        choices = choices,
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
            }.take(4)

            val hasRanking = rankingMap?.getRanking(sbn.key, rankingOut) == true
            val rankingImportance = if (hasRanking && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Api24Ranking.importance(rankingOut)
            } else {
                null
            }
            val isAmbient = hasRanking && rankingOut.isAmbient
            @Suppress("DEPRECATION")
            val legacyPriority = notification.priority
            val isSilent = NotificationShadeLogic.isSilentNotification(
                rankingImportance = rankingImportance,
                legacyPriority = legacyPriority,
                isAmbient = isAmbient,
            )

            val hasShortcutConversation = hasRanking &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                Api31Ranking.isConversation(rankingOut)
            val isConversation = NotificationShadeLogic.isConversationNotification(
                category = notification.category,
                hasMessagesExtra = messages.isNotEmpty() || conversationTitle.isNotEmpty(),
                hasReplyAction = replyAction != null,
                hasConversationShortcut = hasShortcutConversation,
            )

            val cacheKey = "${sbn.key}@${sbn.postTime}"
            val largeIcon = loadLargeIcon(cacheKey, notification, extras)
            val smallIcon = loadSmallIcon(sbn.packageName, sbn.key, notification)
            val bigPicture = loadBigPicture(cacheKey, extras)

            NotificationEntryModel(
                key = sbn.key,
                packageName = sbn.packageName,
                appName = loadAppLabel(sbn.packageName),
                title = title.ifEmpty { loadAppLabel(sbn.packageName) },
                subText = subText,
                conversationTitle = conversationTitle,
                text = text,
                textLines = textLines,
                messages = messages,
                largeIcon = largeIcon,
                smallIcon = smallIcon,
                bigPicture = bigPicture,
                postTimeMs = sbn.postTime,
                isClearable = sbn.isClearable,
                isOngoing = isOngoing,
                isConversation = isConversation,
                isSilent = isSilent,
                progress = progress,
                progressMax = progressMax,
                progressIndeterminate = progressIndeterminate,
                contentIntent = notification.contentIntent,
                replyAction = replyAction,
                buttonActions = buttonActions,
            )
        }
    } catch (_: Throwable) {
        null
    }

    private fun loadSmallIcon(
        packageName: String,
        notificationKey: String,
        notification: Notification,
    ): ImageBitmap? {
        @Suppress("DEPRECATION")
        val legacyResId = notification.icon
        val key = if (legacyResId != 0) "$packageName#$legacyResId" else "$packageName@$notificationKey"
        smallIconCache.get(key)?.let { return it }
        val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Images.smallIconBitmap(context, notification)
        } else if (legacyResId != 0) {
            runCatching {
                val pkgRes = context.createPackageContext(packageName, 0).resources
                @Suppress("DEPRECATION")
                pkgRes.getDrawable(legacyResId)?.toBitmap(48, 48)
            }.getOrNull()
        } else {
            null
        }
        val img = bmp?.let { scaleDownBitmap(it, maxW = 48, maxH = 48) }
        if (img != null) smallIconCache.put(key, img)
        return img
    }

    private fun loadLargeIcon(
        cacheKey: String,
        notification: Notification,
        extras: Bundle?,
    ): ImageBitmap? {
        avatarBitmapCache.get(cacheKey)?.let { return it }
        val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Api23Images.largeIconBitmap(context, notification)
        } else {
            null
        } ?: extras?.let { getParcelableBitmapCompat(it, Notification.EXTRA_LARGE_ICON) }
        val scaled = bmp?.let { scaleDownBitmap(it, maxW = 96, maxH = 96) }
        if (scaled != null) avatarBitmapCache.put(cacheKey, scaled)
        return scaled
    }

    private fun loadBigPicture(cacheKey: String, extras: Bundle?): ImageBitmap? {
        pictureBitmapCache.get(cacheKey)?.let { return it }
        val bmp = extras?.let { getParcelableBitmapCompat(it, Notification.EXTRA_PICTURE) }
            ?: return null
        val scaled = scaleDownBitmap(bmp, maxW = 640, maxH = 360)
        if (scaled != null) pictureBitmapCache.put(cacheKey, scaled)
        return scaled
    }

    private fun scaleDownBitmap(src: Bitmap, maxW: Int, maxH: Int): ImageBitmap? {
        return runCatching {
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return null
            if (w <= maxW && h <= maxH) {
                src.asImageBitmap()
            } else {
                val ratio = minOf(maxW.toFloat() / w.toFloat(), maxH.toFloat() / h.toFloat())
                val tw = (w * ratio).toInt().coerceAtLeast(1)
                val th = (h * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(src, tw, th, true).asImageBitmap()
            }
        }.getOrNull()
    }

    private fun getParcelableBitmapCompat(extras: Bundle, key: String): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Api33Bundles.parcelableBitmap(extras, key)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(key) as? Bitmap
            }
        }.getOrNull()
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

    @RequiresApi(Build.VERSION_CODES.M)
    private object Api23Images {
        fun smallIconBitmap(context: Context, notification: Notification): Bitmap? {
            val icon: Icon = notification.smallIcon ?: return null
            return runCatching { icon.loadDrawable(context)?.toBitmap(48, 48) }.getOrNull()
        }

        fun largeIconBitmap(context: Context, notification: Notification): Bitmap? {
            val icon: Icon = notification.getLargeIcon() ?: return null
            return runCatching { icon.loadDrawable(context)?.toBitmap(96, 96) }.getOrNull()
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private object Api24Rebind {
        fun requestRebind(componentName: ComponentName) {
            NotificationListenerService.requestRebind(componentName)
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private object Api24Ranking {
        fun importance(ranking: NotificationListenerService.Ranking): Int = ranking.importance
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private object Api24Extras {
        fun conversationTitle(extras: Bundle): String {
            return extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        }

        fun extractMessages(extras: Bundle): List<NotificationMessageItem> {
            val rawArray = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Api33Bundles.parcelableBundleArray(extras, Notification.EXTRA_MESSAGES)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            } ?: return emptyList()

            return rawArray.mapNotNull { item ->
                val bundle = item as? Bundle ?: return@mapNotNull null
                val text = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (text.isEmpty()) return@mapNotNull null
                val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Api28Person.senderName(bundle)
                } else {
                    ""
                }.ifEmpty {
                    bundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
                }
                val ts = bundle.getLong("time", 0L)
                NotificationMessageItem(sender = sender, text = text, timestampMs = ts)
            }.takeLast(6)
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private object Api28Person {
        fun senderName(bundle: Bundle): String {
            val person = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Api33Bundles.parcelablePerson(bundle, "sender_person")
            } else {
                @Suppress("DEPRECATION")
                bundle.getParcelable("sender_person") as? Person
            }
            return person?.name?.toString()?.trim().orEmpty()
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26Ranking {
        fun isSnoozedReason(reason: Int): Boolean =
            reason == NotificationListenerService.REASON_SNOOZED

        fun snooze(listener: AkNotificationListener, key: String, durationMs: Long) {
            listener.snoozeNotification(key, durationMs)
        }

        fun readSnoozed(
            listener: AkNotificationListener,
            labelLookup: (String) -> String,
        ): List<SnoozedNotificationModel> {
            return runCatching {
                listener.snoozedNotifications.orEmpty().map { sbn ->
                    val title = sbn.notification.extras
                        ?.getCharSequence(Notification.EXTRA_TITLE)
                        ?.toString()
                        ?.trim()
                        .orEmpty()
                    SnoozedNotificationModel(
                        key = sbn.key,
                        packageName = sbn.packageName,
                        appName = labelLookup(sbn.packageName),
                        title = title.ifEmpty { labelLookup(sbn.packageName) },
                        snoozedAtMs = sbn.postTime,
                        isSystemSnooze = true,
                    )
                }
            }.getOrDefault(emptyList())
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26NotificationSettings {
        fun intentForPackage(packageName: String): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private object Api31Ranking {
        fun isConversation(ranking: NotificationListenerService.Ranking): Boolean =
            ranking.conversationShortcutInfo != null
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object Api33Bundles {
        fun parcelableBitmap(bundle: Bundle, key: String): Bitmap? =
            bundle.getParcelable(key, Bitmap::class.java)

        fun parcelablePerson(bundle: Bundle, key: String): Person? =
            bundle.getParcelable(key, Person::class.java)

        fun parcelableBundleArray(bundle: Bundle, key: String): Array<Bundle>? =
            bundle.getParcelableArray(key, Bundle::class.java)
    }
}
