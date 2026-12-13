package com.ak.launcher.feature.home.console

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.components.AkAnimatedDotWave
import com.ak.launcher.core.designsystem.components.AkBarMeter
import com.ak.launcher.core.designsystem.components.AkBarOrientation
import com.ak.launcher.core.designsystem.components.AkDashedRing
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkRingGauge
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.system.DeviceTelemetry
import java.util.Locale

/**
 * Top telemetry dashboard for the Console theme using live device readings only.
 */
@Composable
fun ConsoleDashboard(
    telemetry: DeviceTelemetry,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Dashboard: Large Battery Ring + Dot Wave | Date, Storage, Memory Bars, H/M/S Rings
        AkFramedPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 10.dp,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val compactWidth = maxWidth < 340.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BatteryDotWaveRing(
                        percent = telemetry.batteryPercent,
                        isCharging = telemetry.isCharging,
                        ringSize = if (compactWidth) 96.dp else 116.dp,
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Date ring, Storage ring, Memory bars
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val smallRing = if (compactWidth) 48.dp else 56.dp
                            AkDashedRing(
                                progress = telemetry.dateProgress,
                                size = smallRing,
                                segments = 18,
                                active = true,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = telemetry.dayOfMonth.toString(),
                                        style = styles.menuItem,
                                        color = AkColors.Text,
                                    )
                                    Text(
                                        text = telemetry.monthShort,
                                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                                        color = AkColors.SoftCyan,
                                    )
                                }
                            }

                            AkDashedRing(
                                progress = telemetry.storageUsedFraction,
                                size = smallRing,
                                segments = 18,
                                active = telemetry.storageUsedPercent >= 85,
                                isRisky = telemetry.storageUsedPercent >= 92,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${telemetry.storageUsedPercent}%",
                                        style = styles.menuItem.copy(fontSize = 13.sp),
                                        color = AkColors.Text,
                                    )
                                    Text(
                                        text = "${telemetry.storageFreeGb}G",
                                        style = styles.consoleCaption.copy(fontSize = 9.sp),
                                        color = AkColors.SoftCyan,
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.width(if (compactWidth) 60.dp else 74.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AkBarMeter(
                                    values = telemetry.memoryBars,
                                    orientation = AkBarOrientation.VERTICAL,
                                    active = true,
                                    height = 42.dp,
                                )
                                Text(
                                    text = "RAM ${telemetry.memoryUsedPercent}%",
                                    style = styles.consoleCaption.copy(fontSize = 9.sp),
                                    color = AkColors.SoftCyan,
                                )
                            }
                        }

                        // Hour / Minute / Second rings
                        val tokens = LocalAkHudTokens.current
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClockUnitRing(
                                value = telemetry.hour,
                                max = 24,
                                label = "HR",
                            )
                            ClockUnitRing(
                                value = telemetry.minute,
                                max = 60,
                                label = "MIN",
                            )
                            if (tokens.showSecondsInClock) {
                                ClockUnitRing(
                                    value = telemetry.second,
                                    max = 60,
                                    label = "SEC",
                                    active = true,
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
fun ConsoleInfoStrip(
    telemetry: DeviceTelemetry,
    isDefaultHome: Boolean,
    onRequestDefaultHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(1.dp, AkColors.Line, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "ak luncher  |  ${telemetry.deviceModel}  |  ${telemetry.androidVersion}  |  ${telemetry.networkLabel}",
            style = styles.consoleCaption,
            color = AkColors.SoftCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (!isDefaultHome) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SET HOME",
                style = styles.consoleCaption,
                color = AkColors.Cyan,
                modifier = Modifier
                    .border(0.9.dp, AkColors.Cyan, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                    .clickable(onClick = onRequestDefaultHome)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun BatteryDotWaveRing(
    percent: Int,
    isCharging: Boolean,
    ringSize: androidx.compose.ui.unit.Dp = 116.dp,
) {
    val styles = LocalAkTextStyles.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val animationsActive = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val progress = (percent / 100f).coerceIn(0f, 1f)
    val isLow = percent <= 15 && !isCharging
    val accent = if (isLow) AkColors.Red else AkColors.Cyan

    Box(
        modifier = Modifier
            .size(ringSize)
            .clip(CircleShape)
            .background(AkColors.NavyTranslucent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // Animated dot wave inside lower dial area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp, start = 8.dp, end = 8.dp, bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            AkAnimatedDotWave(
                height = 46.dp,
                columns = 24,
                strands = 4,
                active = animationsActive,
            )
        }

        // Circular battery arc & glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val inset = 6.dp.toPx()
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset(inset, inset)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = AkColors.Line.copy(alpha = 0.55f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 1.dp.toPx()),
            )

            val sweep = 360f * progress
            if ((isCharging || isLow) && sweep > 0f) {
                drawIntoCanvas { canvas ->
                    val glowPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        style = android.graphics.Paint.Style.STROKE
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeWidth = strokePx * 1.8f
                        color = accent.copy(alpha = 0.42f).toArgb()
                        maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    val rect = RectF(
                        topLeft.x,
                        topLeft.y,
                        topLeft.x + arcSize.width,
                        topLeft.y + arcSize.height,
                    )
                    canvas.nativeCanvas.drawArc(rect, -90f, sweep, false, glowPaint)
                }
            }

            if (sweep > 0f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 18.dp),
        ) {
            Text(
                text = if (isCharging) "CHARGING" else "BATTERY",
                style = styles.consoleCaption.copy(fontSize = 9.sp),
                color = AkColors.SoftCyan,
            )
            Text(
                text = "$percent%",
                style = styles.hudNumberLarge.copy(fontSize = 30.sp, lineHeight = 32.sp),
                color = if (isLow) AkColors.Red else AkColors.Text,
            )
        }
    }
}

@Composable
private fun ClockUnitRing(
    value: Int,
    max: Int,
    label: String,
    active: Boolean = false,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val progress = value.toFloat() / max.coerceAtLeast(1)
    val valueStr = String.format(Locale.US, "%02d", value)

    when (tokens.gaugeStyle) {
        GaugeStyle.RING -> AkRingGauge(
            progress = progress,
            label = label,
            valueText = valueStr,
            size = 50.dp,
            strokeWidth = 2.5.dp,
            active = active,
        )
        GaugeStyle.DASHED -> AkDashedRing(
            progress = progress,
            size = 48.dp,
            segments = 16,
            active = active,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = valueStr,
                    style = styles.menuItem.copy(fontSize = 13.sp),
                    color = AkColors.Text,
                )
                Text(
                    text = label,
                    style = styles.consoleCaption.copy(fontSize = 8.sp, lineHeight = 9.sp),
                    color = AkColors.SoftCyan,
                )
            }
        }
        GaugeStyle.MINIMAL -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueStr,
                style = styles.hudNumberMedium.copy(fontSize = 18.sp),
                color = if (active) tokens.accentColor else AkColors.Text,
            )
            Text(
                text = label,
                style = styles.consoleCaption.copy(fontSize = 8.sp, lineHeight = 9.sp),
                color = AkColors.SoftCyan,
            )
        }
    }
}
