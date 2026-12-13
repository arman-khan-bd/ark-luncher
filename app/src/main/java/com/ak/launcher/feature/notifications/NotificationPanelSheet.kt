package com.ak.launcher.feature.notifications

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.widgets.data.MediaControlState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full custom System & Notification Shade overlay titled "System log".
 * Integrates NotificationListenerService features (expand/collapse, images, action buttons,
 * inline replies with smart choices, swipe dismiss, clear all, snooze, grouping, conversations,
 * silent section, ongoing & progress notifications, local history, and per-app pin/hide rules)
 * alongside full Quick Settings tiles, audio mixer, brightness, and media controls.
 */
@Composable
fun NotificationPanelSheet(
    telemetry: DeviceTelemetry,
    listenerAccessEnabled: Boolean,
    groups: List<AppNotificationGroup>,
    silentGroups: List<AppNotificationGroup> = emptyList(),
    snoozedEntries: List<SnoozedNotificationModel> = emptyList(),
    historyEntries: List<NotificationHistoryEntity> = emptyList(),
    appRules: List<AppNotificationRuleEntity> = emptyList(),
    filterTab: NotificationFilterTab,
    mutedPackages: Set<String>,
    summary: NotificationShadeSummary,
    torchEnabled: Boolean,
    controlsSnapshot: SystemControlsSnapshot,
    activeQsTiles: List<QsTileId> = QsTileSpecRegistry.DEFAULT_ACTIVE_TILES,
    mediaState: MediaControlState,
    showSliders: Boolean = true,
    globalOverlayConnected: Boolean = false,
    onClose: () -> Unit,
    onDragShadeVertical: ((Float) -> Unit)? = null,
    onReleaseShadeVertical: (() -> Unit)? = null,
    onOpenShadeSetup: () -> Unit = {},
    onOpenSystemPanel: () -> Unit = {},
    onQsTileTap: (QsTileId) -> Unit,
    onQsTileLongPress: (QsTileId) -> Unit,
    onMoveQsTile: (QsTileId, Int) -> Unit = { _, _ -> },
    onAddQsTile: (QsTileId) -> Unit = {},
    onRemoveQsTile: (QsTileId) -> Unit = {},
    onResetQsTiles: () -> Unit = {},
    onRequestOrOpenShizuku: () -> Unit = {},
    onToggleAutoBrightness: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenSystemQsShade: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessLongPress: () -> Unit = {},
    onGrantWriteSettings: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeLongPress: () -> Unit = {},
    onRingVolumeChange: (Float) -> Unit,
    onNotificationVolumeChange: (Float) -> Unit,
    onAlarmVolumeChange: (Float) -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onSelectFilterTab: (NotificationFilterTab) -> Unit,
    onTogglePinPackage: (String, String) -> Unit = { _, _ -> },
    onToggleHidePackage: (String, String) -> Unit = { _, _ -> },
    onToggleMutePackage: (String) -> Unit,
    onClearMutedPackages: () -> Unit,
    onDeleteAppRule: (String) -> Unit = {},
    onSnoozeNotification: (NotificationEntryModel, Long) -> Unit = { _, _ -> },
    onReleaseLocalSnooze: (String) -> Unit = {},
    onCopyHistoryItem: (NotificationHistoryEntity) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onOpenAppNotificationSettings: (String) -> Unit,
    onTriggerNotificationAction: (NotificationButtonAction) -> Unit,
    onCopyNotificationText: (NotificationEntryModel) -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenNotification: (NotificationEntryModel) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onInlineReply: (NotificationEntryModel, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val styles = LocalAkTextStyles.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }

    var qsExpanded by remember { mutableStateOf(false) }
    var qsEditMode by remember { mutableStateOf(false) }
    var audioMixerExpanded by remember { mutableStateOf(false) }
    var silentSectionExpanded by remember { mutableStateOf(false) }
    var snoozedSectionExpanded by remember { mutableStateOf(false) }
    var showRulesDrawer by remember { mutableStateOf(false) }
    val insetModifier = if (globalOverlayConnected) {
        Modifier.statusBarsPadding()
    } else {
        Modifier.systemBarsPadding()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.96f))
            .then(insetModifier)
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Title bar: "System log"
        AkWindowTitleBar(
            title = "System log",
            statusTag = if (listenerAccessEnabled) "${summary.totalCount} ACTIVE" else "ACCESS OFF",
            active = true,
            trailingActionIcon = Icons.Outlined.Close,
            onTrailingAction = onClose,
        )

        // System status header strip + QS / Edit QS / OS Panel / Shade Setup shortcuts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.8.dp, AkColors.LineSubtle, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                .background(AkColors.PanelTranslucent)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val timeStr = remember(telemetry.hour, telemetry.minute) {
                String.format(Locale.US, "%02d:%02d", telemetry.hour, telemetry.minute)
            }
            Text(
                text = "$timeStr // BAT ${telemetry.batteryPercent}%${if (telemetry.isCharging) "+" else ""} // ${telemetry.networkLabel}",
                style = styles.consoleCaption.copy(fontSize = 10.sp),
                color = AkColors.SoftCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallHudBadge(
                    label = if (qsExpanded) "COMPACT" else "ALL QS",
                    active = qsExpanded,
                    icon = if (qsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    onClick = {
                        qsExpanded = !qsExpanded
                        if (!qsExpanded) qsEditMode = false
                    },
                )
                SmallHudBadge(
                    label = if (qsEditMode) "DONE QS" else "EDIT QS",
                    active = qsEditMode,
                    icon = Icons.Outlined.Edit,
                    onClick = {
                        qsEditMode = !qsEditMode
                        if (qsEditMode) qsExpanded = true
                    },
                )
                SmallHudBadge(
                    label = "SYS PANEL",
                    active = false,
                    icon = Icons.Outlined.Notifications,
                    onClick = onOpenSystemPanel,
                )
                SmallHudBadge(
                    label = "OS QS",
                    active = false,
                    icon = Icons.Outlined.Tune,
                    onClick = onOpenSystemQsShade,
                )
                SmallHudBadge(
                    label = if (globalOverlayConnected) "OVERLAY ON" else "EVERY APP",
                    active = globalOverlayConnected,
                    icon = Icons.Outlined.Settings,
                    onClick = onOpenShadeSetup,
                )
                SmallHudBadge(
                    label = "SYS",
                    active = false,
                    onClick = onOpenSystemSettings,
                )
            }
        }

        // Scrollable Unified Quick Settings + System Sliders + Media + Notification Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "qs_tiles") {
                QuickSettingsTileSection(
                    expanded = qsExpanded,
                    editMode = qsEditMode,
                    torchEnabled = torchEnabled,
                    controls = controlsSnapshot,
                    activeTileIds = activeQsTiles,
                    onTileTap = onQsTileTap,
                    onTileLongPress = onQsTileLongPress,
                    onMoveTile = onMoveQsTile,
                    onAddTile = onAddQsTile,
                    onRemoveTile = onRemoveQsTile,
                    onResetTiles = onResetQsTiles,
                    onDoneEdit = { qsEditMode = false },
                    onRequestOrOpenShizuku = onRequestOrOpenShizuku,
                )
            }

            if (showSliders) {
                item(key = "system_sliders") {
                    AkFramedPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 10.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BarSliderRow(
                                label = "BRIGHTNESS",
                                icon = Icons.Outlined.Brightness6,
                                value = controlsSnapshot.brightnessFraction,
                                trailingTag = "${(controlsSnapshot.brightnessFraction * 100).roundToInt()}%",
                                secondaryTag = if (controlsSnapshot.autoBrightnessEnabled) {
                                    "AUTO ON"
                                } else if (controlsSnapshot.canWriteSystemSettings) {
                                    "AUTO"
                                } else {
                                    "SYS"
                                },
                                secondaryActive = controlsSnapshot.autoBrightnessEnabled,
                                onSecondaryTagClick = {
                                    if (controlsSnapshot.canWriteSystemSettings) {
                                        onToggleAutoBrightness()
                                    } else {
                                        onGrantWriteSettings()
                                    }
                                },
                                onHeaderLongClick = onBrightnessLongPress,
                                onValueChange = { next ->
                                    activity?.window?.let { win ->
                                        val params = win.attributes
                                        params.screenBrightness = next.coerceIn(0.02f, 1f)
                                        win.attributes = params
                                    }
                                    onBrightnessChange(next)
                                },
                            )

                            BarSliderRow(
                                label = "MEDIA VOL",
                                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                value = controlsSnapshot.volumeFraction,
                                trailingTag = "${(controlsSnapshot.volumeFraction * 100).roundToInt()}%",
                                secondaryTag = if (audioMixerExpanded) "MIXER ▴" else "MIXER ▾",
                                secondaryActive = audioMixerExpanded,
                                onSecondaryTagClick = { audioMixerExpanded = !audioMixerExpanded },
                                onHeaderLongClick = onVolumeLongPress,
                                onValueChange = onVolumeChange,
                            )

                            if (audioMixerExpanded) {
                                BarSliderRow(
                                    label = "RING (${controlsSnapshot.ringerMode.label})",
                                    icon = when (controlsSnapshot.ringerMode) {
                                        AkRingerMode.NORMAL -> Icons.Outlined.NotificationsActive
                                        AkRingerMode.VIBRATE -> Icons.Outlined.Vibration
                                        AkRingerMode.SILENT -> Icons.AutoMirrored.Outlined.VolumeOff
                                    },
                                    value = controlsSnapshot.ringVolumeFraction,
                                    trailingTag = "${(controlsSnapshot.ringVolumeFraction * 100).roundToInt()}%",
                                    onHeaderLongClick = onVolumeLongPress,
                                    onValueChange = onRingVolumeChange,
                                )
                                BarSliderRow(
                                    label = "NOTIFY VOL",
                                    icon = Icons.Outlined.Notifications,
                                    value = controlsSnapshot.notificationVolumeFraction,
                                    trailingTag = "${(controlsSnapshot.notificationVolumeFraction * 100).roundToInt()}%",
                                    onHeaderLongClick = onVolumeLongPress,
                                    onValueChange = onNotificationVolumeChange,
                                )
                                BarSliderRow(
                                    label = "ALARM VOL",
                                    icon = Icons.Outlined.Alarm,
                                    value = controlsSnapshot.alarmVolumeFraction,
                                    trailingTag = "${(controlsSnapshot.alarmVolumeFraction * 100).roundToInt()}%",
                                    onHeaderLongClick = onVolumeLongPress,
                                    onValueChange = onAlarmVolumeChange,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "media_strip") {
                MediaTransportStrip(
                    mediaState = mediaState,
                    onPrev = onMediaPrev,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext,
                )
            }

            item(key = "notif_stream_header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "NOTIFICATION STREAM",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (appRules.isNotEmpty()) {
                                SmallHudBadge(
                                    label = "RULES (${appRules.size})",
                                    active = showRulesDrawer,
                                    icon = Icons.Outlined.Tune,
                                    onClick = { showRulesDrawer = !showRulesDrawer },
                                )
                            }
                            if (mutedPackages.isNotEmpty()) {
                                SmallHudBadge(
                                    label = "UNHIDE (${mutedPackages.size})",
                                    active = false,
                                    isRisky = true,
                                    icon = Icons.Outlined.NotificationsActive,
                                    onClick = onClearMutedPackages,
                                )
                            }
                            if (filterTab == NotificationFilterTab.HISTORY && historyEntries.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .border(0.8.dp, AkColors.Red, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                                        .clickable(onClick = onClearHistory)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "Clear history",
                                        tint = AkColors.Red,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "CLR HIST",
                                        style = styles.consoleCaption,
                                        color = AkColors.Red,
                                    )
                                }
                            } else if (listenerAccessEnabled && summary.totalCount > 0) {
                                Row(
                                    modifier = Modifier
                                        .border(0.8.dp, AkColors.Red, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                                        .clickable(onClick = onClearAll)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "Clear all notifications",
                                        tint = AkColors.Red,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "CLEAR ALL",
                                        style = styles.consoleCaption,
                                        color = AkColors.Red,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NotificationFilterTab.entries.forEach { tab ->
                            val count = when (tab) {
                                NotificationFilterTab.ALL -> summary.totalCount
                                NotificationFilterTab.CONVERSATIONS -> summary.conversationsCount
                                NotificationFilterTab.REPLIES -> summary.repliesCount
                                NotificationFilterTab.ONGOING -> summary.ongoingCount
                                NotificationFilterTab.SILENT -> summary.silentCount
                                NotificationFilterTab.HISTORY -> historyEntries.size
                            }
                            SmallHudBadge(
                                label = "${tab.label} ($count)",
                                active = filterTab == tab,
                                onClick = { onSelectFilterTab(tab) },
                            )
                        }
                    }
                }
            }

            // Per-app Pin / Hide Rules Management Drawer
            if (showRulesDrawer && appRules.isNotEmpty()) {
                item(key = "app_rules_drawer") {
                    AppRulesDrawerPanel(
                        rules = appRules,
                        onTogglePin = onTogglePinPackage,
                        onToggleHide = onToggleHidePackage,
                        onDeleteRule = onDeleteAppRule,
                        onCloseDrawer = { showRulesDrawer = false },
                    )
                }
            }

            // Snoozed notifications collapsible bar (API 26+ system snoozes + API 21-25 local snoozes)
            if (filterTab != NotificationFilterTab.HISTORY && snoozedEntries.isNotEmpty()) {
                item(key = "snoozed_section") {
                    SnoozedNotificationsSection(
                        snoozedEntries = snoozedEntries,
                        expanded = snoozedSectionExpanded,
                        timeFormatter = timeFormatter,
                        onToggleExpand = { snoozedSectionExpanded = !snoozedSectionExpanded },
                        onReleaseLocalSnooze = onReleaseLocalSnooze,
                    )
                }
            }

            if (filterTab == NotificationFilterTab.HISTORY) {
                if (historyEntries.isEmpty()) {
                    item(key = "empty_history") {
                        AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "NO LOCAL NOTIFICATION HISTORY RECORDED YET",
                                    style = styles.consoleLine,
                                    color = AkColors.TextMuted,
                                )
                            }
                        }
                    }
                } else {
                    items(historyEntries, key = { it.historyKey }) { item ->
                        NotificationHistoryCard(
                            item = item,
                            timeFormatter = timeFormatter,
                            onCopy = { onCopyHistoryItem(item) },
                            onToggleHideApp = { onToggleHidePackage(item.packageName, item.appName) },
                        )
                    }
                }
            } else if (!listenerAccessEnabled) {
                item(key = "listener_access_card") {
                    AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Notification listener access is optional and currently off. System controls above remain active.",
                                style = styles.consoleLine,
                                color = AkColors.Text,
                            )
                            AkCommandRow(
                                command = "Enable Notification Access in Android Settings",
                                metaTag = "OPTIONAL",
                                leadingIcon = Icons.Outlined.Notifications,
                                active = true,
                                onClick = onOpenListenerSettings,
                            )
                        }
                    }
                }
            } else if (groups.isEmpty() && silentGroups.isEmpty()) {
                item(key = "empty_notifications") {
                    AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when (filterTab) {
                                    NotificationFilterTab.ALL -> "NO ACTIVE SYSTEM NOTIFICATIONS"
                                    NotificationFilterTab.CONVERSATIONS -> "NO ACTIVE CONVERSATION NOTIFICATIONS"
                                    NotificationFilterTab.REPLIES -> "NO REPLY-ENABLED NOTIFICATIONS"
                                    NotificationFilterTab.ONGOING -> "NO ONGOING OR PROGRESS NOTIFICATIONS"
                                    NotificationFilterTab.SILENT -> "NO SILENT NOTIFICATIONS"
                                    NotificationFilterTab.HISTORY -> ""
                                },
                                style = styles.consoleLine,
                                color = AkColors.TextMuted,
                            )
                        }
                    }
                }
            } else {
                // Primary section (Alerting / Pinned / Conversations / Filtered Tab)
                items(groups, key = { "pri_${it.packageName}" }) { group ->
                    AppNotificationGroupCard(
                        group = group,
                        timeFormatter = timeFormatter,
                        onOpenEntry = onOpenNotification,
                        onDismiss = onDismissNotification,
                        onReply = onInlineReply,
                        onSnooze = onSnoozeNotification,
                        onTriggerAction = onTriggerNotificationAction,
                        onCopyEntry = onCopyNotificationText,
                        onTogglePin = { onTogglePinPackage(group.packageName, group.appName) },
                        onMuteApp = { onToggleHidePackage(group.packageName, group.appName) },
                        onAppNotifSettings = { onOpenAppNotificationSettings(group.packageName) },
                    )
                }

                // Dedicated Collapsible Silent Section in ALL mode
                if (filterTab == NotificationFilterTab.ALL && silentGroups.isNotEmpty()) {
                    item(key = "silent_section_header") {
                        val silentCount = silentGroups.sumOf { it.entries.size }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    0.8.dp,
                                    if (silentSectionExpanded) AkColors.Cyan else AkColors.Line,
                                    NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp),
                                )
                                .background(AkColors.PanelTranslucent)
                                .clickable { silentSectionExpanded = !silentSectionExpanded }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsOff,
                                    contentDescription = "Silent notifications",
                                    tint = AkColors.SoftCyan,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "SILENT NOTIFICATIONS ($silentCount)",
                                    style = styles.consoleCaption,
                                    color = AkColors.SoftCyan,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (silentSectionExpanded) "COLLAPSE" else "EXPAND",
                                    style = styles.consoleCaption.copy(fontSize = 9.sp),
                                    color = AkColors.Cyan,
                                )
                                Icon(
                                    imageVector = if (silentSectionExpanded) {
                                        Icons.Outlined.KeyboardArrowUp
                                    } else {
                                        Icons.Outlined.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    tint = AkColors.Cyan,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    if (silentSectionExpanded) {
                        items(silentGroups, key = { "sil_${it.packageName}" }) { group ->
                            AppNotificationGroupCard(
                                group = group,
                                timeFormatter = timeFormatter,
                                onOpenEntry = onOpenNotification,
                                onDismiss = onDismissNotification,
                                onReply = onInlineReply,
                                onSnooze = onSnoozeNotification,
                                onTriggerAction = onTriggerNotificationAction,
                                onCopyEntry = onCopyNotificationText,
                                onTogglePin = { onTogglePinPackage(group.packageName, group.appName) },
                                onMuteApp = { onToggleHidePackage(group.packageName, group.appName) },
                                onAppNotifSettings = { onOpenAppNotificationSettings(group.packageName) },
                            )
                        }
                    }
                }
            }
        }

        // Swipe-up handle to close System log smoothly following finger
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(onDragShadeVertical, onReleaseShadeVertical) {
                    var dragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragY = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            if (onDragShadeVertical != null) {
                                onDragShadeVertical(dragAmount)
                            } else {
                                dragY += dragAmount
                                if (dragY < -55f) onClose()
                            }
                        },
                        onDragEnd = { onReleaseShadeVertical?.invoke() },
                        onDragCancel = { onReleaseShadeVertical?.invoke() },
                    )
                }
                .clickable(onClick = onClose)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(3.dp)
                    .background(AkColors.Line),
            )
        }
    }
}

