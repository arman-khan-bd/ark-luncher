package com.ak.launcher.feature.widgets

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Height
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ak.launcher.core.database.entity.HomeWidgetEntity
import com.ak.launcher.core.database.entity.HomeWidgetKind
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.components.AkAnimatedDotWave
import com.ak.launcher.core.designsystem.components.AkBarMeter
import com.ak.launcher.core.designsystem.components.AkBarOrientation
import com.ak.launcher.core.designsystem.components.AkDashedRing
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkRingGauge
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.feature.widgets.data.AppUsageFormatter
import com.ak.launcher.feature.widgets.data.AppUsageUiState
import com.ak.launcher.feature.widgets.data.AppWidgetHostManager
import com.ak.launcher.feature.widgets.data.CalendarUiState
import com.ak.launcher.feature.widgets.data.MediaControlState
import com.ak.launcher.feature.widgets.data.WeatherUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResizableWidgetCard(
    widget: HomeWidgetEntity,
    telemetry: DeviceTelemetry,
    appUsage: AppUsageUiState,
    weather: WeatherUiState,
    calendar: CalendarUiState,
    media: MediaControlState,
    quickNoteText: String,
    animationsActive: Boolean,
    editMode: Boolean,
    appWidgetHostManager: AppWidgetHostManager,
    onLongPress: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleColSpan: () -> Unit,
    onCycleHeight: () -> Unit,
    onRemove: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onRefreshWeather: () -> Unit,
    onRequestLocationForWeather: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenMediaListenerSettings: () -> Unit,
    onEditQuickNote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current

    AkFramedPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(widget.heightDp.dp)
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress,
            ),
        active = editMode,
        contentPadding = 10.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = widget.label.uppercase(Locale.US),
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                if (editMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        WidgetControlIcon(Icons.Outlined.KeyboardArrowUp, "Move up", onClick = onMoveUp)
                        WidgetControlIcon(Icons.Outlined.KeyboardArrowDown, "Move down", onClick = onMoveDown)
                        WidgetControlIcon(Icons.Outlined.AspectRatio, "Toggle width", onClick = onToggleColSpan)
                        WidgetControlIcon(Icons.Outlined.Height, "Resize height", onClick = onCycleHeight)
                        WidgetControlIcon(Icons.Outlined.DeleteOutline, "Remove", isRisky = true, onClick = onRemove)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (widget.kind == HomeWidgetKind.APP_WIDGET && widget.appWidgetId != null) {
                    HostedAppWidgetContent(
                        appWidgetId = widget.appWidgetId,
                        heightDp = (widget.heightDp - 36).coerceAtLeast(64),
                        appWidgetHostManager = appWidgetHostManager,
                    )
                } else {
                    when (BuiltinWidgetType.fromName(widget.builtinType)) {
                        BuiltinWidgetType.HUD_CLOCK -> HudClockWidgetBody(telemetry)
                        BuiltinWidgetType.DATE_RING -> DateRingWidgetBody(telemetry)
                        BuiltinWidgetType.BATTERY -> BatteryWidgetBody(telemetry, animationsActive)
                        BuiltinWidgetType.STORAGE -> StorageWidgetBody(telemetry)
                        BuiltinWidgetType.MEMORY -> MemoryWidgetBody(telemetry)
                        BuiltinWidgetType.APP_USAGE -> AppUsageWidgetBody(appUsage, onOpenUsageSettings)
                        BuiltinWidgetType.WEATHER -> WeatherWidgetBody(
                            weather = weather,
                            onRefresh = onRefreshWeather,
                            onUseGps = onRequestLocationForWeather,
                            onSetCity = onOpenCityPicker,
                        )
                        BuiltinWidgetType.CALENDAR -> CalendarWidgetBody(
                            calendar = calendar,
                            onGrant = onRequestCalendarPermission,
                        )
                        BuiltinWidgetType.MUSIC -> MusicWidgetBody(
                            media = media,
                            onPlayPause = onMediaPlayPause,
                            onPrev = onMediaPrev,
                            onNext = onMediaNext,
                            onEnableSession = onOpenMediaListenerSettings,
                        )
                        BuiltinWidgetType.QUICK_NOTES -> QuickNotesWidgetBody(
                            text = quickNoteText,
                            onEdit = onEditQuickNote,
                        )
                        null -> Text("UNKNOWN WIDGET", style = styles.consoleCaption, color = AkColors.Red)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetControlIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    isRisky: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .border(
                width = 0.8.dp,
                color = if (isRisky) AkColors.Red else AkColors.Line,
                shape = NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (isRisky) AkColors.Red else AkColors.Cyan,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun HostedAppWidgetContent(
    appWidgetId: Int,
    heightDp: Int,
    appWidgetHostManager: AppWidgetHostManager,
) {
    val styles = LocalAkTextStyles.current
    val hostView = remember(appWidgetId) { appWidgetHostManager.createHostView(appWidgetId) }

    if (hostView == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("WIDGET PROVIDER UNAVAILABLE", style = styles.consoleCaption, color = AkColors.Red)
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(80)
        AndroidView(
            factory = {
                appWidgetHostManager.updateWidgetSize(hostView, widthDp, heightDp)
                hostView
            },
            update = { view ->
                appWidgetHostManager.updateWidgetSize(view, widthDp, heightDp)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun HudClockWidgetBody(telemetry: DeviceTelemetry) {
    val styles = LocalAkTextStyles.current
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AkRingGauge(
            progress = telemetry.second / 60f,
            label = String.format(Locale.US, ":%02d", telemetry.second),
            valueText = String.format(Locale.US, "%02d:%02d", telemetry.hour, telemetry.minute),
            size = 86.dp,
            active = true,
        )
    }
}

@Composable
private fun DateRingWidgetBody(telemetry: DeviceTelemetry) {
    val styles = LocalAkTextStyles.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AkDashedRing(
            progress = telemetry.dateProgress,
            size = 82.dp,
            segments = 20,
            active = true,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = telemetry.dayOfMonth.toString(),
                    style = styles.hudNumberMedium,
                    color = AkColors.Text,
                )
                Text(
                    text = telemetry.monthShort,
                    style = styles.consoleCaption,
                    color = AkColors.Cyan,
                )
            }
        }
    }
}

@Composable
private fun BatteryWidgetBody(telemetry: DeviceTelemetry, animationsActive: Boolean) {
    val styles = LocalAkTextStyles.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${telemetry.batteryPercent}%",
                style = styles.hudNumberMedium,
                color = if (telemetry.batteryPercent <= 15 && !telemetry.isCharging) AkColors.Red else AkColors.Text,
            )
            Text(
                text = if (telemetry.isCharging) "CHARGING" else "DISCHARGING",
                style = styles.consoleCaption,
                color = AkColors.Cyan,
            )
        }
        AkAnimatedDotWave(
            height = 36.dp,
            columns = 20,
            strands = 3,
            active = animationsActive,
        )
    }
}

@Composable
private fun StorageWidgetBody(telemetry: DeviceTelemetry) {
    val styles = LocalAkTextStyles.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        AkBarMeter(
            values = listOf(telemetry.storageUsedFraction),
            label = "USED",
            valueText = "${telemetry.storageUsedPercent}%",
            orientation = AkBarOrientation.HORIZONTAL,
            segments = 10,
            isRisky = telemetry.storageUsedPercent >= 92,
        )
        Text(
            text = "${telemetry.storageFreeGb} GB FREE",
            style = styles.consoleCaption,
            color = AkColors.SoftCyan,
        )
    }
}

