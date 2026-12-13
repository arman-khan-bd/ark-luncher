package com.ak.launcher.core.designsystem.components

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles

enum class AkKeyShape {
    ROUNDED,
    CIRCLE,
}

/**
 * Outlined keycap for the custom launcher keyboard in rounded or circular geometry.
 */
@Composable
fun AkOutlinedKey(
    primaryLabel: String,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    icon: ImageVector? = null,
    keyShape: AkKeyShape = AkKeyShape.ROUNDED,
    active: Boolean = false,
    isLockedOrRisky: Boolean = false,
    keySize: Dp = 46.dp,
    onClick: () -> Unit = {},
) {
    val styles = LocalAkTextStyles.current
    val accent = if (isLockedOrRisky) AkColors.Red else AkColors.Cyan
    val borderColor = when {
        isLockedOrRisky -> AkColors.Red
        active -> AkColors.Cyan
        else -> AkColors.Line
    }
    val shape = when (keyShape) {
        AkKeyShape.ROUNDED -> RoundedCornerShape(8.dp)
        AkKeyShape.CIRCLE -> CircleShape
    }

    val glowModifier = if (active) {
        Modifier.drawBehind {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2.5.dp.toPx()
                    color = accent.copy(alpha = 0.40f).toArgb()
                    maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                if (keyShape == AkKeyShape.CIRCLE) {
                    canvas.nativeCanvas.drawCircle(
                        size.width / 2f,
                        size.height / 2f,
                        size.minDimension / 2f,
                        paint,
                    )
                } else {
                    val r = 8.dp.toPx()
                    canvas.nativeCanvas.drawRoundRect(
                        0f,
                        0f,
                        size.width,
                        size.height,
                        r,
                        r,
                        paint,
                    )
                }
            }
        }
    } else {
        Modifier
    }

    val sizeModifier = if (keyShape == AkKeyShape.CIRCLE) {
        modifier.size(keySize)
    } else {
        modifier.defaultMinSize(minWidth = 34.dp, minHeight = keySize)
    }

    Box(
        modifier = sizeModifier
            .then(glowModifier)
            .clip(shape)
            .background(
                color = if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent,
                shape = shape,
            )
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = primaryLabel,
                tint = if (isLockedOrRisky) AkColors.Red else if (active) AkColors.Cyan else AkColors.Text,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = primaryLabel,
                    style = styles.menuItem,
                    color = if (isLockedOrRisky) AkColors.Red else AkColors.Text,
                )
                if (secondaryLabel != null) {
                    Text(
                        text = secondaryLabel,
                        style = styles.consoleCaption,
                        color = if (isLockedOrRisky) AkColors.Red else AkColors.SoftCyan,
                    )
                }
            }
        }
    }
}
