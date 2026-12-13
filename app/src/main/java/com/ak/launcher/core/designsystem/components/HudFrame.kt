package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Convenience alias forwarding to [AkFramedPanel] for existing feature shells.
 */
@Composable
fun HudFrame(
    modifier: Modifier = Modifier,
    cornerCut: Dp = 10.dp,
    contentPadding: Dp = 12.dp,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    AkFramedPanel(
        modifier = modifier,
        cornerCut = cornerCut,
        contentPadding = contentPadding,
        active = active,
        isLockedOrRisky = isLockedOrRisky,
        content = content,
    )
}
