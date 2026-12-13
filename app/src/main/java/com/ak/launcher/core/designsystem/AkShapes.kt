package com.ak.launcher.core.designsystem

import android.graphics.BlurMaskFilter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Geometric chamfered shape with notched corners for futuristic HUD panels and keycaps.
 */
class NotchedCornerShape(
    private val topStartCut: Dp = 10.dp,
    private val topEndCut: Dp = 0.dp,
    private val bottomEndCut: Dp = 10.dp,
    private val bottomStartCut: Dp = 0.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val ts = with(density) { topStartCut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val te = with(density) { topEndCut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val be = with(density) { bottomEndCut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val bs = with(density) { bottomStartCut.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)

        val path = Path().apply {
            moveTo(ts, 0f)
            lineTo(size.width - te, 0f)
            if (te > 0f) lineTo(size.width, te)
            lineTo(size.width, size.height - be)
            if (be > 0f) lineTo(size.width - be, size.height)
            lineTo(bs, size.height)
            if (bs > 0f) lineTo(0f, size.height - bs)
            lineTo(0f, ts)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Draws a soft outer glow exclusively when [active] is true, keeping inactive elements crisp.
 */
fun Modifier.akActiveGlow(
    active: Boolean,
    color: Color = AkColors.Cyan,
    glowRadius: Dp = 12.dp,
    cornerCut: Dp = 10.dp,
    alpha: Float = 0.34f,
): Modifier = if (!active) {
    this
} else {
    drawBehind {
        val radiusPx = glowRadius.toPx()
        val cutPx = cornerCut.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
        drawIntoCanvas { canvas ->
            val frameworkPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 3.dp.toPx()
                this.color = color.copy(alpha = alpha).toArgb()
                maskFilter = BlurMaskFilter(radiusPx, BlurMaskFilter.Blur.NORMAL)
            }
            val nativePath = android.graphics.Path().apply {
                moveTo(cutPx, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height - cutPx)
                lineTo(size.width - cutPx, size.height)
                lineTo(0f, size.height)
                lineTo(0f, cutPx)
                close()
            }
            canvas.nativeCanvas.drawPath(nativePath, frameworkPaint)
        }
    }
}
