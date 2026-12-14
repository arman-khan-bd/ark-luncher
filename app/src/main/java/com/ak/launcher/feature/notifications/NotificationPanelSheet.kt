package com.ak.launcher.feature.notifications

import android.app.Activity
import android.content.res.Configuration
import android.os.SystemClock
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
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AirplanemodeActive
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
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
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.TrafficSpeedFormatter
import com.ak.launcher.feature.notifications.overlay.GlobalShadeDragMath
import com.ak.launcher.feature.widgets.data.MediaControlState
import com.ak.launcher.feature.widgets.data.MediaPlaybackMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
    activePanelActions: List<PanelActionId> = PanelActionSpecRegistry.DEFAULT_ACTIVE_ACTIONS,
    panelActionBarPosition: PanelActionBarPosition = PanelActionBarPosition.TOP,
    qsColumns: Int = 4,
    shadeTransparencyPercent: Int = 6,
    mediaState: MediaControlState,
    quickNoteText: String = "",
    pinnedApps: List<PinnedAppEntity> = emptyList(),
    showSliders: Boolean = true,
    globalOverlayConnected: Boolean = false,
    isLockScreenMode: Boolean = false,
    onClose: () -> Unit,
    onDragShadeVertical: ((Float) -> Unit)? = null,
    onReleaseShadeVertical: ((Float) -> Unit)? = null,
    onHapticPulse: (Boolean) -> Unit = {},
    onOpenShadeSetup: () -> Unit = {},
    onOpenLauncherSettings: () -> Unit = {},
    onOpenSystemPanel: () -> Unit = {},
    onHeaderClockClick: () -> Unit = {},
    onHeaderDateClick: () -> Unit = {},
    onHeaderBatteryClick: () -> Unit = {},
    onQsTileTap: (QsTileId) -> Unit,
    onQsTileLongPress: (QsTileId) -> Unit,
    onMoveQsTile: (QsTileId, Int) -> Unit = { _, _ -> },
    onAddQsTile: (QsTileId) -> Unit = {},
    onRemoveQsTile: (QsTileId) -> Unit = {},
    onResetQsTiles: () -> Unit = {},
    onMovePanelAction: (PanelActionId, Int) -> Unit = { _, _ -> },
    onAddPanelAction: (PanelActionId) -> Unit = {},
    onRemovePanelAction: (PanelActionId) -> Unit = {},
    onResetPanelActions: () -> Unit = {},
    onChangePanelActionPosition: (PanelActionBarPosition) -> Unit = {},
    onSaveQuickNote: (String) -> Unit = {},
    onLaunchPinnedApp: (String) -> Unit = {},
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
    onMediaSeekTo: (Long) -> Unit = {},
    onMediaOpenApp: () -> Unit = {},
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
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val safeColumns = qsColumns.coerceIn(3, 5)
    val panelBgAlpha = GlobalShadeDragMath.panelBackgroundAlpha(shadeTransparencyPercent)

    var qsExpanded by remember { mutableStateOf(false) }
    var qsEditMode by remember { mutableStateOf(false) }
    var actionsEditMode by remember { mutableStateOf(false) }
    var searchNotifsOpen by remember { mutableStateOf(false) }
    var notifSearchQuery by remember { mutableStateOf("") }
    var quickNoteOpen by remember { mutableStateOf(false) }
    var noteDraft by remember(quickNoteText) { mutableStateOf(quickNoteText) }
    var pinnedAppsOpen by remember { mutableStateOf(false) }
    var audioMixerExpanded by remember { mutableStateOf(false) }
    var silentSectionExpanded by remember { mutableStateOf(false) }
    var snoozedSectionExpanded by remember { mutableStateOf(false) }
    var showRulesDrawer by remember { mutableStateOf(false) }
    var sweepDownToSystemPx by remember { mutableFloatStateOf(0f) }
    var localSheetOffsetY by remember { mutableFloatStateOf(0f) }

    val listState = rememberLazyListState()
    val insetModifier = if (globalOverlayConnected) {
        Modifier
            .statusBarsPadding()
            .displayCutoutPadding()
    } else {
        Modifier
            .systemBarsPadding()
            .displayCutoutPadding()
    }

    val latestOnOpenSystemPanel by rememberUpdatedState(onOpenSystemPanel)
    val latestOnHapticPulse by rememberUpdatedState(onHapticPulse)
    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnDragShadeVertical by rememberUpdatedState(onDragShadeVertical)
    val latestOnReleaseShadeVertical by rememberUpdatedState(onReleaseShadeVertical)

    fun handlePanelVerticalDrag(deltaY: Float) {
        val ext = latestOnDragShadeVertical
        if (ext != null) {
            ext(deltaY)
        } else {
            localSheetOffsetY = (localSheetOffsetY + deltaY).coerceAtMost(0f)
        }
    }

    fun handlePanelVerticalRelease(velocityY: Float) {
        val extRelease = latestOnReleaseShadeVertical
        if (extRelease != null) {
            extRelease(velocityY)
        } else {
            val shouldHide = velocityY < -380f || -localSheetOffsetY > 90f
            localSheetOffsetY = 0f
            if (shouldHide) {
                latestOnClose()
            }
        }
    }

    val sweepDownNestedScroll = remember(listState) {
        object : NestedScrollConnection {
            private var overlayPullUpActive = false
            private var overlayPullUpPx = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (overlayPullUpActive && source == NestedScrollSource.UserInput && available.y > 0f) {
                    val returnStep = minOf(available.y, overlayPullUpPx)
                    if (returnStep > 0f) {
                        overlayPullUpPx -= returnStep
                        handlePanelVerticalDrag(returnStep)
                        if (overlayPullUpPx <= 1f) {
                            overlayPullUpActive = false
                            overlayPullUpPx = 0f
                        }
                        return Offset(0f, returnStep)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && atTop && available.y > 0f && !overlayPullUpActive) {
                    sweepDownToSystemPx = (sweepDownToSystemPx + available.y).coerceIn(0f, 160f)
                } else if (sweepDownToSystemPx > 0f && available.y < 0f) {
                    sweepDownToSystemPx = (sweepDownToSystemPx + available.y).coerceAtLeast(0f)
                }

                if (source == NestedScrollSource.UserInput && !listState.canScrollForward && available.y < 0f) {
                    overlayPullUpActive = true
                    overlayPullUpPx = (overlayPullUpPx - available.y).coerceAtLeast(0f)
                    handlePanelVerticalDrag(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (sweepDownToSystemPx >= 80f || (atTop && available.y > 700f && sweepDownToSystemPx >= 28f)) {
                    sweepDownToSystemPx = 0f
                    latestOnHapticPulse(false)
                    latestOnOpenSystemPanel()
                    overlayPullUpActive = false
                    overlayPullUpPx = 0f
                    return Velocity.Zero
                }
                sweepDownToSystemPx = 0f

                if (overlayPullUpActive) {
                    val pulledDist = overlayPullUpPx
                    overlayPullUpActive = false
                    overlayPullUpPx = 0f
                    if (pulledDist > 0f || available.y < -300f) {
                        handlePanelVerticalRelease(available.y)
                    }
                } else if (GlobalShadeDragMath.shouldQuickFlingDismissFromFeed(
                        atBottomEdge = !listState.canScrollForward,
                        unconsumedVelocityY = available.y,
                        draggedUpDistancePx = 0f,
                    )
                ) {
                    latestOnHapticPulse(false)
                    if (latestOnReleaseShadeVertical != null) {
                        latestOnDragShadeVertical?.invoke(-40f)
                        latestOnReleaseShadeVertical?.invoke(available.y.coerceAtMost(-900f))
                    } else {
                        localSheetOffsetY = 0f
                        latestOnClose()
                    }
                }
                return Velocity.Zero
            }
        }
    }

    fun executePanelAction(action: PanelActionId) {
        onHapticPulse(false)
        when (action) {
            PanelActionId.EXPAND_QS -> {
                qsExpanded = !qsExpanded
                if (!qsExpanded) qsEditMode = false
            }
            PanelActionId.EDIT_QS -> {
                qsEditMode = !qsEditMode
                if (qsEditMode) qsExpanded = true
            }
            PanelActionId.SEARCH_NOTIFS -> {
                searchNotifsOpen = !searchNotifsOpen
                if (!searchNotifsOpen) notifSearchQuery = ""
            }
            PanelActionId.QUICK_NOTE -> quickNoteOpen = !quickNoteOpen
            PanelActionId.PINNED_APPS -> pinnedAppsOpen = !pinnedAppsOpen
            PanelActionId.SYS_PANEL -> onOpenSystemPanel()
            PanelActionId.OS_QS -> onOpenSystemQsShade()
            PanelActionId.CLEAR_ALL -> onClearAll()
            PanelActionId.SCREENSHOT -> onQsTileTap(QsTileId.SCREENSHOT)
            PanelActionId.LOCK -> onQsTileTap(QsTileId.LOCK)
            PanelActionId.SHADE_SETUP -> onOpenShadeSetup()
            PanelActionId.SETTINGS -> onOpenLauncherSettings()
        }
    }

    @Composable
    fun RenderActionBarBlock() {
        if (panelActionBarPosition == PanelActionBarPosition.HIDDEN && !actionsEditMode) return
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                activePanelActions.forEach { actionId ->
                    val isActive = when (actionId) {
                        PanelActionId.EXPAND_QS -> qsExpanded
                        PanelActionId.EDIT_QS -> qsEditMode
                        PanelActionId.SEARCH_NOTIFS -> searchNotifsOpen
                        PanelActionId.QUICK_NOTE -> quickNoteOpen
                        PanelActionId.PINNED_APPS -> pinnedAppsOpen
                        PanelActionId.SHADE_SETUP -> globalOverlayConnected
                        else -> false
                    }
                    val icon = when (actionId) {
                        PanelActionId.EXPAND_QS -> if (qsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown
                        PanelActionId.EDIT_QS -> Icons.Outlined.Edit
                        PanelActionId.SEARCH_NOTIFS -> Icons.Outlined.Search
                        PanelActionId.QUICK_NOTE -> Icons.Outlined.EditNote
                        PanelActionId.PINNED_APPS -> Icons.Outlined.Apps
                        PanelActionId.SYS_PANEL -> Icons.Outlined.Notifications
                        PanelActionId.OS_QS -> Icons.Outlined.Tune
                        PanelActionId.CLEAR_ALL -> Icons.Outlined.DeleteSweep
                        PanelActionId.SCREENSHOT -> Icons.Outlined.Screenshot
                        PanelActionId.LOCK -> Icons.Outlined.Lock
                        PanelActionId.SHADE_SETUP -> Icons.Outlined.Tune
                        PanelActionId.SETTINGS -> Icons.Outlined.Settings
                    }
                    SmallHudBadge(
                        label = actionId.label,
                        active = isActive,
                        isRisky = actionId == PanelActionId.CLEAR_ALL || actionId == PanelActionId.LOCK,
                        icon = icon,
                        onClick = { executePanelAction(actionId) },
                    )
                }
                SmallHudBadge(
                    label = if (actionsEditMode) "DONE" else "BAR",
                    active = actionsEditMode,
                    icon = Icons.Outlined.Tune,
                    onClick = {
                        onHapticPulse(false)
                        actionsEditMode = !actionsEditMode
                    },
                )
            }
            if (actionsEditMode) {
                PanelActionBarCustomizer(
                    activeActions = activePanelActions,
                    position = panelActionBarPosition,
                    onMove = { id, d -> onHapticPulse(false); onMovePanelAction(id, d) },
                    onAdd = { id -> onHapticPulse(false); onAddPanelAction(id) },
                    onRemove = { id -> onHapticPulse(false); onRemovePanelAction(id) },
                    onReset = { onHapticPulse(false); onResetPanelActions() },
                    onSelectPosition = { pos -> onHapticPulse(false); onChangePanelActionPosition(pos) },
                    onClose = { onHapticPulse(false); actionsEditMode = false },
                )
            }
        }
    }

    @Composable
    fun RenderHeaderAndQuickActions() {
        Column(verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)) {
            ShadeHudHeaderDeck(
                telemetry = telemetry,
                controls = controlsSnapshot,
                showSeconds = tokens.showSecondsInClock,
                accentColor = tokens.accentColor,
                glowEnabled = tokens.glowEnabled,
                onClockClick = {
                    onHapticPulse(false)
                    onHeaderClockClick()
                },
                onDateClick = {
                    onHapticPulse(false)
                    onHeaderDateClick()
                },
                onBatteryClick = {
                    onHapticPulse(false)
                    onHeaderBatteryClick()
                },
                onNetworkClick = {
                    onHapticPulse(false)
                    onQsTileTap(QsTileId.WIFI)
                },
                onNetworkLongPress = {
                    onHapticPulse(true)
                    onQsTileLongPress(QsTileId.WIFI)
                },
                onSettingsClick = {
                    onHapticPulse(false)
                    onOpenSystemSettings()
                },
                onSettingsLongPress = {
                    onHapticPulse(true)
                    onOpenShadeSetup()
                },
                onPowerClick = {
                    onHapticPulse(true)
                    onQsTileTap(QsTileId.POWER)
                },
                onPowerLongPress = {
                    onHapticPulse(true)
                    onOpenShadeSetup()
                },
            )
            if (panelActionBarPosition == PanelActionBarPosition.TOP ||
                (panelActionBarPosition == PanelActionBarPosition.HIDDEN && actionsEditMode)
            ) {
                RenderActionBarBlock()
            }
        }
    }

    val normalizedQuery = notifSearchQuery.trim()
    val filteredGroups = remember(groups, normalizedQuery) {
        if (normalizedQuery.isEmpty()) groups
        else groups.mapNotNull { g ->
            val matched = g.entries.filter { e ->
                e.appName.contains(normalizedQuery, ignoreCase = true) ||
                    e.title.contains(normalizedQuery, ignoreCase = true) ||
                    e.text.contains(normalizedQuery, ignoreCase = true) ||
                    e.subText.contains(normalizedQuery, ignoreCase = true) ||
                    e.messages.any { it.text.contains(normalizedQuery, ignoreCase = true) }
            }
            if (matched.isEmpty()) null else g.copy(entries = matched)
        }
    }
    val filteredSilentGroups = remember(silentGroups, normalizedQuery) {
        if (normalizedQuery.isEmpty()) silentGroups
        else silentGroups.mapNotNull { g ->
            val matched = g.entries.filter { e ->
                e.appName.contains(normalizedQuery, ignoreCase = true) ||
                    e.title.contains(normalizedQuery, ignoreCase = true) ||
                    e.text.contains(normalizedQuery, ignoreCase = true)
            }
            if (matched.isEmpty()) null else g.copy(entries = matched)
        }
    }
    val filteredHistory = remember(historyEntries, normalizedQuery) {
        if (normalizedQuery.isEmpty()) historyEntries
        else historyEntries.filter { h ->
            h.appName.contains(normalizedQuery, ignoreCase = true) ||
                h.title.contains(normalizedQuery, ignoreCase = true) ||
                h.bodyText.contains(normalizedQuery, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(insetModifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, localSheetOffsetY.roundToInt()) }
                .background(AkColors.Background.copy(alpha = panelBgAlpha))
                .imePadding()
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 6.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
        ) {
            // Title bar: "System log" (sweep down -> OS system panel; sweep up -> hide panel on top)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var dragY = 0f
                        var mode = 0
                        var cumTrackY = 0f
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragY = 0f
                                mode = 0
                                cumTrackY = 0f
                                tracker.resetTracking()
                            },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                dragY += dy
                                if (mode == 0) {
                                    when {
                                        dragY < -8f -> mode = -1
                                        dragY > 10f -> mode = 1
                                    }
                                }
                                when (mode) {
                                    -1 -> {
                                        cumTrackY += dy
                                        tracker.addPosition(change.uptimeMillis, Offset(0f, cumTrackY))
                                        handlePanelVerticalDrag(dy)
                                    }
                                    1 -> {
                                        sweepDownToSystemPx = dragY.coerceIn(0f, 160f)
                                        if (dragY > 72f) {
                                            dragY = -999f
                                            mode = 2
                                            sweepDownToSystemPx = 0f
                                            latestOnHapticPulse(false)
                                            latestOnOpenSystemPanel()
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                sweepDownToSystemPx = 0f
                                if (mode == -1) {
                                    val velY = tracker.calculateVelocity().y
                                    handlePanelVerticalRelease(velY)
                                }
                                mode = 0
                            },
                            onDragCancel = {
                                sweepDownToSystemPx = 0f
                                if (mode == -1) {
                                    handlePanelVerticalRelease(0f)
                                }
                                mode = 0
                            },
                        )
                    },
            ) {
                AkWindowTitleBar(
                    title = "System log",
                    statusTag = when {
                        isLockScreenMode -> "${summary.totalCount} SEALED"
                        listenerAccessEnabled -> "${summary.totalCount} ACTIVE"
                        else -> "ACCESS OFF"
                    },
                    active = true,
                    trailingActionIcon = Icons.Outlined.Close,
                    onTrailingAction = {
                        onHapticPulse(false)
                        onClose()
                    },
                )
            }

            if (sweepDownToSystemPx > 14f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, tokens.accentColor, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                        .background(AkColors.NavyTranslucent)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (sweepDownToSystemPx >= 80f) {
                            "RELEASE TO OPEN ANDROID SYSTEM PANEL"
                        } else {
                            "↓ SWEEP DOWN FOR SYSTEM PANEL"
                        },
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = tokens.accentColor,
                    )
                    LinearProgressIndicator(
                        progress = { (sweepDownToSystemPx / 90f).coerceIn(0f, 1f) },
                        color = tokens.accentColor,
                        trackColor = AkColors.Line,
                        modifier = Modifier.width(64.dp).height(3.dp),
                    )
                }
            }

            if (!isLandscape) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            var cumTrackY = 0f
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = {
                                    cumTrackY = 0f
                                    tracker.resetTracking()
                                },
                                onVerticalDrag = { change, dy ->
                                    cumTrackY += dy
                                    if (cumTrackY < 0f || dy < 0f) {
                                        change.consume()
                                        tracker.addPosition(change.uptimeMillis, Offset(0f, cumTrackY))
                                        handlePanelVerticalDrag(dy)
                                    }
                                },
                                onDragEnd = {
                                    if (cumTrackY < 0f) {
                                        handlePanelVerticalRelease(tracker.calculateVelocity().y)
                                    }
                                },
                                onDragCancel = {
                                    if (cumTrackY < 0f) {
                                        handlePanelVerticalRelease(0f)
                                    }
                                },
                            )
                        },
                ) {
                    RenderHeaderAndQuickActions()
                }
            }

        // Scrollable Unified Quick Settings + System Sliders + Media + Notification Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(sweepDownNestedScroll),
            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp),
        ) {
            if (isLandscape) {
                item(key = "landscape_header") {
                    RenderHeaderAndQuickActions()
                }
            }
            item(key = "qs_tiles") {
                QuickSettingsTileSection(
                    expanded = qsExpanded,
                    editMode = qsEditMode,
                    columns = safeColumns,
                    torchEnabled = torchEnabled,
                    controls = controlsSnapshot,
                    activeTileIds = activeQsTiles,
                    onTileTap = { id ->
                        onHapticPulse(false)
                        onQsTileTap(id)
                    },
                    onTileLongPress = { id ->
                        onHapticPulse(true)
                        onQsTileLongPress(id)
                    },
                    onMoveTile = { id, delta ->
                        onHapticPulse(false)
                        onMoveQsTile(id, delta)
                    },
                    onAddTile = { id ->
                        onHapticPulse(false)
                        onAddQsTile(id)
                    },
                    onRemoveTile = { id ->
                        onHapticPulse(false)
                        onRemoveQsTile(id)
                    },
                    onResetTiles = {
                        onHapticPulse(false)
                        onResetQsTiles()
                    },
                    onDoneEdit = {
                        onHapticPulse(false)
                        qsEditMode = false
                    },
                    onRequestOrOpenShizuku = {
                        onHapticPulse(false)
                        onRequestOrOpenShizuku()
                    },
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
                                    onHapticPulse(false)
                                    if (controlsSnapshot.canWriteSystemSettings) {
                                        onToggleAutoBrightness()
                                    } else {
                                        onGrantWriteSettings()
                                    }
                                },
                                onHeaderLongClick = {
                                    onHapticPulse(true)
                                    onBrightnessLongPress()
                                },
                                onValueChange = { next ->
                                    activity?.window?.let { win ->
                                        val params = win.attributes
                                        params.screenBrightness = next.coerceIn(0.02f, 1f)
                                        win.attributes = params
                                    }
                                    onBrightnessChange(next)
                                },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(0.15f to "15%", 0.50f to "50%", 1.0f to "100%").forEach { (frac, label) ->
                                    val selected = kotlin.math.abs(controlsSnapshot.brightnessFraction - frac) < 0.08f
                                    SmallHudBadge(
                                        label = "BR $label",
                                        active = selected,
                                        onClick = {
                                            onHapticPulse(false)
                                            onBrightnessChange(frac)
                                        },
                                    )
                                }
                            }

                            BarSliderRow(
                                label = "MEDIA VOL",
                                icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                value = controlsSnapshot.volumeFraction,
                                trailingTag = "${(controlsSnapshot.volumeFraction * 100).roundToInt()}%",
                                secondaryTag = if (audioMixerExpanded) "MIXER ▴" else "MIXER ▾",
                                secondaryActive = audioMixerExpanded,
                                onSecondaryTagClick = {
                                    onHapticPulse(false)
                                    audioMixerExpanded = !audioMixerExpanded
                                },
                                onHeaderLongClick = {
                                    onHapticPulse(true)
                                    onVolumeLongPress()
                                },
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
                                    onHeaderLongClick = {
                                        onHapticPulse(true)
                                        onVolumeLongPress()
                                    },
                                    onValueChange = onRingVolumeChange,
                                )
                                BarSliderRow(
                                    label = "NOTIFY VOL",
                                    icon = Icons.Outlined.Notifications,
                                    value = controlsSnapshot.notificationVolumeFraction,
                                    trailingTag = "${(controlsSnapshot.notificationVolumeFraction * 100).roundToInt()}%",
                                    onHeaderLongClick = {
                                        onHapticPulse(true)
                                        onVolumeLongPress()
                                    },
                                    onValueChange = onNotificationVolumeChange,
                                )
                                BarSliderRow(
                                    label = "ALARM VOL",
                                    icon = Icons.Outlined.Alarm,
                                    value = controlsSnapshot.alarmVolumeFraction,
                                    trailingTag = "${(controlsSnapshot.alarmVolumeFraction * 100).roundToInt()}%",
                                    onHeaderLongClick = {
                                        onHapticPulse(true)
                                        onVolumeLongPress()
                                    },
                                    onValueChange = onAlarmVolumeChange,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "media_strip") {
                MediaPlayerCard(
                    mediaState = mediaState,
                    onPrev = {
                        onHapticPulse(false)
                        onMediaPrev()
                    },
                    onPlayPause = {
                        onHapticPulse(false)
                        onMediaPlayPause()
                    },
                    onNext = {
                        onHapticPulse(false)
                        onMediaNext()
                    },
                    onSeekTo = { posMs ->
                        onHapticPulse(false)
                        onMediaSeekTo(posMs)
                    },
                    onOpenApp = {
                        onHapticPulse(false)
                        onMediaOpenApp()
                    },
                )
            }

            if (quickNoteOpen && !isLockScreenMode) {
                item(key = "shade_quick_note") {
                    AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true, contentPadding = 8.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "QUICK SCRATCHPAD NOTE",
                                    style = styles.consoleCaption,
                                    color = tokens.accentColor,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallHudBadge(
                                        label = "SAVE",
                                        active = true,
                                        onClick = {
                                            onHapticPulse(false)
                                            onSaveQuickNote(noteDraft)
                                        },
                                    )
                                    SmallHudBadge(
                                        label = "CLOSE",
                                        active = false,
                                        onClick = { quickNoteOpen = false },
                                    )
                                }
                            }
                            AkSearchBox(
                                query = noteDraft,
                                onQueryChange = { noteDraft = it },
                                placeholder = "JOT QUICK NOTE / COMMAND / NUMBER...",
                            )
                        }
                    }
                }
            }

            if (pinnedAppsOpen && !isLockScreenMode && pinnedApps.isNotEmpty()) {
                item(key = "shade_pinned_apps") {
                    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 8.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "PINNED APPS (${pinnedApps.size})",
                                style = styles.consoleCaption.copy(fontSize = 9.sp),
                                color = tokens.accentColor,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                pinnedApps.forEach { app ->
                                    SmallHudBadge(
                                        label = app.label,
                                        active = false,
                                        icon = Icons.Outlined.Apps,
                                        onClick = {
                                            onHapticPulse(false)
                                            onLaunchPinnedApp(app.packageName)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (panelActionBarPosition == PanelActionBarPosition.MIDDLE) {
                item(key = "middle_action_bar") {
                    RenderActionBarBlock()
                }
            }

            if (searchNotifsOpen) {
                item(key = "notif_search_box") {
                    AkSearchBox(
                        query = notifSearchQuery,
                        onQueryChange = { notifSearchQuery = it },
                        placeholder = "FILTER NOTIFICATIONS OR HISTORY...",
                    )
                }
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

            if (isLockScreenMode) {
                item(key = "lockscreen_privacy_banner") {
                    AkFramedPanel(
                        modifier = Modifier.fillMaxWidth(),
                        isLockedOrRisky = true,
                        contentPadding = 10.dp,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Lock screen privacy",
                                tint = AkColors.Red,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "LOCK SCREEN // ${summary.totalCount} NOTIFICATIONS HIDDEN. UNLOCK DEVICE TO READ OR REPLY.",
                                style = styles.consoleCaption,
                                color = AkColors.Text,
                            )
                        }
                    }
                }
            } else if (filterTab == NotificationFilterTab.HISTORY) {
                if (filteredHistory.isEmpty()) {
                    item(key = "empty_history") {
                        AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (normalizedQuery.isNotEmpty()) {
                                        "NO HISTORY MATCHES '$normalizedQuery'"
                                    } else {
                                        "NO LOCAL NOTIFICATION HISTORY RECORDED YET"
                                    },
                                    style = styles.consoleLine,
                                    color = AkColors.TextMuted,
                                )
                            }
                        }
                    }
                } else {
                    items(filteredHistory, key = { it.historyKey }) { item ->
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
            } else if (filteredGroups.isEmpty() && filteredSilentGroups.isEmpty()) {
                item(key = "empty_notifications") {
                    AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (normalizedQuery.isNotEmpty()) {
                                    "NO NOTIFICATIONS MATCH '$normalizedQuery'"
                                } else when (filterTab) {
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
                items(filteredGroups, key = { "pri_${it.packageName}" }) { group ->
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
                if (filterTab == NotificationFilterTab.ALL && filteredSilentGroups.isNotEmpty()) {
                    item(key = "silent_section_header") {
                        val silentCount = filteredSilentGroups.sumOf { it.entries.size }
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
                        items(filteredSilentGroups, key = { "sil_${it.packageName}" }) { group ->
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

        if (panelActionBarPosition == PanelActionBarPosition.BOTTOM) {
            RenderActionBarBlock()
        }

        // Swipe-up handle to close System log smoothly following finger & quick upward fling
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(onDragShadeVertical, onReleaseShadeVertical) {
                    var dragY = 0f
                    val tracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragY = 0f
                            tracker.resetTracking()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            dragY += dragAmount
                            tracker.addPosition(change.uptimeMillis, Offset(0f, dragY))
                            handlePanelVerticalDrag(dragAmount)
                        },
                        onDragEnd = {
                            val velY = tracker.calculateVelocity().y
                            handlePanelVerticalRelease(velY)
                        },
                        onDragCancel = {
                            handlePanelVerticalRelease(0f)
                        },
                    )
                }
                .clickable(onClick = onClose)
                .padding(vertical = if (isLandscape) 6.dp else 9.dp),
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
    columns: Int,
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
    val tokens = LocalAkHudTokens.current
    val safeCols = columns.coerceIn(3, 5)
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
                        text = "CUSTOMIZE QS (${uiTiles.size}/${QsTileId.entries.size}) // ${safeCols}C",
                        style = styles.consoleCaption,
                        color = tokens.accentColor,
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
                    uiTiles.take(safeCols).forEach { tile ->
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
                    repeat((safeCols - uiTiles.take(safeCols).size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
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

            uiTiles.chunked(safeCols).forEach { rowTiles ->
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
                    repeat(safeCols - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShadeHudHeaderDeck(
    telemetry: DeviceTelemetry,
    controls: SystemControlsSnapshot,
    showSeconds: Boolean,
    accentColor: Color,
    glowEnabled: Boolean,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    onBatteryClick: () -> Unit,
    onNetworkClick: () -> Unit,
    onNetworkLongPress: () -> Unit,
    onSettingsClick: () -> Unit,
    onSettingsLongPress: () -> Unit,
    onPowerClick: () -> Unit,
    onPowerLongPress: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val clockStr = remember(telemetry.hour, telemetry.minute, telemetry.second, showSeconds) {
        if (showSeconds) {
            String.format(Locale.US, "%02d:%02d:%02d", telemetry.hour, telemetry.minute, telemetry.second)
        } else {
            String.format(Locale.US, "%02d:%02d", telemetry.hour, telemetry.minute)
        }
    }
    val dateTop = "${telemetry.dayOfWeekShort} ${telemetry.dayOfMonth}"
    val dateBottom = telemetry.monthShort
    val netConnected = telemetry.networkLabel != "OFFLINE" && telemetry.networkLabel != "UNAVAILABLE"
    val netLabel = when (telemetry.networkLabel) {
        "CELLULAR" -> "DATA"
        "UNAVAILABLE" -> "OFF"
        else -> telemetry.networkLabel
    }
    val lowBattery = telemetry.batteryPercent <= 15 && !telemetry.isCharging

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Clock tile
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = false,
            modifier = Modifier
                .weight(1.18f)
                .height(44.dp),
            onClick = onClockClick,
        ) { highlighted ->
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = "Clock",
                tint = if (highlighted) accentColor else AkColors.SoftCyan,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = clockStr,
                style = styles.menuItem.copy(
                    fontSize = if (showSeconds) 13.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (highlighted) accentColor else AkColors.Text,
                maxLines = 1,
            )
        }

        // Date tile
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = false,
            modifier = Modifier
                .weight(0.95f)
                .height(44.dp),
            onClick = onDateClick,
        ) { highlighted ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = "Date",
                    tint = if (highlighted) accentColor else AkColors.SoftCyan,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = dateTop,
                    style = styles.consoleCaption.copy(fontSize = 10.sp),
                    color = if (highlighted) accentColor else AkColors.Text,
                    maxLines = 1,
                )
            }
            Text(
                text = dateBottom,
                style = styles.consoleCaption.copy(fontSize = 9.sp),
                color = AkColors.SoftCyan,
                maxLines = 1,
            )
        }

        // Battery tile (circle mini gauge / % + temperature)
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = telemetry.isCharging,
            risky = lowBattery,
            modifier = Modifier
                .weight(0.84f)
                .height(44.dp),
            onClick = onBatteryClick,
        ) { highlighted ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CombinedBatteryWifiCircleGauge(
                    percent = telemetry.batteryPercent,
                    isCharging = telemetry.isCharging,
                    wifiConnected = telemetry.wifiConnected,
                    wifiSignalLevel = telemetry.wifiSignalLevel,
                    accentColor = accentColor,
                    gaugeSizeDp = 28.dp,
                )
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = if (telemetry.isCharging) "CHG" else "BAT",
                        style = styles.consoleCaption.copy(fontSize = 7.sp, lineHeight = 8.sp),
                        color = if (lowBattery) AkColors.Red else if (highlighted) accentColor else AkColors.SoftCyan,
                        maxLines = 1,
                    )
                    Text(
                        text = if (telemetry.batteryTempC > 0f) {
                            "${telemetry.batteryTempC.roundToInt()}°C"
                        } else {
                            "${telemetry.batteryPercent}%"
                        },
                        style = styles.consoleCaption.copy(fontSize = 8.sp, lineHeight = 9.sp),
                        color = if (lowBattery) AkColors.Red else AkColors.Text,
                        maxLines = 1,
                    )
                }
            }
        }

        // Network tile (Dual-SIM 1-col + Wi-Fi arcs + live throughput)
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = netConnected && controls.wifiEnabled || (netConnected && !controls.airplaneModeEnabled),
            risky = controls.airplaneModeEnabled,
            modifier = Modifier
                .weight(1.02f)
                .height(44.dp),
            onClick = onNetworkClick,
            onLongClick = onNetworkLongPress,
        ) { highlighted ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DualSimColumnMeter(
                        simSlots = telemetry.simSlots,
                        accentColor = accentColor,
                    )
                    WifiSignalGlyph(
                        wifiConnected = telemetry.wifiConnected,
                        signalLevel = telemetry.wifiSignalLevel,
                        accentColor = accentColor,
                    )
                }
                val speedText = when {
                    controls.airplaneModeEnabled -> "AIRPLANE"
                    telemetry.rxBytesPerSec >= 1024L -> "↓${TrafficSpeedFormatter.formatRate(telemetry.rxBytesPerSec)}"
                    else -> netLabel
                }
                Text(
                    text = speedText,
                    style = styles.consoleCaption.copy(fontSize = 7.5.sp, lineHeight = 8.sp),
                    color = if (controls.airplaneModeEnabled) AkColors.Red else if (highlighted) accentColor else AkColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Settings button
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = false,
            modifier = Modifier.size(width = 36.dp, height = 44.dp),
            onClick = onSettingsClick,
            onLongClick = onSettingsLongPress,
        ) { highlighted ->
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Settings",
                tint = if (highlighted) accentColor else AkColors.Text,
                modifier = Modifier.size(18.dp),
            )
        }

        // Power button (red risky action accent)
        HeaderStatusTile(
            accentColor = accentColor,
            glowEnabled = glowEnabled,
            active = false,
            risky = true,
            modifier = Modifier.size(width = 36.dp, height = 44.dp),
            onClick = onPowerClick,
            onLongClick = onPowerLongPress,
        ) { _ ->
            Icon(
                imageVector = Icons.Outlined.PowerSettingsNew,
                contentDescription = "Power menu",
                tint = AkColors.Red,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderStatusTile(
    accentColor: Color,
    glowEnabled: Boolean,
    active: Boolean,
    risky: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable (highlighted: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = NotchedCornerShape(topStartCut = 6.dp, bottomEndCut = 6.dp)
    val borderTint = when {
        risky -> AkColors.Red
        highlighted -> accentColor
        else -> AkColors.Line
    }
    Column(
        modifier = modifier
            .akActiveGlow(
                active = (highlighted || risky) && glowEnabled,
                color = if (risky) AkColors.Red else accentColor,
                cornerCut = 6.dp,
            )
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(0.9.dp, borderTint, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        content(highlighted)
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
    val tokens = LocalAkHudTokens.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = NotchedCornerShape(topStartCut = 7.dp, bottomEndCut = 7.dp)
    val accentColor = if (risky) AkColors.Red else tokens.accentColor

    Box(
        modifier = modifier
            .akActiveGlow(
                active = highlighted && tokens.glowEnabled,
                color = accentColor,
                cornerCut = 7.dp,
            )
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
private fun MediaPlayerCard(
    mediaState: MediaControlState,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenApp: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val accent = tokens.accentColor
    val artShape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    AkFramedPanel(
        modifier = Modifier.fillMaxWidth(),
        active = mediaState.isPlaying,
        contentPadding = 10.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Notched Album Art Box
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .akActiveGlow(
                            active = mediaState.isPlaying && tokens.glowEnabled,
                            color = accent,
                            cornerCut = 8.dp,
                        )
                        .clip(artShape)
                        .background(
                            if (mediaState.isPlaying) AkColors.NavyTranslucent else AkColors.Panel,
                            artShape,
                        )
                        .border(
                            1.dp,
                            if (mediaState.isPlaying) accent else AkColors.Line,
                            artShape,
                        )
                        .clickable(onClick = onOpenApp),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = mediaState.albumArt
                    if (art != null && !art.isRecycled) {
                        Image(
                            bitmap = art.asImageBitmap(),
                            contentDescription = mediaState.title ?: "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(artShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = "Media art",
                            tint = if (mediaState.isPlaying) accent else AkColors.SoftCyan,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                // Track Title, Artist / Album, and Session Source Tag
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenApp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val sourceLabel = when {
                        !mediaState.appLabel.isNullOrBlank() && mediaState.isPlaying ->
                            "${mediaState.appLabel.uppercase(Locale.US)} // PLAYING"
                        !mediaState.appLabel.isNullOrBlank() ->
                            mediaState.appLabel.uppercase(Locale.US)
                        mediaState.isPlaying -> "ACTIVE AUDIO"
                        else -> "MEDIA DECK"
                    }
                    Text(
                        text = sourceLabel,
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = if (mediaState.isPlaying) accent else AkColors.SoftCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = mediaState.title?.takeIf { it.isNotBlank() } ?: "NO ACTIVE MEDIA",
                        style = styles.menuItem.copy(fontSize = 14.sp),
                        color = AkColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when {
                        !mediaState.artist.isNullOrBlank() && !mediaState.album.isNullOrBlank() ->
                            "${mediaState.artist} — ${mediaState.album}"
                        !mediaState.artist.isNullOrBlank() -> mediaState.artist
                        !mediaState.hasSessionAccess -> "GRANT NOTIFICATION ACCESS FOR TRACK META"
                        mediaState.isPlaying -> "PLAYING"
                        else -> "MEDIA TRANSPORT READY"
                    }
                    Text(
                        text = subtitle,
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = AkColors.SoftCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Track Controls
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MediaIconButton(
                        icon = Icons.Outlined.SkipPrevious,
                        desc = "Previous",
                        active = false,
                        accentColor = accent,
                        glowEnabled = tokens.glowEnabled,
                        onClick = onPrev,
                    )
                    MediaIconButton(
                        icon = if (mediaState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        desc = "Play or Pause",
                        active = mediaState.isPlaying,
                        accentColor = accent,
                        glowEnabled = tokens.glowEnabled,
                        onClick = onPlayPause,
                    )
                    MediaIconButton(
                        icon = Icons.Outlined.SkipNext,
                        desc = "Next",
                        active = false,
                        accentColor = accent,
                        glowEnabled = tokens.glowEnabled,
                        onClick = onNext,
                    )
                }
            }

            // Segmented Seek Bar + Elapsed / Duration Timestamps
            if (mediaState.durationMs > 0L) {
                MediaSeekBarRow(
                    durationMs = mediaState.durationMs,
                    basePositionMs = mediaState.positionMs,
                    playbackSpeed = mediaState.playbackSpeed,
                    lastUpdateElapsedMs = mediaState.lastPositionUpdateElapsedMs,
                    isPlaying = mediaState.isPlaying,
                    accentColor = accent,
                    onSeekTo = onSeekTo,
                )
            }
        }
    }
}

@Composable
private fun MediaSeekBarRow(
    durationMs: Long,
    basePositionMs: Long,
    playbackSpeed: Float,
    lastUpdateElapsedMs: Long,
    isPlaying: Boolean,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, basePositionMs, lastUpdateElapsedMs, durationMs, isScrubbing) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        while (isPlaying && !isScrubbing && isActive && durationMs > 0L) {
            delay(500L)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val displayedPosMs = if (isScrubbing) {
        MediaPlaybackMath.targetPositionMs(scrubFraction, durationMs)
    } else {
        MediaPlaybackMath.computeLivePositionMs(
            basePositionMs = basePositionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            lastUpdateElapsedMs = lastUpdateElapsedMs,
            nowElapsedMs = nowElapsedMs,
        )
    }
    val fraction = if (isScrubbing) {
        scrubFraction.coerceIn(0f, 1f)
    } else {
        MediaPlaybackMath.computeFraction(displayedPosMs, durationMs)
    }

    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = MediaPlaybackMath.formatDurationMs(displayedPosMs),
                style = styles.consoleCaption.copy(fontSize = 9.sp),
                color = if (isScrubbing || isPlaying) accentColor else AkColors.Text,
            )
            Text(
                text = MediaPlaybackMath.formatDurationMs(durationMs),
                style = styles.consoleCaption.copy(fontSize = 9.sp),
                color = AkColors.SoftCyan,
            )
        }

        var widthPx by remember { mutableFloatStateOf(1f) }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                        latestOnSeekTo(MediaPlaybackMath.targetPositionMs(frac, latestDurationMs))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            widthPx = size.width.toFloat().coerceAtLeast(1f)
                            isScrubbing = true
                            scrubFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            widthPx = size.width.toFloat().coerceAtLeast(1f)
                            scrubFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val target = MediaPlaybackMath.targetPositionMs(scrubFraction, latestDurationMs)
                            isScrubbing = false
                            latestOnSeekTo(target)
                        },
                        onDragCancel = {
                            isScrubbing = false
                        },
                    )
                },
        ) {
            val segments = 20
            val gap = 2.5.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val filledCount = (fraction * segments).roundToInt()

            for (i in 0 until segments) {
                val x = i * (segW + gap)
                val filled = i < filledCount
                drawRoundRect(
                    color = if (filled) accentColor else AkColors.Panel,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segW, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(1.dp.toPx()),
                )
                drawRoundRect(
                    color = if (filled) accentColor else AkColors.Line,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segW, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(1.dp.toPx()),
                    style = Stroke(width = 0.7.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun MediaIconButton(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    accentColor: Color,
    glowEnabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp)
    Box(
        modifier = Modifier
            .size(30.dp)
            .akActiveGlow(active = highlighted && glowEnabled, color = accentColor, cornerCut = 4.dp)
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else AkColors.Panel, shape)
            .border(0.9.dp, if (highlighted) accentColor else AkColors.Line, shape)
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
            tint = if (highlighted) accentColor else AkColors.Text,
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
    val tokens = LocalAkHudTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val accent = when {
        isRisky -> AkColors.Red
        highlighted -> tokens.accentColor
        else -> AkColors.Line
    }
    val textColor = when {
        isRisky -> AkColors.Red
        highlighted -> tokens.accentColor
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
    val tokens = LocalAkHudTokens.current
    val accent = tokens.accentColor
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
                    tint = accent,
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
                        color = if (secondaryActive) accent else AkColors.SoftCyan,
                        modifier = Modifier
                            .background(if (secondaryActive) AkColors.NavyTranslucent else AkColors.Panel)
                            .border(0.8.dp, if (secondaryActive) accent else AkColors.Line)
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
                    color = if (filled) accent else AkColors.Panel,
                    topLeft = Offset(x, 2.dp.toPx()),
                    size = Size(segW, size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
                drawRoundRect(
                    color = if (filled) accent else AkColors.Line,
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

@Composable
private fun PanelActionBarCustomizer(
    activeActions: List<PanelActionId>,
    position: PanelActionBarPosition,
    onMove: (PanelActionId, Int) -> Unit,
    onAdd: (PanelActionId) -> Unit,
    onRemove: (PanelActionId) -> Unit,
    onReset: () -> Unit,
    onSelectPosition: (PanelActionBarPosition) -> Unit,
    onClose: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val available = PanelActionSpecRegistry.availableToAdd(activeActions)

    AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true, contentPadding = 8.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ACTION BAR & POSITION (${position.label.uppercase(Locale.US)})",
                    style = styles.consoleCaption,
                    color = tokens.accentColor,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallHudBadge(
                        label = "RESET",
                        active = false,
                        icon = Icons.Outlined.Refresh,
                        onClick = onReset,
                    )
                    SmallHudBadge(
                        label = "DONE",
                        active = true,
                        onClick = onClose,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "POS:",
                    style = styles.consoleCaption.copy(fontSize = 9.sp),
                    color = AkColors.SoftCyan,
                )
                PanelActionBarPosition.entries.forEach { pos ->
                    SmallHudBadge(
                        label = pos.label.uppercase(Locale.US),
                        active = pos == position,
                        onClick = { onSelectPosition(pos) },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activeActions.forEachIndexed { idx, action ->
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
                            text = "${idx + 1}. ${action.label}",
                            style = styles.consoleCaption,
                            color = AkColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (idx > 0) {
                                SmallHudBadge(
                                    label = "UP",
                                    active = false,
                                    icon = Icons.Outlined.KeyboardArrowUp,
                                    onClick = { onMove(action, -1) },
                                )
                            }
                            if (idx < activeActions.lastIndex) {
                                SmallHudBadge(
                                    label = "DN",
                                    active = false,
                                    icon = Icons.Outlined.KeyboardArrowDown,
                                    onClick = { onMove(action, 1) },
                                )
                            }
                            SmallHudBadge(
                                label = "RM",
                                active = false,
                                isRisky = true,
                                icon = Icons.Outlined.DeleteOutline,
                                onClick = { onRemove(action) },
                            )
                        }
                    }
                }
            }

            if (available.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ADD:",
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.SoftCyan,
                    )
                    available.forEach { addId ->
                        SmallHudBadge(
                            label = "+ ${addId.label}",
                            active = false,
                            icon = Icons.Outlined.Add,
                            onClick = { onAdd(addId) },
                        )
                    }
                }
            }
        }
    }
}
