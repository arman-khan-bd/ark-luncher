package com.ak.launcher.core.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow

/**
 * Notched translucent icon tile for Grid layouts and quick-launch decks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AkIconTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subTag: String? = null,
    tileSize: Dp = 92.dp,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 10.dp, bottomEndCut = 10.dp)
    val borderColor = when {
        isLockedOrRisky -> AkColors.Red
        active -> AkColors.Cyan
        else -> AkColors.Line
    }
    val iconTint = when {
        isLockedOrRisky -> AkColors.Red
        active -> AkColors.Cyan
        else -> AkColors.SoftCyan
    }

    Column(
        modifier = modifier
            .size(tileSize)
            .akActiveGlow(
                active = active,
                color = if (isLockedOrRisky) AkColors.Red else AkColors.Cyan,
                cornerCut = 10.dp,
            )
            .clip(shape)
            .background(
                color = if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent,
                shape = shape,
            )
            .border(width = 1.dp, color = borderColor, shape = shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (subTag != null) {
            Text(
                text = subTag.uppercase(),
                style = styles.consoleCaption,
                color = if (isLockedOrRisky) AkColors.Red else AkColors.SoftCyan,
                maxLines = 1,
            )
        } else {
            Text(
                text = " ",
                style = styles.consoleCaption,
            )
        }

        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )

        Text(
            text = label,
            style = styles.menuItem,
            color = if (isLockedOrRisky) AkColors.Red else AkColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
