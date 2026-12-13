package com.ak.launcher.core.designsystem.components

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import kotlin.math.roundToInt

/**
 * Thin-line circular ring gauge with Rajdhani numeric center and optional active glow.
 */
@Composable
fun AkRingGauge(
    progress: Float,
    label: String,
    modifier: Modifier = Modifier,
    valueText: String = "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
    size: Dp = 96.dp,
    strokeWidth: Dp = 4.dp,
    active: Boolean = false,
    isRisky: Boolean = false,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 450),
        label = "ringGaugeProgress",
    )
    val accent = if (isRisky) AkColors.Red else tokens.accentColor

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcDiameter = this.size.minDimension - inset * 2f
            val topLeft = Offset(inset, inset)
            val arcSize = Size(arcDiameter, arcDiameter)

            // Outer fine calibration ring
            drawArc(
                color = AkColors.Line.copy(alpha = 0.45f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 1.dp.toPx()),
            )

            val sweep = 360f * animatedProgress

            if (active && tokens.glowEnabled && sweep > 0f) {
                drawIntoCanvas { canvas ->
                    val glowPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        style = android.graphics.Paint.Style.STROKE
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        this.strokeWidth = strokePx * 1.8f
                        color = accent.copy(alpha = 0.45f).toArgb()
                        maskFilter = BlurMaskFilter(10.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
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
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = valueText,
                style = styles.hudNumberMedium,
                color = if (isRisky) AkColors.Red else AkColors.Text,
            )
            Text(
                text = label.uppercase(),
                style = styles.consoleCaption,
                color = AkColors.SoftCyan,
            )
        }
    }
}
