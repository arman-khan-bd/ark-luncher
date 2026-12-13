package com.ak.launcher

import com.ak.launcher.feature.notifications.AkRingerMode
import com.ak.launcher.feature.notifications.AppNotificationGroup
import com.ak.launcher.feature.notifications.NotificationEntryModel
import com.ak.launcher.feature.notifications.NotificationFilterTab
import com.ak.launcher.feature.notifications.NotificationShadeLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationShadeLogicTest {

    private fun entry(
        key: String,
        pkg: String,
        postTimeMs: Long = 1_000L,
        ongoing: Boolean = false,
        conversation: Boolean = false,
        silent: Boolean = false,
        progress: Int = 0,
        progressMax: Int = 0,
        title: String = "Msg",
        text: String = "Body",
    ) = NotificationEntryModel(
        key = key,
        packageName = pkg,
        appName = pkg,
        title = title,
        text = text,
        postTimeMs = postTimeMs,
        isClearable = !ongoing,
        isOngoing = ongoing,
        isConversation = conversation,
        isSilent = silent,
        progress = progress,
        progressMax = progressMax,
        contentIntent = null,
        replyAction = null,
    )

    @Test
    fun silentAndConversationClassifiersHandleRankingAndLegacyApis() {
        // Silent importance levels (IMPORTANCE_NONE=0, IMPORTANCE_MIN=1, IMPORTANCE_LOW=2)
        assertTrue(NotificationShadeLogic.isSilentNotification(rankingImportance = 2, legacyPriority = 0, isAmbient = false))
        assertFalse(NotificationShadeLogic.isSilentNotification(rankingImportance = 3, legacyPriority = -2, isAmbient = false))
        // Legacy < API 24 fallback when rankingImportance is null
        assertTrue(NotificationShadeLogic.isSilentNotification(rankingImportance = null, legacyPriority = -1, isAmbient = false))
        assertFalse(NotificationShadeLogic.isSilentNotification(rankingImportance = null, legacyPriority = 0, isAmbient = false))
        // Ambient flag always classified as silent
        assertTrue(NotificationShadeLogic.isSilentNotification(rankingImportance = 4, legacyPriority = 1, isAmbient = true))

        // Conversation classifier
        assertTrue(NotificationShadeLogic.isConversationNotification("msg", false, false, false))
        assertTrue(NotificationShadeLogic.isConversationNotification(null, hasMessagesExtra = true, false, false))
        assertTrue(NotificationShadeLogic.isConversationNotification(null, false, hasReplyAction = true, false))
        assertTrue(NotificationShadeLogic.isConversationNotification(null, false, false, hasConversationShortcut = true))
        assertFalse(NotificationShadeLogic.isConversationNotification("status", false, false, false))
    }

    @Test
    fun formatProgressLabelFormatsDeterminateAndIndeterminateSafely() {
        assertNull(NotificationShadeLogic.formatProgressLabel(0, 0, false))
        assertEquals("IN PROGRESS", NotificationShadeLogic.formatProgressLabel(0, 0, true))
        assertEquals("50% (50/100)", NotificationShadeLogic.formatProgressLabel(50, 100, false))
        assertEquals("100% (100/100)", NotificationShadeLogic.formatProgressLabel(150, 100, false))
    }

    @Test
    fun shouldDisplayEntryFiltersByAllConversationRepliesOngoingAndSilentTabs() {
        assertTrue(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.chat",
                hasReplyAction = true,
                isConversation = true,
                isOngoing = false,
                filterTab = NotificationFilterTab.CONVERSATIONS,
                mutedPackages = emptySet(),
            ),
        )
        assertTrue(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.chat",
                hasReplyAction = true,
                isOngoing = false,
                filterTab = NotificationFilterTab.REPLIES,
                mutedPackages = emptySet(),
            ),
        )
        assertFalse(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.chat",
                hasReplyAction = false,
                isOngoing = false,
                filterTab = NotificationFilterTab.REPLIES,
                mutedPackages = emptySet(),
            ),
        )
        assertTrue(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.dl",
                hasReplyAction = false,
                isOngoing = false,
                hasProgress = true,
                filterTab = NotificationFilterTab.ONGOING,
                mutedPackages = emptySet(),
            ),
        )
        assertTrue(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.weather",
                hasReplyAction = false,
                isOngoing = true,
                isSilent = true,
                filterTab = NotificationFilterTab.SILENT,
                mutedPackages = emptySet(),
            ),
        )
        assertFalse(
            NotificationShadeLogic.shouldDisplayEntry(
                packageName = "com.noisy",
                hasReplyAction = true,
                isOngoing = true,
                filterTab = NotificationFilterTab.ALL,
                mutedPackages = setOf("com.noisy"),
            ),
        )
    }

    @Test
    fun partitionAndSummarizeSeparateSilentPrioritizePinnedAndExcludeHiddenOrSnoozed() {
        val groups = listOf(
            AppNotificationGroup(
                packageName = "com.pinned.old",
                appName = "PinnedApp",
                appIcon = null,
                latestPostTimeMs = 1_000L,
                entries = listOf(entry("k_pin", "com.pinned.old", postTimeMs = 1_000L, conversation = true)),
            ),
            AppNotificationGroup(
                packageName = "com.recent.alert",
                appName = "RecentApp",
                appIcon = null,
                latestPostTimeMs = 5_000L,
                entries = listOf(
                    entry("k_alert", "com.recent.alert", postTimeMs = 5_000L, progress = 40, progressMax = 100),
                    entry("k_snoozed", "com.recent.alert", postTimeMs = 6_000L),
                    entry("k_silent", "com.recent.alert", postTimeMs = 4_000L, silent = true),
                ),
            ),
            AppNotificationGroup(
                packageName = "com.hidden.ads",
                appName = "HiddenApp",
                appIcon = null,
                latestPostTimeMs = 9_000L,
                entries = listOf(entry("k_ad", "com.hidden.ads", postTimeMs = 9_000L)),
            ),
        )

        val muted = setOf("com.hidden.ads")
        val pinned = setOf("com.pinned.old")
        val localSnoozed = setOf("k_snoozed")

        val summary = NotificationShadeLogic.summarizeGroups(
            groups = groups,
            mutedPackages = muted,
            pinnedPackages = pinned,
            snoozedCount = 1,
            locallySnoozedKeys = localSnoozed,
        )
        assertEquals(3, summary.totalCount)
        assertEquals(2, summary.alertingCount)
        assertEquals(1, summary.conversationsCount)
        assertEquals(1, summary.ongoingCount) // progress = 40/100
        assertEquals(1, summary.silentCount)
        assertEquals(1, summary.snoozedCount)
        assertEquals(1, summary.pinnedPackagesCount)
        assertEquals(1, summary.mutedCount)

        val partition = NotificationShadeLogic.partitionGroups(
            groups = groups,
            filterTab = NotificationFilterTab.ALL,
            mutedPackages = muted,
            pinnedPackages = pinned,
            locallySnoozedKeys = localSnoozed,
        )
        assertEquals(2, partition.primaryGroups.size)
        // Pinned app sorts first despite older timestamp (1000 vs 5000)
        assertEquals("com.pinned.old", partition.primaryGroups[0].packageName)
        assertTrue(partition.primaryGroups[0].isPinned)
        assertEquals("com.recent.alert", partition.primaryGroups[1].packageName)
        assertEquals(listOf("k_alert"), partition.primaryGroups[1].entries.map { it.key })

        assertEquals(1, partition.silentGroups.size)
        assertEquals(listOf("k_silent"), partition.silentGroups[0].entries.map { it.key })

        val conversationsOnly = NotificationShadeLogic.filterGroups(
            groups = groups,
            filterTab = NotificationFilterTab.CONVERSATIONS,
            mutedPackages = muted,
            pinnedPackages = pinned,
            locallySnoozedKeys = localSnoozed,
        )
        assertEquals(1, conversationsOnly.size)
        assertEquals("com.pinned.old", conversationsOnly.first().packageName)
    }

    @Test
    fun ringerModeCyclesSafelyWithAndWithoutDndPolicyAccess() {
        assertEquals(
            AkRingerMode.VIBRATE,
            NotificationShadeLogic.nextRingerMode(AkRingerMode.NORMAL, dndPolicyGranted = false),
        )
        assertEquals(
            AkRingerMode.NORMAL,
            NotificationShadeLogic.nextRingerMode(AkRingerMode.VIBRATE, dndPolicyGranted = false),
        )
        assertEquals(
            AkRingerMode.SILENT,
            NotificationShadeLogic.nextRingerMode(AkRingerMode.VIBRATE, dndPolicyGranted = true),
        )
        assertEquals(
            AkRingerMode.NORMAL,
            NotificationShadeLogic.nextRingerMode(AkRingerMode.SILENT, dndPolicyGranted = true),
        )
    }

    @Test
    fun formatClipboardTextFormatsInboxLinesAndSingleBodyCleanly() {
        val single = NotificationShadeLogic.formatClipboardText("Signal", "Alice", "Meet at 5", emptyList())
        assertEquals("Signal — Alice\nMeet at 5", single)

        val multi = NotificationShadeLogic.formatClipboardText(
            appName = "Mail",
            title = "Mail",
            text = "Summary",
            textLines = listOf("First email", "Second email"),
        )
        assertEquals("Mail\nFirst email\nSecond email", multi)
    }
}