@Composable
private fun AppRulesDrawerPanel(
    rules: List<AppNotificationRuleEntity>,
    onTogglePin: (String, String) -> Unit,
    onToggleHide: (String, String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onCloseDrawer: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp, active = true) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PER-APP PIN & HIDE RULES",
                    style = styles.consoleCaption,
                    color = AkColors.Cyan,
                )
                SmallHudBadge(label = "CLOSE", active = false, onClick = onCloseDrawer)
            }
            rules.forEach { rule ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.7.dp, AkColors.LineSubtle)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = rule.appName,
                        style = styles.consoleCaption,
                        color = AkColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallHudBadge(
                            label = if (rule.isPinned) "PINNED" else "PIN",
                            active = rule.isPinned,
                            icon = Icons.Outlined.PushPin,
                            onClick = { onTogglePin(rule.packageName, rule.appName) },
                        )
                        SmallHudBadge(
                            label = if (rule.isHidden) "HIDDEN" else "HIDE",
                            active = rule.isHidden,
                            isRisky = rule.isHidden,
                            icon = Icons.Outlined.NotificationsOff,
                            onClick = { onToggleHide(rule.packageName, rule.appName) },
                        )
                        SmallHudBadge(
                            label = "CLR",
                            active = false,
                            onClick = { onDeleteRule(rule.packageName) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SnoozedNotificationsSection(
    snoozedEntries: List<SnoozedNotificationModel>,
    expanded: Boolean,
    timeFormatter: SimpleDateFormat,
    onToggleExpand: () -> Unit,
    onReleaseLocalSnooze: (String) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Snooze,
                        contentDescription = "Snoozed",
                        tint = AkColors.Cyan,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "SNOOZED (${snoozedEntries.size})",
                        style = styles.consoleCaption,
                        color = AkColors.Cyan,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = AkColors.SoftCyan,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (expanded) {
                snoozedEntries.forEach { snoozed ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.7.dp, AkColors.LineSubtle)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${snoozed.appName}: ${snoozed.title}",
                                style = styles.consoleCaption,
                                color = AkColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "At ${timeFormatter.format(Date(snoozed.snoozedAtMs))} • ${if (snoozed.isSystemSnooze) "OS SNOOZE" else "TIMED"}",
                                style = styles.consoleCaption.copy(fontSize = 9.sp),
                                color = AkColors.SoftCyan,
                            )
                        }
                        if (!snoozed.isSystemSnooze) {
                            SmallHudBadge(
                                label = "WAKE",
                                active = true,
                                onClick = { onReleaseLocalSnooze(snoozed.key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationHistoryCard(
    item: NotificationHistoryEntity,
    timeFormatter: SimpleDateFormat,
    onCopy: () -> Unit,
    onToggleHideApp: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 9.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = AkColors.Cyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = item.appName.uppercase(Locale.US),
                        style = styles.consoleCaption,
                        color = AkColors.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.status,
                        style = styles.consoleCaption.copy(fontSize = 8.sp),
                        color = if (item.status == "ACTIVE") AkColors.Cyan else AkColors.SoftCyan,
                        modifier = Modifier
                            .border(0.6.dp, AkColors.Line)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = timeFormatter.format(Date(item.updatedAtMs)),
                    style = styles.consoleCaption.copy(fontSize = 10.sp),
                    color = AkColors.SoftCyan,
                )
            }
            if (item.title.isNotEmpty()) {
                Text(
                    text = item.title,
                    style = styles.menuItem.copy(fontSize = 13.sp),
                    color = AkColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.bodyText.isNotEmpty()) {
                Text(
                    text = item.bodyText,
                    style = styles.consoleLine.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = AkColors.SoftCyan,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.isConversation) {
                    Text(text = "CHAT", style = styles.consoleCaption.copy(fontSize = 8.sp), color = AkColors.Cyan)
                }
                if (item.isOngoing) {
                    Text(text = "ONGOING", style = styles.consoleCaption.copy(fontSize = 8.sp), color = AkColors.SoftCyan)
                }
                if (item.isSilent) {
                    Text(text = "SILENT", style = styles.consoleCaption.copy(fontSize = 8.sp), color = AkColors.TextMuted)
                }
                Spacer(modifier = Modifier.weight(1f))
                SmallHudBadge(
                    label = "COPY",
                    active = false,
                    icon = Icons.Outlined.ContentCopy,
                    onClick = onCopy,
                )
                SmallHudBadge(
                    label = "HIDE APP",
                    active = false,
                    icon = Icons.Outlined.NotificationsOff,
                    onClick = onToggleHideApp,
                )
            }
        }
    }
}

private data class QsTileUiModel(
    val id: QsTileId,
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val risky: Boolean = false,
    val subTag: String? = null,
)

private fun buildQsTileUiModel(
    id: QsTileId,
    torchEnabled: Boolean,
    controls: SystemControlsSnapshot,
): QsTileUiModel {
    val shizukuReady = controls.shizukuStatus == ShizukuStatus.READY
    val ringerIcon = when (controls.ringerMode) {
        AkRingerMode.NORMAL -> Icons.AutoMirrored.Outlined.VolumeUp
        AkRingerMode.VIBRATE -> Icons.Outlined.Vibration
        AkRingerMode.SILENT -> Icons.AutoMirrored.Outlined.VolumeOff
    }
    return when (id) {
        QsTileId.WIFI -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.Wifi,
            active = controls.wifiEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.BLUETOOTH -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.Bluetooth,
            active = controls.bluetoothEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.TORCH -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.FlashlightOn,
            active = torchEnabled,
        )
        QsTileId.DND -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.DoNotDisturbOn,
            active = controls.dndEnabled,
        )
        QsTileId.RINGER -> QsTileUiModel(
            id = id,
            label = controls.ringerMode.label,
            icon = ringerIcon,
            active = controls.ringerMode != AkRingerMode.NORMAL,
        )
        QsTileId.MOBILE_DATA -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.SignalCellularAlt,
            active = controls.mobileDataEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.ROTATE -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.ScreenRotation,
            active = controls.autoRotateEnabled,
        )
        QsTileId.AUTO_BRIGHTNESS -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.BrightnessAuto,
            active = controls.autoBrightnessEnabled,
        )
        QsTileId.DARK_MODE -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.DarkMode,
            active = controls.darkModeEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.LOCATION -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.LocationOn,
            active = controls.locationEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.HOTSPOT -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.WifiTethering,
            active = controls.hotspotEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.NFC -> QsTileUiModel(
            id = id,
            label = if (controls.nfcSupported) id.label else "No NFC",
            icon = Icons.Outlined.Nfc,
            active = controls.nfcEnabled,
            subTag = when {
                !controls.nfcSupported -> "N/A"
                shizukuReady -> "SHZ"
                else -> null
            },
        )
        QsTileId.BATTERY_SAVER -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.BatterySaver,
            active = controls.batterySaverEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.AIRPLANE -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.AirplanemodeActive,
            active = controls.airplaneModeEnabled,
            risky = controls.airplaneModeEnabled,
            subTag = if (shizukuReady) "SHZ" else null,
        )
        QsTileId.SCREENSHOT -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.Screenshot,
            active = false,
            subTag = if (controls.screenshotSupported && (controls.accessibilityReady || shizukuReady)) null else "ACC",
        )
        QsTileId.LOCK -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.Lock,
            active = false,
            risky = true,
            subTag = if (controls.lockSupported && (controls.accessibilityReady || shizukuReady)) null else "ACC",
        )
        QsTileId.POWER -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.PowerSettingsNew,
            active = false,
            risky = true,
            subTag = if (controls.accessibilityReady) null else "ACC",
        )
        QsTileId.SETTINGS -> QsTileUiModel(
            id = id,
            label = id.label,
            icon = Icons.Outlined.Settings,
            active = false,
        )
    }
}

