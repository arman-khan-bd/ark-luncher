package com.ak.launcher.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Multi-strand animated sinusoidal particle dot wave respecting visibility pause & speed preferences.
 */
@Composable
fun AkAnimatedDotWave(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    columns: Int = 34,
    strands: Int = 5,
    active: Boolean = true,
) {
    val tokens = LocalAkHudTokens.current
    val durationScale = tokens.animationDurationScale
    val shouldAnimate = active && durationScale > 0f

    val effectivePhase = if (shouldAnimate) {
        val durationMs = (3600f * durationScale).roundToInt().coerceIn(800, 10_000)
        val transition = rememberInfiniteTransition(label = "dotWave")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dotWavePhase",
        )
        phase
    } else {
        0f
    }

    val accent = tokens.accentColor

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val w = size.width
        val h = size.height
        val centerY = h * 0.5f
        val maxAmplitude = h * 0.34f
        val baseDotRadius = 1.6.dp.toPx()

        for (strand in 0 until strands) {
            val strandOffset = strand * 0.55f
            val strandAmplitude = maxAmplitude * (0.55f + 0.45f * (strand.toFloat() / strands))

            for (col in 0 until columns) {
                val u = col.toFloat() / (columns - 1).coerceAtLeast(1)
                val x = u * w
                val angle = u * (2.6f * PI.toFloat()) + effectivePhase + strandOffset
                val envelope = sin(u * PI.toFloat())
                val y = centerY + sin(angle) * strandAmplitude * envelope
                val depth = 0.45f + 0.55f * ((cos(angle) + 1f) * 0.5f)

                val dotColor = if (strand % 2 == 0) {
                    accent.copy(alpha = (0.25f + 0.65f * depth) * envelope.coerceAtLeast(0.15f))
                } else {
                    AkColors.SoftCyan.copy(alpha = (0.20f + 0.45f * depth) * envelope.coerceAtLeast(0.15f))
                }

                drawCircle(
                    color = dotColor,
                    radius = baseDotRadius * (0.7f + 0.5f * depth),
                    center = Offset(x, y),
                )
            }
        }
    }
}