@Composable
private fun MemoryWidgetBody(telemetry: DeviceTelemetry) {
    val styles = LocalAkTextStyles.current
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${telemetry.memoryUsedPercent}%",
                style = styles.hudNumberMedium,
                color = AkColors.Text,
            )
            Text(
                text = "SYSTEM RAM",
                style = styles.consoleCaption,
                color = AkColors.SoftCyan,
            )
        }
        AkBarMeter(
            values = telemetry.memoryBars,
            orientation = AkBarOrientation.VERTICAL,
            active = true,
            height = 68.dp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AppUsageWidgetBody(
    usage: AppUsageUiState,
    onEnableAccess: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    when (usage) {
        is AppUsageUiState.AccessRequired -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "USAGE ACCESS OPTIONAL",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    if (usage.localLaunchCounts.isNotEmpty()) {
                        Text(
                            text = "LOCAL: " + usage.localLaunchCounts.take(2)
                                .joinToString(", ") { "${it.first} (${it.second})" },
                            style = styles.consoleCaption,
                            color = AkColors.Text,
                            maxLines = 2,
                        )
                    }
                }
                ActionPill("GRANT", onEnableAccess)
            }
        }
        is AppUsageUiState.Ready -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AkRingGauge(
                    progress = AppUsageFormatter.gaugeFraction(usage.totalMinutesToday),
                    label = "TODAY",
                    valueText = AppUsageFormatter.formatMinutes(usage.totalMinutesToday),
                    size = 82.dp,
                    active = true,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (usage.topApps.isEmpty()) {
                        Text("NO FOREGROUND USAGE TODAY", style = styles.consoleCaption, color = AkColors.TextMuted)
                    } else {
                        usage.topApps.take(3).forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = app.label,
                                    style = styles.consoleCaption,
                                    color = AkColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = AppUsageFormatter.formatMinutes(app.minutesToday),
                                    style = styles.consoleCaption,
                                    color = AkColors.Cyan,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherWidgetBody(
    weather: WeatherUiState,
    onRefresh: () -> Unit,
    onUseGps: () -> Unit,
    onSetCity: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        when (weather) {
            WeatherUiState.Unconfigured -> {
                Text(
                    text = "OPEN-METEO // SET LOCATION",
                    style = styles.consoleLine,
                    color = AkColors.SoftCyan,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill("USE GPS", onUseGps)
                    ActionPill("SET CITY", onSetCity)
                }
            }
            WeatherUiState.Loading -> {
                Text("SYNCING OPEN-METEO...", style = styles.consoleLine, color = AkColors.Cyan)
            }
            is WeatherUiState.Error -> {
                Text("WEATHER ERROR: ${weather.message}", style = styles.consoleCaption, color = AkColors.Red)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill("RETRY", onRefresh)
                    ActionPill("SET CITY", onSetCity)
                }
            }
            is WeatherUiState.Ready -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = String.format(Locale.US, "%.1f°C", weather.temperatureC),
                            style = styles.hudNumberMedium,
                            color = AkColors.Text,
                        )
                        Text(
                            text = "${weather.locationLabel} // ${weather.condition} | WIND ${weather.windKmh.toInt()} km/h",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ActionPill("CITY", onSetCity)
                        WidgetControlIcon(Icons.Outlined.Refresh, "Refresh weather", onClick = onRefresh)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarWidgetBody(
    calendar: CalendarUiState,
    onGrant: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val dateFmt = remember { SimpleDateFormat("EEE HH:mm", Locale.US) }

    when (calendar) {
        CalendarUiState.PermissionRequired -> {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "CALENDAR ACCESS OPTIONAL",
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                )
                ActionPill("GRANT", onGrant)
            }
        }
        is CalendarUiState.Loaded -> {
            if (calendar.events.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = "NO UPCOMING EVENTS (7 DAYS)",
                        style = styles.consoleCaption,
                        color = AkColors.TextMuted,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    calendar.events.take(3).forEach { ev ->
                        val whenStr = if (ev.allDay) "ALL DAY" else dateFmt.format(Date(ev.beginMillis))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = ev.title,
                                style = styles.consoleLine.copy(fontSize = 12.sp),
                                color = AkColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = whenStr,
                                style = styles.consoleCaption,
                                color = AkColors.Cyan,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicWidgetBody(
    media: MediaControlState,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onEnableSession: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = if (media.isPlaying) AkColors.Cyan else AkColors.SoftCyan,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title ?: "NO ACTIVE MEDIA",
                    style = styles.menuItem,
                    color = AkColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = media.artist ?: if (media.hasSessionAccess) "IDLE" else "MEDIA KEYS READY",
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!media.hasSessionAccess) {
                    Text(
                        text = "ENABLE TRACK INFO",
                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                        color = AkColors.Cyan,
                        modifier = Modifier.clickable(onClick = onEnableSession),
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WidgetControlIcon(Icons.Outlined.SkipPrevious, "Previous", onClick = onPrev)
            WidgetControlIcon(
                if (media.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                "Play or Pause",
                onClick = onPlayPause,
            )
            WidgetControlIcon(Icons.Outlined.SkipNext, "Next", onClick = onNext)
        }
    }
}

@Composable
private fun QuickNotesWidgetBody(
    text: String,
    onEdit: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onEdit),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = if (text.isBlank()) "TAP TO WRITE LOCAL NOTE..." else text,
            style = styles.consoleLine,
            color = if (text.isBlank()) AkColors.TextMuted else AkColors.Text,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        WidgetControlIcon(Icons.Outlined.Edit, "Edit note", onClick = onEdit)
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    val styles = LocalAkTextStyles.current
    Text(
        text = label,
        style = styles.consoleCaption,
        color = AkColors.Cyan,
        modifier = Modifier
            .background(AkColors.NavyTranslucent)
            .border(0.9.dp, AkColors.Cyan, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