@Composable
private fun QuickSettingsTileSection(
    expanded: Boolean,
    editMode: Boolean,
    torchEnabled: Boolean,
    controls: SystemControlsSnapshot,
    activeTileIds: List<QsTileId>,
    onTileTap: (QsTileId) -> Unit,
    onTileLongPress: (QsTileId) -> Unit,
    onMoveTile: (QsTileId, Int) -> Unit,
    onAddTile: (QsTileId) -> Unit,
    onRemoveTile: (QsTileId) -> Unit,
    onResetTiles: () -> Unit,
    onDoneEdit: () -> Unit,
    onRequestOrOpenShizuku: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val uiTiles = activeTileIds.map { id -> buildQsTileUiModel(id, torchEnabled, controls) }

    if (editMode) {
        val availableToAdd = QsTileSpecRegistry.availableToAdd(activeTileIds)
        AkFramedPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 10.dp,
            active = true,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CUSTOMIZE QS (${uiTiles.size}/${QsTileId.entries.size})",
                        style = styles.consoleCaption,
                        color = AkColors.Cyan,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallHudBadge(
                            label = "RESET",
                            active = false,
                            icon = Icons.Outlined.Refresh,
                            onClick = onResetTiles,
                        )
                        SmallHudBadge(
                            label = "DONE",
                            active = true,
                            onClick = onDoneEdit,
                        )
                    }
                }

                if (uiTiles.isEmpty()) {
                    Text(
                        text = "ALL TILES REMOVED // ADD TILES BELOW",
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = AkColors.SoftCyan,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        uiTiles.forEachIndexed { index, tile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.8.dp, AkColors.LineSubtle, NotchedCornerShape(5.dp, 0.dp, 5.dp, 0.dp))
                                    .background(AkColors.PanelTranslucent)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = tile.label,
                                        tint = if (tile.risky) AkColors.Red else AkColors.Cyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "${index + 1}. ${tile.label}${if (tile.id.supportsShizukuDirect) " [SHZ]" else ""}",
                                        style = styles.consoleCaption,
                                        color = AkColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (index > 0) {
                                        SmallHudBadge(
                                            label = "UP",
                                            active = false,
                                            icon = Icons.Outlined.KeyboardArrowUp,
                                            onClick = { onMoveTile(tile.id, -1) },
                                        )
                                    }
                                    if (index < uiTiles.lastIndex) {
                                        SmallHudBadge(
                                            label = "DN",
                                            active = false,
                                            icon = Icons.Outlined.KeyboardArrowDown,
                                            onClick = { onMoveTile(tile.id, 1) },
                                        )
                                    }
                                    SmallHudBadge(
                                        label = "RM",
                                        active = false,
                                        isRisky = true,
                                        icon = Icons.Outlined.DeleteOutline,
                                        onClick = { onRemoveTile(tile.id) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (availableToAdd.isNotEmpty()) {
                    HorizontalDivider(color = AkColors.LineSubtle, thickness = 0.7.dp)
                    Text(
                        text = "AVAILABLE TO ADD (${availableToAdd.size})",
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = AkColors.SoftCyan,
                    )
                    availableToAdd.chunked(3).forEach { rowIds ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowIds.forEach { addId ->
                                val model = buildQsTileUiModel(addId, torchEnabled, controls)
                                SmallHudBadge(
                                    label = "+ ${model.label}",
                                    active = false,
                                    icon = Icons.Outlined.Add,
                                    onClick = { onAddTile(addId) },
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!expanded) {
            if (uiTiles.isEmpty()) {
                AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "NO ACTIVE QS TILES",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                        SmallHudBadge(
                            label = "RESET",
                            active = false,
                            icon = Icons.Outlined.Refresh,
                            onClick = onResetTiles,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    uiTiles.take(5).forEach { tile ->
                        PanelControlTile(
                            label = tile.label,
                            icon = tile.icon,
                            active = tile.active,
                            risky = tile.risky,
                            subTag = tile.subTag,
                            onClick = { onTileTap(tile.id) },
                            onLongClick = { onTileLongPress(tile.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            val shizukuStatus = controls.shizukuStatus
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.7.dp, AkColors.LineSubtle, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                    .background(AkColors.PanelTranslucent)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "HOLD ANY TILE/SLIDER FOR SETTINGS",
                    style = styles.consoleCaption.copy(fontSize = 9.sp),
                    color = AkColors.SoftCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                SmallHudBadge(
                    label = shizukuStatus.label,
                    active = shizukuStatus == ShizukuStatus.READY,
                    isRisky = shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED,
                    onClick = onRequestOrOpenShizuku,
                )
            }

            uiTiles.chunked(4).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowTiles.forEach { tile ->
                        PanelControlTile(
                            label = tile.label,
                            icon = tile.icon,
                            active = tile.active,
                            risky = tile.risky,
                            subTag = tile.subTag,
                            onClick = { onTileTap(tile.id) },
                            onLongClick = { onTileLongPress(tile.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PanelControlTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    risky: Boolean = false,
    subTag: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = NotchedCornerShape(topStartCut = 7.dp, bottomEndCut = 7.dp)
    val accentColor = if (risky) AkColors.Red else AkColors.Cyan

    Box(
        modifier = modifier
            .akActiveGlow(active = highlighted, color = accentColor, cornerCut = 7.dp)
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(1.dp, if (highlighted) accentColor else AkColors.Line, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        if (!subTag.isNullOrEmpty()) {
            Text(
                text = subTag,
                style = styles.consoleCaption.copy(fontSize = 7.sp),
                color = if (highlighted) accentColor else AkColors.SoftCyan,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) accentColor else AkColors.SoftCyan,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = styles.consoleCaption.copy(fontSize = 10.sp),
                color = if (highlighted) accentColor else AkColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MediaTransportStrip(
    mediaState: MediaControlState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = "Media",
                    tint = if (mediaState.isPlaying) AkColors.Cyan else AkColors.SoftCyan,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaState.title?.takeIf { it.isNotBlank() } ?: "NO ACTIVE MEDIA",
                        style = styles.menuItem.copy(fontSize = 13.sp),
                        color = AkColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            !mediaState.artist.isNullOrBlank() -> mediaState.artist
                            !mediaState.hasSessionAccess -> "GRANT NOTIFICATION ACCESS FOR TRACK META"
                            mediaState.isPlaying -> "PLAYING"
                            else -> "MEDIA TRANSPORT READY"
                        },
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = AkColors.SoftCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MediaIconButton(icon = Icons.Outlined.SkipPrevious, desc = "Previous", active = false, onClick = onPrev)
                MediaIconButton(
                    icon = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    desc = "Play or Pause",
                    active = mediaState.isPlaying,
                    onClick = onPlayPause,
                )
                MediaIconButton(icon = Icons.Outlined.SkipNext, desc = "Next", active = false, onClick = onNext)
            }
        }
    }
}

@Composable
private fun MediaIconButton(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else AkColors.Panel, shape)
            .border(0.9.dp, if (highlighted) AkColors.Cyan else AkColors.Line, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = if (highlighted) AkColors.Cyan else AkColors.Text,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SmallHudBadge(
    label: String,
    active: Boolean,
    isRisky: Boolean = false,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val accent = when {
        isRisky -> AkColors.Red
        highlighted -> AkColors.Cyan
        else -> AkColors.Line
    }
    val textColor = when {
        isRisky -> AkColors.Red
        highlighted -> AkColors.Cyan
        else -> AkColors.SoftCyan
    }
    val shape = NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else AkColors.Panel, shape)
            .border(0.8.dp, accent, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = label,
            style = styles.consoleCaption.copy(fontSize = 9.sp),
            color = textColor,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BarSliderRow(
    label: String,
    icon: ImageVector,
    value: Float,
    trailingTag: String,
    secondaryTag: String? = null,
    secondaryActive: Boolean = false,
    onSecondaryTagClick: (() -> Unit)? = null,
    onHeaderLongClick: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val haptic = LocalHapticFeedback.current
    val clamped = value.coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = if (onHeaderLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHeaderLongClick()
                        },
                    )
                } else {
                    Modifier
                },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = AkColors.Cyan,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = label,
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = trailingTag,
                    style = styles.consoleCaption,
                    color = AkColors.Text,
                )
                if (secondaryTag != null && onSecondaryTagClick != null) {
                    Text(
                        text = secondaryTag,
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = if (secondaryActive) AkColors.Cyan else AkColors.SoftCyan,
                        modifier = Modifier
                            .background(if (secondaryActive) AkColors.NavyTranslucent else AkColors.Panel)
                            .border(0.8.dp, if (secondaryActive) AkColors.Cyan else AkColors.Line)
                            .clickable(onClick = onSecondaryTagClick)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }

        var widthPx by remember { mutableFloatStateOf(1f) }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        widthPx = size.width.toFloat().coerceAtLeast(1f)
                        onValueChange((offset.x / widthPx).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        widthPx = size.width.toFloat().coerceAtLeast(1f)
                        onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                    }
                },
        ) {
            val segments = 16
            val gap = 3.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val filledCount = (clamped * segments).roundToInt()

            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val filled = i < filledCount
                drawRoundRect(
                    color = if (filled) AkColors.Cyan else AkColors.Panel,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segW, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = if (filled) AkColors.Cyan else AkColors.Line,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segW, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun AppNotificationGroupCard(
    group: AppNotificationGroup,
    timeFormatter: SimpleDateFormat,
    onOpenEntry: (NotificationEntryModel) -> Unit,
    onDismiss: (String) -> Unit,
    onReply: (NotificationEntryModel, String) -> Unit,
    onSnooze: (NotificationEntryModel, Long) -> Unit,
    onTriggerAction: (NotificationButtonAction) -> Unit,
    onCopyEntry: (NotificationEntryModel) -> Unit,
    onTogglePin: () -> Unit,
    onMuteApp: () -> Unit,
    onAppNotifSettings: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var groupExpanded by remember(group.packageName) { mutableStateOf(true) }

    AkFramedPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 10.dp,
        active = group.isPinned,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { groupExpanded = !groupExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (group.appIcon != null) {
                        Image(
                            bitmap = group.appIcon,
                            contentDescription = group.appName,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = group.appName,
                            tint = AkColors.Cyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "${group.appName.uppercase(Locale.US)} (${group.entries.size})",
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (group.isPinned) {
                        Text(
                            text = "PINNED",
                            style = styles.consoleCaption.copy(fontSize = 8.sp),
                            color = AkColors.Cyan,
                            modifier = Modifier
                                .border(0.6.dp, AkColors.Cyan)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallHudBadge(
                        label = if (group.isPinned) "UNPIN" else "PIN",
                        active = group.isPinned,
                        icon = Icons.Outlined.PushPin,
                        onClick = onTogglePin,
                    )
                    SmallHudBadge(
                        label = "HIDE",
                        active = false,
                        icon = Icons.Outlined.NotificationsOff,
                        onClick = onMuteApp,
                    )
                    SmallHudBadge(
                        label = "SET",
                        active = false,
                        icon = Icons.Outlined.Settings,
                        onClick = onAppNotifSettings,
                    )
                    Icon(
                        imageVector = if (groupExpanded) {
                            Icons.Outlined.KeyboardArrowUp
                        } else {
                            Icons.Outlined.KeyboardArrowDown
                        },
                        contentDescription = if (groupExpanded) "Collapse group" else "Expand group",
                        tint = AkColors.SoftCyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = AkColors.LineSubtle)

            if (!groupExpanded) {
                val preview = group.entries.firstOrNull()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { groupExpanded = true },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${preview?.title.orEmpty()}${if (!preview?.text.isNullOrBlank()) " — ${preview?.text}" else ""}",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = timeFormatter.format(Date(group.latestPostTimeMs)),
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = AkColors.SoftCyan,
                    )
                }
            } else {
                group.entries.forEach { entry ->
                    NotificationEntryRow(
                        entry = entry,
                        timeText = timeFormatter.format(Date(entry.postTimeMs)),
                        onOpen = { onOpenEntry(entry) },
                        onDismiss = { onDismiss(entry.key) },
                        onReply = { text -> onReply(entry, text) },
                        onSnooze = { durationMs -> onSnooze(entry, durationMs) },
                        onTriggerAction = onTriggerAction,
                        onCopy = { onCopyEntry(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationEntryRow(
    entry: NotificationEntryModel,
    timeText: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onReply: (String) -> Unit,
    onSnooze: (Long) -> Unit,
    onTriggerAction: (NotificationButtonAction) -> Unit,
    onCopy: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var dragOffsetX by remember(entry.key) { mutableFloatStateOf(0f) }
    var replying by remember(entry.key) { mutableStateOf(false) }
    var choosingSnooze by remember(entry.key) { mutableStateOf(false) }
    var expanded by remember(entry.key) { mutableStateOf(false) }
    var replyDraft by remember(entry.key) { mutableStateOf("") }

    val shape = NotchedCornerShape(topStartCut = 6.dp, bottomEndCut = 6.dp)
    val progressLabel = NotificationShadeLogic.formatProgressLabel(
        progress = entry.progress,
        progressMax = entry.progressMax,
        indeterminate = entry.progressIndeterminate,
    )
    val hasExpandableDetails = entry.textLines.isNotEmpty() ||
        entry.messages.size > 2 ||
        entry.bigPicture != null ||
        entry.text.length > 72 ||
        entry.subText.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(0.8.dp, if (entry.isConversation) AkColors.Cyan else AkColors.Line, shape)
            .pointerInput(entry.key, entry.isClearable) {
                if (!entry.isClearable) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetX += dragAmount
                    },
                    onDragEnd = {
                        if (kotlin.math.abs(dragOffsetX) > 180f) {
                            onDismiss()
                        } else {
                            dragOffsetX = 0f
                        }
                    },
                    onDragCancel = { dragOffsetX = 0f },
                )
            }
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Header: Large icon/avatar + title/conversationTitle + tags + time + expand toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entry.largeIcon != null) {
                Image(
                    bitmap = entry.largeIcon,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                        .border(0.8.dp, AkColors.Cyan, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.conversationTitle.ifBlank { entry.title },
                    style = styles.menuItem.copy(fontSize = 14.sp),
                    color = AkColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subText.isNotEmpty()) {
                    Text(
                        text = entry.subText,
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (entry.isConversation) {
                    Text(
                        text = "CHAT",
                        style = styles.consoleCaption.copy(fontSize = 8.sp),
                        color = AkColors.Cyan,
                        modifier = Modifier
                            .border(0.6.dp, AkColors.Cyan)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (entry.isOngoing) {
                    Text(
                        text = "ONGOING",
                        style = styles.consoleCaption.copy(fontSize = 8.sp),
                        color = AkColors.SoftCyan,
                        modifier = Modifier
                            .border(0.6.dp, AkColors.Line)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = timeText,
                    style = styles.consoleCaption.copy(fontSize = 10.sp),
                    color = AkColors.SoftCyan,
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = AkColors.Cyan,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { expanded = !expanded },
                )
            }
        }

        // Ongoing / Progress bar + exact percent label
        if (entry.progressMax > 0 || entry.progressIndeterminate) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (progressLabel != null) {
                    Text(
                        text = progressLabel,
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.Cyan,
                    )
                }
                if (entry.progressIndeterminate) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = AkColors.Cyan,
                        trackColor = AkColors.Panel,
                    )
                } else {
                    val frac = (entry.progress.toFloat() / entry.progressMax.coerceAtLeast(1)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = AkColors.Cyan,
                        trackColor = AkColors.Panel,
                    )
                }
            }
        }

        // Conversation messages (MessagingStyle)
        if (entry.messages.isNotEmpty()) {
            val visibleMsgs = if (expanded) entry.messages else entry.messages.takeLast(2)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                visibleMsgs.forEach { msg ->
                    Text(
                        text = if (msg.sender.isNotBlank()) "${msg.sender}: ${msg.text}" else msg.text,
                        style = styles.consoleLine.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = AkColors.SoftCyan,
                        maxLines = if (expanded) 4 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else if (expanded && entry.textLines.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                entry.textLines.take(8).forEach { line ->
                    Text(
                        text = line,
                        style = styles.consoleLine.copy(fontSize = 11.sp, lineHeight = 15.sp),
                        color = AkColors.SoftCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else if (entry.text.isNotEmpty()) {
            Text(
                text = entry.text,
                style = styles.consoleLine.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = AkColors.SoftCyan,
                maxLines = if (expanded) 12 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Big Picture Notification Image Preview
        if (entry.bigPicture != null) {
            Image(
                bitmap = entry.bigPicture,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (expanded) 220.dp else 108.dp)
                    .clip(NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                    .border(0.8.dp, AkColors.Line, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp)),
            )
        }

        // Action Bar: System Actions + Reply + Snooze + Expand + Copy + Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            entry.buttonActions.forEach { action ->
                SmallHudBadge(
                    label = action.label.uppercase(Locale.US),
                    active = false,
                    onClick = { onTriggerAction(action) },
                )
            }

            if (entry.replyAction != null) {
                SmallHudBadge(
                    label = entry.replyAction.label.uppercase(Locale.US),
                    active = replying,
                    icon = Icons.AutoMirrored.Outlined.Reply,
                    onClick = { replying = !replying },
                )
            }

            if (entry.isClearable) {
                SmallHudBadge(
                    label = "SNOOZE",
                    active = choosingSnooze,
                    icon = Icons.Outlined.Snooze,
                    onClick = { choosingSnooze = !choosingSnooze },
                )
            }

            if (hasExpandableDetails) {
                SmallHudBadge(
                    label = if (expanded) "LESS" else "MORE",
                    active = expanded,
                    onClick = { expanded = !expanded },
                )
            }

            SmallHudBadge(
                label = "COPY",
                active = false,
                icon = Icons.Outlined.ContentCopy,
                onClick = onCopy,
            )

            if (entry.isClearable) {
                SmallHudBadge(
                    label = "CLR",
                    active = false,
                    onClick = onDismiss,
                )
            }
        }

        // Snooze duration picker
        if (choosingSnooze && entry.isClearable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SNOOZE FOR:",
                    style = styles.consoleCaption.copy(fontSize = 9.sp),
                    color = AkColors.SoftCyan,
                )
                listOf(
                    15 * 60_000L to "15M",
                    30 * 60_000L to "30M",
                    60 * 60_000L to "1H",
                    120 * 60_000L to "2H",
                ).forEach { (durationMs, label) ->
                    SmallHudBadge(
                        label = label,
                        active = false,
                        onClick = {
                            choosingSnooze = false
                            onSnooze(durationMs)
                        },
                    )
                }
            }
        }

        // Inline Reply (with quick RemoteInput choices if available)
        if (replying && entry.replyAction != null) {
            if (entry.replyAction.choices.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entry.replyAction.choices.forEach { choice ->
                        SmallHudBadge(
                            label = choice,
                            active = false,
                            onClick = {
                                onReply(choice)
                                replying = false
                            },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AkSearchBox(
                    query = replyDraft,
                    onQueryChange = { replyDraft = it },
                    placeholder = "INLINE REPLY...",
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .border(1.dp, AkColors.Cyan, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                        .clickable {
                            if (replyDraft.isNotBlank()) {
                                onReply(replyDraft)
                                replyDraft = ""
                                replying = false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send reply",
                        tint = AkColors.Cyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
