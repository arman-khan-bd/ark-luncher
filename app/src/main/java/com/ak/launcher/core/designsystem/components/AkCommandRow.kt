package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow

/**
 * Interactive console command entry row. Soft glow appears only when [active] is true;
 * [isLockedOrRisky] highlights locked or destructive actions in red.
 */
@Composable
fun AkCommandRow(
    command: String,
    modifier: Modifier = Modifier,
    prefix: String = ">_",
    metaTag: String? = null,
    leadingIcon: ImageVector? = null,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    onClick: () -> Unit = {},
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)
    val accent = when {
        isLockedOrRisky -> AkColors.Red
        active -> tokens.accentColor
        else -> AkColors.Line
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .akActiveGlow(
                active = active && tokens.glowEnabled,
                color = if (isLockedOrRisky) AkColors.Red else tokens.accentColor,
                cornerCut = 8.dp,
            )
            .clip(shape)
            .background(
                color = if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent,
                shape = shape,
            )
            .border(width = 1.dp, color = accent, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = when {
                    isLockedOrRisky -> AkColors.Red
                    active -> tokens.accentColor
                    else -> AkColors.SoftCyan
                },
                modifier = Modifier.size(16.dp),
            )
        } else {
            Text(
                text = prefix,
                style = styles.consoleCaption,
                color = when {
                    isLockedOrRisky -> AkColors.Red
                    active -> tokens.accentColor
                    else -> AkColors.SoftCyan
                },
            )
        }

        Text(
            text = command,
            style = styles.menuItem,
            color = if (isLockedOrRisky) AkColors.Red else AkColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (metaTag != null) {
            Text(
                text = metaTag.uppercase(),
                style = styles.consoleCaption,
                color = if (isLockedOrRisky) AkColors.Red else AkColors.SoftCyan,
                maxLines = 1,
            )
        }
    }
}
