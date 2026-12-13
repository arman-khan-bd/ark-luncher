package com.ak.launcher.feature.notifications

enum class NotificationFilterTab(val label: String) {
    ALL("ALL"),
    CONVERSATIONS("CHATS"),
    REPLIES("REPLIES"),
    ONGOING("ONGOING"),
    SILENT("SILENT"),
    HISTORY("HISTORY"),
}

enum class AkRingerMode(val label: String) {
    NORMAL("RING"),
    VIBRATE("VIBRATE"),
    SILENT("SILENT"),
}

data class NotificationShadeSummary(
    val totalCount: Int = 0,
    val alertingCount: Int = 0,
    val conversationsCount: Int = 0,
    val repliesCount: Int = 0,
    val ongoingCount: Int = 0,
    val silentCount: Int = 0,
    val snoozedCount: Int = 0,
    val pinnedPackagesCount: Int = 0,
    val mutedCount: Int = 0,
)

data class NotificationShadePartition(
    val primaryGroups: List<AppNotificationGroup> = emptyList(),
    val silentGroups: List<AppNotificationGroup> = emptyList(),
)

/**
 * Pure Kotlin helper functions for grouping, filtering, classifying conversations, silent/ongoing
 * sections, snooze states, progress formatting, and per-app pin/hide sorting.
 */
object NotificationShadeLogic {

    private const val CATEGORY_MESSAGE = "msg"
    private const val IMPORTANCE_LOW_THRESHOLD = 2 // NotificationManager.IMPORTANCE_LOW

    fun isSilentNotification(
        rankingImportance: Int?,
        legacyPriority: Int,
        isAmbient: Boolean,
    ): Boolean {
        if (isAmbient) return true
        return if (rankingImportance != null) {
            rankingImportance in 0..IMPORTANCE_LOW_THRESHOLD
        } else {
            legacyPriority <= -1
        }
    }

    fun isConversationNotification(
        category: String?,
        hasMessagesExtra: Boolean,
        hasReplyAction: Boolean,
        hasConversationShortcut: Boolean,
    ): Boolean {
        return category == CATEGORY_MESSAGE ||
            hasMessagesExtra ||
            hasReplyAction ||
            hasConversationShortcut
    }

    fun formatProgressLabel(
        progress: Int,
        progressMax: Int,
        indeterminate: Boolean,
    ): String? {
        if (indeterminate) return "IN PROGRESS"
        if (progressMax <= 0) return null
        val clamped = progress.coerceIn(0, progressMax)
        val pct = ((clamped * 100f) / progressMax).toInt().coerceIn(0, 100)
        return "$pct% ($clamped/$progressMax)"
    }

    fun shouldDisplayEntry(
        packageName: String,
        hasReplyAction: Boolean,
        isConversation: Boolean = false,
        isOngoing: Boolean,
        hasProgress: Boolean = false,
        isSilent: Boolean = false,
        filterTab: NotificationFilterTab,
        mutedPackages: Set<String>,
    ): Boolean {
        if (packageName in mutedPackages) return false
        return when (filterTab) {
            NotificationFilterTab.ALL -> true
            NotificationFilterTab.CONVERSATIONS -> isConversation
            NotificationFilterTab.REPLIES -> hasReplyAction
            NotificationFilterTab.ONGOING -> isOngoing || hasProgress
            NotificationFilterTab.SILENT -> isSilent
            NotificationFilterTab.HISTORY -> false
        }
    }

    fun filterGroups(
        groups: List<AppNotificationGroup>,
        filterTab: NotificationFilterTab,
        mutedPackages: Set<String>,
        pinnedPackages: Set<String> = emptySet(),
        locallySnoozedKeys: Set<String> = emptySet(),
    ): List<AppNotificationGroup> {
        return partitionGroups(
            groups = groups,
            filterTab = filterTab,
            mutedPackages = mutedPackages,
            pinnedPackages = pinnedPackages,
            locallySnoozedKeys = locallySnoozedKeys,
        ).let { partition ->
            if (filterTab == NotificationFilterTab.ALL) {
                partition.primaryGroups + partition.silentGroups
            } else {
                partition.primaryGroups
            }
        }
    }

