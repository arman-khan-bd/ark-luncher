package com.ak.launcher.feature.home.boot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ak.launcher.BuildConfig
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.components.AkAnimatedDotWave
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import kotlinx.coroutines.delay

object AkBootScript {
    fun lines(): List<String> = listOf(
        "AK // CORE BOOTLOADER v${BuildConfig.VERSION_NAME}",
        "Mounting local Room & DataStore partitions...",
        "Calibrating live telemetry feeds [BAT / MEM / STOR / NET]...",
        "Verifying on-device privacy lock (no cloud sync)...",
        "ak luncher shell ready.",
    )
}

/**
 * Original, skippable boot sequence overlay displayed on cold launch.
 */
@Composable
fun BootSequenceOverlay(
    visible: Boolean,
    onSkipOrComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val bootLines = remember { AkBootScript.lines() }
    var visibleLineCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible, tokens.animationDurationScale) {
        if (!visible) return@LaunchedEffect
        if (tokens.animationDurationScale == 0f) {
            onSkipOrComplete()
            return@LaunchedEffect
        }
        visibleLineCount = 0
        val stepDelayMs = (240f * tokens.animationDurationScale).toLong().coerceIn(80L, 450L)
        for (i in 1..bootLines.size) {
            visibleLineCount = i
            delay(stepDelayMs)
        }
        delay(280L)
        onSkipOrComplete()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AkColors.Background.copy(alpha = 0.96f))
                .systemBarsPadding()
                .clickable(onClick = onSkipOrComplete)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = true,
                contentPadding = 16.dp,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "AK LUNCHER // INIT",
                            style = styles.windowTitle,
                            color = tokens.accentColor,
                        )
                        Text(
                            text = "SKIP >>",
                            style = styles.consoleCaption,
                            color = tokens.accentColor,
                            modifier = Modifier
                                .border(0.9.dp, tokens.accentColor, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                                .clickable(onClick = onSkipOrComplete)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    AkAnimatedDotWave(
                        height = 38.dp,
                        columns = 26,
                        strands = 3,
                        active = visible,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    bootLines.take(visibleLineCount).forEachIndexed { idx, line ->
                        Text(
                            text = "> $line",
                            style = styles.consoleLine,
                            color = if (idx == bootLines.lastIndex) tokens.accentColor else AkColors.Text,
                        )
                    }
                }
            }
        }
    }
}
