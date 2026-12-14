package com.ak.launcher.feature.notifications

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.SimSlotTelemetry
import java.util.Locale

/**
 * Custom sci-fi HUD replacement Status Bar:
 * - Left: active notification icons (plus overflow count)
 * - Right: 2-SIM stacked 1-column signal strength (active mobile data SIM colored),
 *          combined circular Battery + Wi-Fi strength gauge with percentage centered inside,
 *          and right-aligned HUD clock.
 */
@Composable
fun AkCustomStatusBar(
    telemetry: DeviceTelemetry,
    notificationIcons: List<StatusBarNotificationIcon>,
    totalNotificationCount: Int,
    showNotificationIcons: Boolean = true,
    heightDp: Dp = 28.dp,
    opaqueCover: Boolean = true,
    onStatusBarTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val accent = tokens.accentColor

    val clockStr = remember(telemetry.hour, telemetry.minute, telemetry.second, tokens.showSecondsInClock) {
        if (tokens.showSecondsInClock) {
            String.format(Locale.US, "%02d:%02d:%02d", telemetry.hour, telemetry.minute, telemetry.second)
        } else {
            String.format(Locale.US, "%02d:%02d", telemetry.hour, telemetry.minute)
        }
    }

    val clickableMod = if (onStatusBarTap != null) {
        Modifier.clickable(onClick = onStatusBarTap)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .background(if (opaqueCover) AkColors.Background else AkColors.Background.copy(alpha = 0.88f))
            .then(clickableMod)
            .padding(horizontal = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // LEFT: Notification Icons
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (showNotificationIcons && notificationIcons.isNotEmpty()) {
                    val visible = notificationIcons.take(5)
                    visible.forEach { item ->
                        val smallBmp = item.smallIcon
                        val appBmp = item.icon
                        when {
                            smallBmp != null -> {
                                Image(
                                    bitmap = smallBmp,
                                    contentDescription = item.appName,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(accent),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            appBmp != null -> {
                                Image(
                                    bitmap = appBmp,
                                    contentDescription = item.appName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(CircleShape),
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = item.appName,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    val overflowApps = notificationIcons.size - visible.size
                    if (overflowApps > 0) {
                        Text(
                            text = "+$overflowApps",
                            style = styles.consoleCaption.copy(fontSize = 8.sp),
                            color = accent,
                            maxLines = 1,
                        )
                    } else if (totalNotificationCount > visible.size) {
                        Text(
                            text = "$totalNotificationCount",
                            style = styles.consoleCaption.copy(fontSize = 8.sp),
                            color = AkColors.SoftCyan,
                            maxLines = 1,
                        )
                    }
                } else if (totalNotificationCount > 0) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "$totalNotificationCount",
                        style = styles.consoleCaption.copy(fontSize = 8.sp),
                        color = accent,
                        maxLines = 1,
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
            }

            // RIGHT: Dual-SIM 1-Column + Combined Battery/Wi-Fi Circle + Right-Side Clock
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                DualSimColumnMeter(
                    simSlots = telemetry.simSlots,
                    accentColor = accent,
                )
                CombinedBatteryWifiCircleGauge(
                    percent = telemetry.batteryPercent,
                    isCharging = telemetry.isCharging,
                    wifiConnected = telemetry.wifiConnected,
                    wifiSignalLevel = telemetry.wifiSignalLevel,
                    accentColor = accent,
                    gaugeSizeDp = 26.dp,
                )
                Text(
                    text = clockStr,
                    style = styles.menuItem.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AkColors.Text,
                    maxLines = 1,
                )
            }
        }

        HorizontalDivider(
            color = AkColors.LineSubtle,
            thickness = 0.6.dp,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * Renders 2 SIM slots stacked vertically in a single compact column:
 * - SIM 1 top, SIM 2 bottom
 * - Active mobile data SIM is colored brightly in [accentColor]
 * - Each row shows slot number + 4-bar cellular signal strength meter.
 */
@Composable
fun DualSimColumnMeter(
    simSlots: List<SimSlotTelemetry>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val slot1 = simSlots.getOrNull(0) ?: SimSlotTelemetry(slotNumber = 1)
    val slot2 = simSlots.getOrNull(1) ?: SimSlotTelemetry(slotNumber = 2)

    Column(
        modifier = modifier.width(28.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        SimMiniRow(slot = slot1, accentColor = accentColor, captionStyle = styles.consoleCaption)
        SimMiniRow(slot = slot2, accentColor = accentColor, captionStyle = styles.consoleCaption)
    }
}

@Composable
private fun SimMiniRow(
    slot: SimSlotTelemetry,
    accentColor: Color,
    captionStyle: androidx.compose.ui.text.TextStyle,
) {
    val activeColor = when {
        !slot.isPresent -> AkColors.Line
        slot.isDataActive -> accentColor
        else -> AkColors.SoftCyan
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(9.dp),
    ) {
        Text(
            text = "${slot.slotNumber}",
            style = captionStyle.copy(fontSize = 7.sp, lineHeight = 8.sp),
            color = activeColor,
        )
        Canvas(modifier = Modifier.size(width = 18.dp, height = 8.dp)) {
            val totalBars = 4
            val gap = 1.4.dp.toPx()
            val barW = ((size.width - gap * (totalBars - 1)) / totalBars).coerceAtLeast(1f)
            if (!slot.isPresent) {
                // Draw subtle flat baseline dash when SIM slot is empty
                drawLine(
                    color = AkColors.Line,
                    start = Offset(0f, size.height - 1.dp.toPx()),
                    end = Offset(size.width, size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            } else {
                for (i in 0 until totalBars) {
                    val fraction = (i + 1).toFloat() / totalBars.toFloat()
                    val barH = size.height * (0.32f + 0.68f * fraction)
                    val x = i * (barW + gap)
                    val y = size.height - barH
                    val lit = i < slot.signalLevel
                    drawRoundRect(
                        color = if (lit) activeColor else AkColors.Line.copy(alpha = 0.55f),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(0.6.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
fun WifiSignalGlyph(
    wifiConnected: Boolean,
    signalLevel: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val safeLevel = if (wifiConnected) signalLevel.coerceIn(1, 4) else 0
    Canvas(modifier = modifier.size(16.dp)) {
        val center = Offset(size.width * 0.5f, size.height * 0.82f)
        val dotRadius = 1.5.dp.toPx()
        drawCircle(
            color = if (wifiConnected) accentColor else AkColors.Line,
            radius = dotRadius,
            center = center,
        )

        val strokePx = 1.3.dp.toPx()
        val radii = listOf(4.2.dp.toPx(), 7.2.dp.toPx(), 10.2.dp.toPx())
        radii.forEachIndexed { idx, r ->
            val lit = wifiConnected && (idx == 0 || (idx == 1 && safeLevel >= 2) || (idx == 2 && safeLevel >= 3))
            drawArc(
                color = if (lit) accentColor else AkColors.Line.copy(alpha = 0.5f),
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        if (!wifiConnected) {
            drawLine(
                color = AkColors.Line,
                start = Offset(size.width * 0.18f, size.height * 0.18f),
                end = Offset(size.width * 0.84f, size.height * 0.84f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Combined circular Battery + Wi-Fi strength HUD gauge:
 * - Outer ring (circle shape): 4 circular Wi-Fi signal strength arcs (1..4 lit when connected)
 * - Inner ring (circle): continuous battery percentage arc
 * - Center: battery percentage (`85%`)
 */
@Composable
fun CombinedBatteryWifiCircleGauge(
    percent: Int,
    isCharging: Boolean,
    wifiConnected: Boolean,
    wifiSignalLevel: Int,
    accentColor: Color,
    gaugeSizeDp: Dp = 26.dp,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val cleanPct = percent.coerceIn(0, 100)
    val low = cleanPct <= 15 && !isCharging
    val batteryColor = if (low) AkColors.Red else accentColor
    val litWifiArcs = if (wifiConnected) wifiSignalLevel.coerceIn(1, 4) else 0
    val fontSize = if (gaugeSizeDp >= 30.dp) 8.sp else 6.0.sp

    Box(
        modifier = modifier.size(gaugeSizeDp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val outerStroke = 1.4.dp.toPx()
            val innerStroke = 1.6.dp.toPx()
            val ringGap = 1.2.dp.toPx()

            // Outer circular 4-segment Wi-Fi strength halo
            val outerInset = outerStroke / 2f
            val outerSize = Size(size.width - outerStroke, size.height - outerStroke)
            val segmentStarts = listOf(-128f, -38f, 52f, 142f)
            segmentStarts.forEachIndexed { idx, startAngle ->
                val lit = wifiConnected && idx < litWifiArcs
                drawArc(
                    color = when {
                        lit -> accentColor
                        wifiConnected -> AkColors.Line.copy(alpha = 0.42f)
                        else -> AkColors.Line.copy(alpha = 0.24f)
                    },
                    startAngle = startAngle,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = Offset(outerInset, outerInset),
                    size = outerSize,
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round),
                )
            }

            // Inner circular battery arc
            val innerInset = outerStroke + ringGap + innerStroke / 2f
            val innerDim = (size.minDimension - innerInset * 2f).coerceAtLeast(2f)
            val innerSize = Size(innerDim, innerDim)
            drawArc(
                color = AkColors.Line.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerSize,
                style = Stroke(width = innerStroke),
            )
            drawArc(
                color = batteryColor,
                startAngle = -90f,
                sweepAngle = 360f * (cleanPct / 100f),
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerSize,
                style = Stroke(width = innerStroke, cap = StrokeCap.Round),
            )
        }
        Text(
            text = "${cleanPct}%",
            style = styles.consoleCaption.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                lineHeight = fontSize,
            ),
            color = when {
                low -> AkColors.Red
                isCharging -> accentColor
                else -> AkColors.Text
            },
            maxLines = 1,
        )
    }
}

@Composable
fun CircularBatteryGauge(
    percent: Int,
    isCharging: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val cleanPct = percent.coerceIn(0, 100)
    val low = cleanPct <= 15 && !isCharging
    val ringColor = when {
        low -> AkColors.Red
        isCharging -> accentColor
        else -> accentColor
    }

    Box(
        modifier = modifier.size(21.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 2.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = AkColors.Line.copy(alpha = 0.65f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * (cleanPct / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$cleanPct",
            style = styles.consoleCaption.copy(
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 8.sp,
            ),
            color = if (low) AkColors.Red else if (isCharging) accentColor else AkColors.Text,
            maxLines = 1,
        )
    }
}
