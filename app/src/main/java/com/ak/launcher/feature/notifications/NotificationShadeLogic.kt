package com.ak.launcher.feature.notifications

enum class NotificationFilterTab(val label: String) {
    ALL("ALL"),
    REPLIES("REPLIES"),
    ONGOING("ONGOING"),
}

enum class AkRingerMode(val label: String) {
    NORMAL("RING"),
    VIBRATE("VIBRATE"),
    SILENT("SILENT"),
}

data class NotificationShadeSummary(
    val totalCount: Int,
    val repliesCount: Int,
    val ongoingCount: Int,
    val mutedCount: Int,
)

/**
 * Pure Kotlin helper functions for the custom notification & quick-settings shade.
 * Safe to execute directly on JVM without Android framework classes.
 */
object NotificationShadeLogic {

    fun shouldDisplayEntry(
        packageName: String,
        hasReplyAction: Boolean,
        isOngoing: Boolean,
        filterTab: NotificationFilterTab,
        mutedPackages: Set<String>,
    ): Boolean {
        if (packageName in mutedPackages) return false
        return when (filterTab) {
            NotificationFilterTab.ALL -> true
            NotificationFilterTab.REPLIES -> hasReplyAction
            NotificationFilterTab.ONGOING -> isOngoing
        }
    }

    fun filterGroups(
        groups: List<AppNotificationGroup>,
        filterTab: NotificationFilterTab,
        mutedPackages: Set<String>,
    ): List<AppNotificationGroup> {
        return groups.mapNotNull { group ->
            if (group.packageName in mutedPackages) return@mapNotNull null
            val matchingEntries = group.entries.filter { entry ->
                shouldDisplayEntry(
                    packageName = entry.packageName,
                    hasReplyAction = entry.replyAction != null,
                    isOngoing = entry.isOngoing,
                    filterTab = filterTab,
                    mutedPackages = mutedPackages,
                )
            }
            if (matchingEntries.isEmpty()) {
                null
            } else {
                group.copy(entries = matchingEntries)
            }
        }
    }

    fun summarizeGroups(
        groups: List<AppNotificationGroup>,
        mutedPackages: Set<String>,
    ): NotificationShadeSummary {
        var total = 0
        var replies = 0
        var ongoing = 0
        groups.forEach { group ->
            if (group.packageName !in mutedPackages) {
                group.entries.forEach { entry ->
                    total++
                    if (entry.replyAction != null) replies++
                    if (entry.isOngoing) ongoing++
                }
            }
        }
        return NotificationShadeSummary(
            totalCount = total,
            repliesCount = replies,
            ongoingCount = ongoing,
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
