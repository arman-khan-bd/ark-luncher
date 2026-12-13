package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles

enum class AkBarOrientation {
    HORIZONTAL,
    VERTICAL,
}

/**
 * Thin-lined segmented bar meter supporting horizontal telemetry bars and vertical channel meters.
 */
@Composable
fun AkBarMeter(
    values: List<Float>,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: String? = null,
    orientation: AkBarOrientation = AkBarOrientation.HORIZONTAL,
    segments: Int = 14,
    active: Boolean = false,
    isRisky: Boolean = false,
    height: Dp = 72.dp,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val accent = if (isRisky) AkColors.Red else tokens.accentColor

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (label != null || valueText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (label != null) {
                    Text(
                        text = label.uppercase(),
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                }
                if (valueText != null) {
                    Text(
                        text = valueText,
                        style = styles.menuItem,
                        color = if (isRisky) AkColors.Red else AkColors.Text,
                    )
                }
            }
        }

        val canvasHeight = if (orientation == AkBarOrientation.VERTICAL) height else 16.dp
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight),
        ) {
            val safeValues = if (values.isEmpty()) listOf(0f) else values
            val gap = 3.dp.toPx()

            when (orientation) {
                AkBarOrientation.HORIZONTAL -> {
                    val level = safeValues.first().coerceIn(0f, 1f)
                    val totalSegments = segments.coerceAtLeast(4)
                    val segWidth = (size.width - gap * (totalSegments - 1)) / totalSegments
                    val filledCount = (level * totalSegments).toInt()

                    for (i in 0 until totalSegments) {
                        val x = i * (segWidth + gap)
                        val isFilled = i < filledCount
                        val isPeak = active && isFilled && i == filledCount - 1
                        val topLeft = Offset(x, 1.dp.toPx())
                        val segSize = Size(segWidth, size.height - 2.dp.toPx())

                        if (isPeak) {
                            drawRoundRect(
                                color = accent.copy(alpha = 0.28f),
                                topLeft = Offset(x - 2.dp.toPx(), 0f),
                                size = Size(segWidth + 4.dp.toPx(), size.height),
                                cornerRadius = CornerRadius(2.dp.toPx()),
                            )
                        }

                        drawRoundRect(
                            color = if (isFilled) accent else AkColors.Panel,
                            topLeft = topLeft,
                            size = segSize,
                            cornerRadius = CornerRadius(1.5.dp.toPx()),
                        )
                        drawRoundRect(
                            color = if (isFilled) accent else AkColors.Line,
                            topLeft = topLeft,
                            size = segSize,
                            cornerRadius = CornerRadius(1.5.dp.toPx()),
                            style = Stroke(width = 0.8.dp.toPx()),
                        )
                    }
                }

                AkBarOrientation.VERTICAL -> {
                    val colCount = safeValues.size
                    val colGap = 8.dp.toPx()
                    val colWidth = (size.width - colGap * (colCount - 1)) / colCount

                    safeValues.forEachIndexed { colIndex, rawLevel ->
                        val level = rawLevel.coerceIn(0f, 1f)
                        val x = colIndex * (colWidth + colGap)
                        val barHeight = size.height * level
                        val barTop = size.height - barHeight

                        // Outer thin frame for each channel
                        drawRoundRect(
                            color = AkColors.Line.copy(alpha = 0.65f),
                            topLeft = Offset(x, 0f),
                            size = Size(colWidth, size.height),
                            cornerRadius = CornerRadius(2.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx()),
                        )

                        if (active && level > 0f) {
                            drawRoundRect(
                                color = accent.copy(alpha = 0.22f),
                                topLeft = Offset(x - 2.dp.toPx(), (barTop - 2.dp.toPx()).coerceAtLeast(0f)),
                                size = Size(colWidth + 4.dp.toPx(), (barHeight + 4.dp.toPx()).coerceAtMost(size.height)),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                            )
                        }

                        if (level > 0f) {
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(x + 2.dp.toPx(), barTop),
                                size = Size((colWidth - 4.dp.toPx()).coerceAtLeast(2f), barHeight),
                                cornerRadius = CornerRadius(1.5.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
    }
}