    fun partitionGroups(
        groups: List<AppNotificationGroup>,
        filterTab: NotificationFilterTab,
        mutedPackages: Set<String>,
        pinnedPackages: Set<String> = emptySet(),
        locallySnoozedKeys: Set<String> = emptySet(),
    ): NotificationShadePartition {
        if (filterTab == NotificationFilterTab.HISTORY) {
            return NotificationShadePartition()
        }

        val comparator = compareByDescending<AppNotificationGroup> { it.isPinned }
            .thenByDescending { it.latestPostTimeMs }

        if (filterTab != NotificationFilterTab.ALL) {
            val filtered = groups.mapNotNull { group ->
                if (group.packageName in mutedPackages) return@mapNotNull null
                val matching = group.entries.filter { entry ->
                    entry.key !in locallySnoozedKeys &&
                        shouldDisplayEntry(
                            packageName = entry.packageName,
                            hasReplyAction = entry.replyAction != null,
                            isConversation = entry.isConversation,
                            isOngoing = entry.isOngoing,
                            hasProgress = entry.progressMax > 0 || entry.progressIndeterminate,
                            isSilent = entry.isSilent,
                            filterTab = filterTab,
                            mutedPackages = mutedPackages,
                        )
                }
                if (matching.isEmpty()) {
                    null
                } else {
                    group.copy(
                        isPinned = group.packageName in pinnedPackages,
                        latestPostTimeMs = matching.maxOf { it.postTimeMs },
                        entries = matching,
                    )
                }
            }.sortedWith(comparator)
            return NotificationShadePartition(primaryGroups = filtered, silentGroups = emptyList())
        }

        val primary = mutableListOf<AppNotificationGroup>()
        val silent = mutableListOf<AppNotificationGroup>()

        groups.forEach { group ->
            if (group.packageName in mutedPackages) return@forEach
            val pinned = group.packageName in pinnedPackages
            val visibleEntries = group.entries.filter { it.key !in locallySnoozedKeys }
            if (visibleEntries.isEmpty()) return@forEach

            val alertingEntries = visibleEntries.filter { !it.isSilent }
            val silentEntries = visibleEntries.filter { it.isSilent }

            if (alertingEntries.isNotEmpty()) {
                primary += group.copy(
                    isPinned = pinned,
                    latestPostTimeMs = alertingEntries.maxOf { it.postTimeMs },
                    entries = alertingEntries,
                )
            }
            if (silentEntries.isNotEmpty()) {
                silent += group.copy(
                    isPinned = pinned,
                    latestPostTimeMs = silentEntries.maxOf { it.postTimeMs },
                    entries = silentEntries,
                )
            }
        }

        return NotificationShadePartition(
            primaryGroups = primary.sortedWith(comparator),
            silentGroups = silent.sortedWith(comparator),
        )
    }

    fun summarizeGroups(
        groups: List<AppNotificationGroup>,
        mutedPackages: Set<String>,
        pinnedPackages: Set<String> = emptySet(),
        snoozedCount: Int = 0,
        locallySnoozedKeys: Set<String> = emptySet(),
    ): NotificationShadeSummary {
        var total = 0
        var alerting = 0
        var conversations = 0
        var replies = 0
        var ongoing = 0
        var silent = 0
        groups.forEach { group ->
            if (group.packageName !in mutedPackages) {
                group.entries.forEach { entry ->
                    if (entry.key !in locallySnoozedKeys) {
                        total++
                        if (entry.isSilent) silent++ else alerting++
                        if (entry.isConversation) conversations++
                        if (entry.replyAction != null) replies++
                        if (entry.isOngoing || entry.progressMax > 0 || entry.progressIndeterminate) ongoing++
                    }
                }
            }
        }
        return NotificationShadeSummary(
            totalCount = total,
            alertingCount = alerting,
            conversationsCount = conversations,
            repliesCount = replies,
            ongoingCount = ongoing,
            silentCount = silent,
            snoozedCount = snoozedCount,
            pinnedPackagesCount = pinnedPackages.size,
            mutedCount = mutedPackages.size,
        )
    }

    fun nextRingerMode(
        current: AkRingerMode,
        dndPolicyGranted: Boolean,
    ): AkRingerMode = when (current) {
        AkRingerMode.NORMAL -> AkRingerMode.VIBRATE
        AkRingerMode.VIBRATE -> if (dndPolicyGranted) AkRingerMode.SILENT else AkRingerMode.NORMAL
        AkRingerMode.SILENT -> AkRingerMode.NORMAL
    }

    fun formatClipboardText(
        appName: String,
        title: String,
        text: String,
        textLines: List<String>,
    ): String {
        val body = if (textLines.isNotEmpty()) {
            textLines.joinToString("\n")
        } else {
            text
        }
        return buildString {
            append(appName)
            if (title.isNotBlank() && !title.equals(appName, ignoreCase = true)) {
                append(" — ")
                append(title)
            }
            if (body.isNotBlank()) {
                append("\n")
                append(body)
            }
        }.trim()
    }
}
