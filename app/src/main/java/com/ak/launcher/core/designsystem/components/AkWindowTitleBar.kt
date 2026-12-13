package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkHudTokens
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow

/**
 * Sci-fi window header bar with notched accent marker, Rajdhani title, and console status tag.
 */
@Composable
fun AkWindowTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    statusTag: String? = null,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    trailingActionIcon: ImageVector? = null,
    onTrailingAction: (() -> Unit)? = null,
) {
    val styles = LocalAkTextStyles.current
    val tokens = LocalAkHudTokens.current
    val accent = if (isLockedOrRisky) AkColors.Red else tokens.accentColor
    val barShape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .akActiveGlow(active = active && tokens.glowEnabled, color = accent, cornerCut = 8.dp)
            .clip(barShape)
            .background(AkColors.NavyTranslucent, shape = barShape)
            .border(
                width = 1.dp,
                color = if (isLockedOrRisky) AkColors.Red else if (active) accent else AkColors.Line,
                shape = barShape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(16.dp)
                        .background(if (active || isLockedOrRisky) accent else AkColors.SoftCyan),
                )
                Text(
                    text = title.uppercase(),
                    style = styles.windowTitle,
                    color = AkColors.Text,
                )
                if (statusTag != null) {
                    Text(
                        text = "[${statusTag.uppercase()}]",
                        style = styles.consoleCaption,
                        color = if (isLockedOrRisky) AkColors.Red else AkColors.SoftCyan,
                    )
                }
            }

            if (trailingActionIcon != null && onTrailingAction != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .border(1.dp, AkColors.Line, NotchedCornerShape(4.dp, 0.dp, 4.dp, 0.dp))
                        .clickable(onClick = onTrailingAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = trailingActionIcon,
                        contentDescription = null,
                        tint = if (isLockedOrRisky) AkColors.Red else AkColors.SoftCyan,
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(4.dp))
            }
        }
        HorizontalDivider(
            thickness = 0.75.dp,
            color = if (isLockedOrRisky) AkColors.Red.copy(alpha = 0.5f) else AkColors.LineSubtle,
        )
    }
}
