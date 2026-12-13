package com.ak.launcher.core.designsystem.components

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import kotlin.math.PI

/**
 * Segmented/dashed circular dial for clock, storage, or telemetry markers.
 */
@Composable
fun AkDashedRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    segments: Int = 24,
    active: Boolean = false,
    isRisky: Boolean = false,
    centerContent: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalAkHudTokens.current
    val clamped = progress.coerceIn(0f, 1f)
    val accent = if (isRisky) AkColors.Red else tokens.accentColor

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 2.5.dp.toPx()
            val inset = strokePx + 6.dp.toPx()
            val diameter = this.size.minDimension - inset * 2f
            val circumference = (PI * diameter).toFloat()
            val segCount = segments.coerceAtLeast(6)
            val step = circumference / segCount
            val dashLength = step * 0.55f
            val gapLength = step * 0.45f
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, gapLength), 0f)

            val topLeft = Offset(inset, inset)
            val arcSize = Size(diameter, diameter)

            // Inactive dashed track
            drawArc(
                color = AkColors.Line.copy(alpha = 0.7f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, pathEffect = dashEffect),
            )

            val sweep = 360f * clamped
            if (active && tokens.glowEnabled && sweep > 0f) {
                drawIntoCanvas { canvas ->
                    val glowPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        style = android.graphics.Paint.Style.STROKE
                        this.strokeWidth = strokePx * 2f
                        color = accent.copy(alpha = 0.40f).toArgb()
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
                    style = Stroke(width = strokePx, pathEffect = dashEffect),
                )
            }
        }

        centerContent()
    }
}
