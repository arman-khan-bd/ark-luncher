package com.ak.launcher.feature.notifications

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pull-down notification & quick control panel titled "System log".
 */
@Composable
fun NotificationPanelSheet(
    listenerAccessEnabled: Boolean,
    groups: List<AppNotificationGroup>,
    torchEnabled: Boolean,
    controlsSnapshot: SystemControlsSnapshot,
    showSliders: Boolean = true,
    onClose: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleRotation: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onGrantWriteSettings: () -> Unit,
    onVolumeChange: (Float) -> Unit,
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
    val totalCount = groups.sumOf { it.entries.size }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.94f))
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Title bar: "System log"
        AkWindowTitleBar(
            title = "System log",
            statusTag = if (listenerAccessEnabled) "$totalCount ACTIVE" else "ACCESS OFF",
            active = true,
            trailingActionIcon = Icons.Outlined.Close,
            onTrailingAction = onClose,
        )

        // Quick Control Tiles: Torch, DND, Rotation, Wi-Fi, Bluetooth
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PanelControlTile(
                label = "Torch",
                icon = Icons.Outlined.FlashlightOn,
                active = torchEnabled,
                onClick = onToggleTorch,
                modifier = Modifier.weight(1f),
            )
            PanelControlTile(
                label = "DND",
                icon = Icons.Outlined.DoNotDisturbOn,
                active = controlsSnapshot.dndEnabled,
                onClick = onToggleDnd,
                modifier = Modifier.weight(1f),
            )
            PanelControlTile(
                label = "Rotate",
                icon = Icons.Outlined.ScreenRotation,
                active = controlsSnapshot.autoRotateEnabled,
                onClick = onToggleRotation,
                modifier = Modifier.weight(1f),
            )
            PanelControlTile(
                label = "Wi-Fi",
                icon = Icons.Outlined.Wifi,
                active = false,
                onClick = onOpenWifi,
                modifier = Modifier.weight(1f),
            )
            PanelControlTile(
                label = "BT",
                icon = Icons.Outlined.Bluetooth,
                active = false,
                onClick = onOpenBluetooth,
                modifier = Modifier.weight(1f),
            )
        }

        // Bar-style Brightness & Volume Sliders
        if (showSliders) {
            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 10.dp,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BarSliderRow(
                        label = "BRIGHTNESS",
                        icon = Icons.Outlined.Brightness6,
                        value = controlsSnapshot.brightnessFraction,
                        trailingTag = if (controlsSnapshot.canWriteSystemSettings) {
                            "${(controlsSnapshot.brightnessFraction * 100).roundToInt()}%"
                        } else {
                            "LOCAL // SYS"
                        },
                        onTrailingTagClick = if (controlsSnapshot.canWriteSystemSettings) null else onGrantWriteSettings,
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
                        label = "VOLUME",
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        value = controlsSnapshot.volumeFraction,
                        trailingTag = "${(controlsSnapshot.volumeFraction * 100).roundToInt()}%",
                        onTrailingTagClick = null,
                        onValueChange = onVolumeChange,
                    )
                }
            }
        }

        // Header row for grouped notifications + Clear All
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
            if (listenerAccessEnabled && totalCount > 0) {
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

        // Notifications list or optional permission card
        if (!listenerAccessEnabled) {
            AkFramedPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Notification listener access is optional and currently off.",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AkCommandRow(
                        command = "Enable Notification Access in Android Settings",
                        metaTag = "OPTIONAL",
                        leadingIcon = Icons.Outlined.Notifications,
                        active = true,
                        onClick = onOpenListenerSettings,
                    )
                }
            }
        } else if (groups.isEmpty()) {
            AkFramedPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "NO ACTIVE SYSTEM NOTIFICATIONS",
                        style = styles.consoleLine,
                        color = AkColors.TextMuted,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(groups, key = { it.packageName }) { group ->
                    AppNotificationGroupCard(
                        group = group,
                        timeFormatter = timeFormatter,
                        onOpenEntry = onOpenNotification,
                        onDismiss = onDismissNotification,
                        onReply = onInlineReply,
                    )
                }
            }
        }

        // Swipe-up handle to close System log
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var dragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragY += dragAmount
                            if (dragY < -55f) onClose()
                        },
                    )
                }
                .clickable(onClick = onClose)
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(3.dp)
                    .background(AkColors.Line),
            )
        }
    }
}

@Composable
private fun PanelControlTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 7.dp, bottomEndCut = 7.dp)

    Column(
        modifier = modifier
            .akActiveGlow(active = active, color = AkColors.Cyan, cornerCut = 7.dp)
            .clip(shape)
            .background(if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(1.dp, if (active) AkColors.Cyan else AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) AkColors.Cyan else AkColors.SoftCyan,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = styles.consoleCaption.copy(fontSize = 10.sp),
            color = if (active) AkColors.Cyan else AkColors.Text,
            maxLines = 1,
        )
    }
}

@Composable
private fun BarSliderRow(
    label: String,
    icon: ImageVector,
    value: Float,
    trailingTag: String,
    onTrailingTagClick: (() -> Unit)?,
    onValueChange: (Float) -> Unit,
) {
    val styles = LocalAkTextStyles.current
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
            Text(
                text = trailingTag,
                style = styles.consoleCaption,
                color = if (onTrailingTagClick != null) AkColors.Cyan else AkColors.Text,
                modifier = if (onTrailingTagClick != null) {
                    Modifier
                        .border(0.8.dp, AkColors.Cyan)
                        .clickable(onClick = onTrailingTagClick)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                } else {
                    Modifier
                },
            )
        }

        // Interactive bar-style segmented slider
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
) {
    val styles = LocalAkTextStyles.current

    AkFramedPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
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
                        text = group.appName.uppercase(Locale.US),
                        style = styles.menuItem,
                        color = AkColors.Cyan,
                    )
                }

                Text(
                    text = timeFormatter.format(Date(group.latestPostTimeMs)),
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                )
            }

            HorizontalDivider(thickness = 0.75.dp, color = AkColors.LineSubtle)

            group.entries.forEach { entry ->
                NotificationEntryRow(
                    entry = entry,
                    timeText = timeFormatter.format(Date(entry.postTimeMs)),
                    onOpen = { onOpenEntry(entry) },
                    onDismiss = { onDismiss(entry.key) },
                    onReply = { text -> onReply(entry, text) },
                )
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
) {
    val styles = LocalAkTextStyles.current
    var dragOffsetX by remember(entry.key) { mutableFloatStateOf(0f) }
    var replying by remember(entry.key) { mutableStateOf(false) }
    var replyDraft by remember(entry.key) { mutableStateOf("") }

    val shape = NotchedCornerShape(topStartCut = 6.dp, bottomEndCut = 6.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(0.8.dp, AkColors.Line, shape)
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
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.title,
                style = styles.menuItem.copy(fontSize = 14.sp),
                color = AkColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = timeText,
                style = styles.consoleCaption.copy(fontSize = 10.sp),
                color = AkColors.SoftCyan,
            )
        }

        if (entry.text.isNotEmpty()) {
            Text(
                text = entry.text,
                style = styles.consoleLine.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = AkColors.SoftCyan,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entry.replyAction != null) {
                Row(
                    modifier = Modifier
                        .border(0.8.dp, AkColors.Cyan)
                        .clickable { replying = !replying }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Reply,
                        contentDescription = "Reply",
                        tint = AkColors.Cyan,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = entry.replyAction.label.uppercase(Locale.US),
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.Cyan,
                    )
                }
            }
        }

        if (replying && entry.replyAction != null) {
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
