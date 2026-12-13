package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow

/**
 * Translucent notched-corner panel with hairline framing and soft glow only when [active].
 */
@Composable
fun AkFramedPanel(
    modifier: Modifier = Modifier,
    cornerCut: Dp = 12.dp,
    contentPadding: Dp = 12.dp,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    containerColor: Color = AkColors.PanelTranslucent,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = com.ak.launcher.core.designsystem.LocalAkHudTokens.current
    val shape = NotchedCornerShape(topStartCut = cornerCut, bottomEndCut = cornerCut)
    val borderColor = when {
        isLockedOrRisky -> AkColors.Red
        active -> tokens.accentColor
        else -> AkColors.Line
    }
    val glowColor = if (isLockedOrRisky) AkColors.Red else tokens.accentColor

    Box(
        modifier = modifier
            .akActiveGlow(
                active = active && tokens.glowEnabled,
                color = glowColor,
                cornerCut = cornerCut,
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(contentPadding),
        content = content,
    )
}
