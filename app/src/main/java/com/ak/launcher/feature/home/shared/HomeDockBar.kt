package com.ak.launcher.feature.home.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow

/**
 * Shared persistent Dock strip shown across both Console and Grid themes.
 */
@Composable
fun HomeDockBar(
    dockTiles: List<HomeTileEntity>,
    torchEnabled: Boolean,
    appLockArmed: Boolean,
    dragController: HomeDragController,
    onTileTap: (HomeTileEntity) -> Unit,
    onTileLongPress: (HomeTileEntity) -> Unit,
    onTileDrop: (source: HomeTileEntity, target: HomeDropTarget?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = LocalAkTextStyles.current
    val isDockHovered = dragController.hoveredTarget == HomeDropTarget.Dock
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                dragController.registerBounds(HomeDropTarget.Dock, coords.boundsInRoot())
            }
            .akActiveGlow(active = isDockHovered, color = AkColors.Cyan, cornerCut = 8.dp)
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(
                width = 1.dp,
                color = if (isDockHovered) AkColors.Cyan else AkColors.Line,
                shape = shape,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dockTiles.isEmpty()) {
            Text(
                text = "DOCK // LONG-PRESS OR DRAG ITEMS HERE",
                style = styles.consoleCaption,
                color = AkColors.TextMuted,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        } else {
            dockTiles.forEach { tile ->
                DisposableEffect(tile.id) {
                    onDispose { dragController.unregisterBounds(HomeDropTarget.Tile(tile.id)) }
                }
                val interactionSource = remember(tile.id) { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val active = isPressed ||
                    (tile.commandId == "torch" && torchEnabled) ||
                    (tile.commandId == "lock_apps" && appLockArmed) ||
                    dragController.hoveredTarget == HomeDropTarget.Tile(tile.id)
                val risky = TileVisuals.isRisky(tile)
                val tileShape = NotchedCornerShape(topStartCut = 6.dp, bottomEndCut = 6.dp)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .akActiveGlow(
                            active = active,
                            color = if (risky) AkColors.Red else AkColors.Cyan,
                            cornerCut = 6.dp,
                        )
                        .clip(tileShape)
                        .background(
                            if (active) AkColors.NavyTranslucent else AkColors.PanelTranslucent,
                            tileShape,
                        )
                        .border(
                            width = 0.9.dp,
                            color = when {
                                risky -> AkColors.Red
                                active -> AkColors.Cyan
                                else -> AkColors.Line
                            },
                            shape = tileShape,
                        )
                        .homeTileGestures(
                            tile = tile,
                            dragController = dragController,
                            interactionSource = interactionSource,
                            onTap = onTileTap,
                            onLongPressMenu = onTileLongPress,
                            onDrop = onTileDrop,
                        )
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = TileVisuals.iconFor(tile),
                        contentDescription = tile.label,
                        tint = when {
                            risky -> AkColors.Red
                            active -> AkColors.Cyan
                            else -> AkColors.SoftCyan
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = tile.label,
                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                        color = when {
                            risky -> AkColors.Red
                            isPressed -> AkColors.Cyan
                            else -> AkColors.Text
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
