package com.ak.launcher.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Core sci-fi console color palette for ak luncher.
 */
object AkColors {
    val Background = Color(0xFF0B0C0E)
    val Navy = Color(0xFF101D25)
    val Panel = Color(0xFF182329)
    val Line = Color(0xFF345762)
    val Cyan = Color(0xFF02C2DB)
    val SoftCyan = Color(0xFF6A9FAE)
    val Red = Color(0xFFC30E0F)
    val Text = Color(0xFFE4F4F7)

    // Translucent surface & glow derivatives
    val PanelTranslucent = Panel.copy(alpha = 0.68f)
    val NavyTranslucent = Navy.copy(alpha = 0.78f)
    val LineSubtle = Line.copy(alpha = 0.55f)
    val TextMuted = Color(0xFF93BFD0)
    val CyanGlow = Cyan.copy(alpha = 0.30f)
    val RedGlow = Red.copy(alpha = 0.28f)
}
