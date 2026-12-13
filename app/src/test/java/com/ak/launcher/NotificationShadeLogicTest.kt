package com.ak.launcher

import com.ak.launcher.feature.notifications.AkRingerMode
import com.ak.launcher.feature.notifications.AppNotificationGroup
import com.ak.launcher.feature.notifications.NotificationEntryModel
import com.ak.launcher.feature.notifications.NotificationFilterTab
import com.ak.launcher.feature.notifications.NotificationShadeLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationShadeLogicTest {

    private fun entry(
        key: String,
        pkg: String,
        ongoing: Boolean = false,
        title: String = "Msg",
        text: String = "Body",
    ) = NotificationEntryModel(
        key = key,
        packageName = pkg,
        appName = pkg,
        title = title,
        text = text,
        postTimeMs = 1_000L,
        isClearable = !ongoing,
        isOngoing = ongoing,
        contentIntent = null,
        replyAction = null,
    )

    @Test
    fun shouldDisplayEntryFiltersByTabAndMutedPackages() {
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
                packageName = "com.music",
                hasReplyAction = false,
                isOngoing = true,
                filterTab = NotificationFilterTab.ONGOING,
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
    fun filterAndSummarizeGroupsComputeCountsAndExcludeMutedApps() {
        val groups = listOf(
            AppNotificationGroup(
                packageName = "com.music",
                appName = "Music",
                appIcon = null,
                latestPostTimeMs = 2_000L,
                entries = listOf(entry("1", "com.music", ongoing = true)),
            ),
            AppNotificationGroup(
                packageName = "com.ads",
                appName = "Promo",
                appIcon = null,
                latestPostTimeMs = 1_500L,
                entries = listOf(entry("2", "com.ads", ongoing = false)),
            ),
        )

        val muted = setOf("com.ads")
        val summary = NotificationShadeLogic.summarizeGroups(groups, muted)
        assertEquals(1, summary.totalCount)
        assertEquals(1, summary.ongoingCount)
        assertEquals(1, summary.mutedCount)

        val ongoingOnly = NotificationShadeLogic.filterGroups(groups, NotificationFilterTab.ONGOING, muted)
        assertEquals(1, ongoingOnly.size)
        assertEquals("com.music", ongoingOnly.first().packageName)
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
