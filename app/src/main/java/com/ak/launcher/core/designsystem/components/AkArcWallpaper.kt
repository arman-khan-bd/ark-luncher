package com.ak.launcher.core.designsystem.components

import android.graphics.BlurMaskFilter
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.model.WallpaperStyle

/**
 * Live-configurable ak luncher dark wallpaper supporting Blurred Arcs, Tech Grid, and Pure Void.
 */
@Composable
fun AkArcWallpaper(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalAkHudTokens.current
    val accent = tokens.accentColor

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AkColors.Background),
    ) {
        if (tokens.wallpaperStyle != WallpaperStyle.PURE_VOID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AkColors.Navy.copy(alpha = 0.85f),
                            AkColors.Background,
                        ),
                        center = Offset(w * 0.35f, h * 0.42f),
                        radius = maxOf(w, h) * 0.85f,
                    ),
                )

                when (tokens.wallpaperStyle) {
                    WallpaperStyle.BLURRED_ARCS -> {
                        drawIntoCanvas { canvas ->
                            fun drawBlurredArc(
                                cx: Float,
                                cy: Float,
                                radius: Float,
                                startAngle: Float,
                                sweepAngle: Float,
                                strokePx: Float,
                                blurPx: Float,
                                color: Int,
                            ) {
                                val paint = android.graphics.Paint().apply {
                                    isAntiAlias = true
                                    style = android.graphics.Paint.Style.STROKE
                                    strokeCap = android.graphics.Paint.Cap.ROUND
                                    strokeWidth = strokePx
                                    this.color = color
                                    maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                                }
                                val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
                                canvas.nativeCanvas.drawArc(rect, startAngle, sweepAngle, false, paint)
                            }

                            drawBlurredArc(
                                cx = w * 0.18f,
                                cy = h * 0.38f,
                                radius = w * 0.72f,
                                startAngle = -55f,
                                sweepAngle = 150f,
                                strokePx = 28.dp.toPx(),
                                blurPx = 36.dp.toPx(),
                                color = accent.copy(alpha = 0.14f).toArgb(),
                            )
                            drawBlurredArc(
                                cx = w * 0.88f,
                                cy = h * 0.62f,
                                radius = w * 0.68f,
                                startAngle = 125f,
                                sweepAngle = 135f,
                                strokePx = 20.dp.toPx(),
                                blurPx = 28.dp.toPx(),
                                color = AkColors.SoftCyan.copy(alpha = 0.16f).toArgb(),
                            )
                            drawBlurredArc(
                                cx = w * 0.50f,
                                cy = h * 0.52f,
                                radius = w * 0.44f,
                                startAngle = -140f,
                                sweepAngle = 210f,
                                strokePx = 6.dp.toPx(),
                                blurPx = 14.dp.toPx(),
                                color = accent.copy(alpha = 0.20f).toArgb(),
                            )
                        }

                        val lineColor = AkColors.Line.copy(alpha = 0.22f)
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, h * 0.52f),
                            end = Offset(w, h * 0.52f),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                        drawCircle(
                            color = lineColor,
                            radius = w * 0.44f,
                            center = Offset(w * 0.50f, h * 0.52f),
                            style = Stroke(width = 0.75.dp.toPx()),
                        )
                    }

                    WallpaperStyle.TECH_GRID -> {
                        val step = 34.dp.toPx()
                        val gridColor = AkColors.Line.copy(alpha = 0.24f)
                        var x = 0f
                        while (x <= w) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.6.dp.toPx())
                            x += step
                        }
                        var y = 0f
                        while (y <= h) {
                            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.6.dp.toPx())
                            y += step
                        }
                        drawLine(
                            color = accent.copy(alpha = 0.25f),
                            start = Offset(0f, h * 0.5f),
                            end = Offset(w, h * 0.5f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    WallpaperStyle.PURE_VOID -> Unit
                }
            }
        }

        content()
    }
}
