package com.ak.launcher.feature.home.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkIconTile
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar

/**
 * Translucent HUD folder window allowing users to open, organize, rename, or dissolve folders.
 */
@Composable
fun FolderModalOverlay(
    folder: HomeFolderEntity,
    children: List<HomeTileEntity>,
    torchEnabled: Boolean,
    appLockArmed: Boolean,
    onDismiss: () -> Unit,
    onTileTap: (HomeTileEntity) -> Unit,
    onTileLongPress: (HomeTileEntity) -> Unit,
    onRenameFolder: (String) -> Unit,
    onDissolveFolder: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var renaming by remember(folder.folderId) { mutableStateOf(false) }
    var draftName by remember(folder.folderId, folder.title) { mutableStateOf(folder.title) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = folder.title,
                statusTag = "${children.size} ITEMS",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (renaming) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AkSearchBox(
                                query = draftName,
                                onQueryChange = { draftName = it },
                                placeholder = "FOLDER NAME",
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "SAVE",
                                style = styles.consoleCaption,
                                color = AkColors.Cyan,
                                modifier = Modifier
                                    .clickable {
                                        onRenameFolder(draftName)
                                        renaming = false
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }

                    if (children.isEmpty()) {
                        Text(
                            text = "FOLDER EMPTY // LONG-PRESS ITEMS TO MOVE HERE",
                            style = styles.consoleLine,
                            color = AkColors.TextMuted,
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(children, key = { it.id }) { tile ->
                                AkIconTile(
                                    label = tile.label,
                                    subTag = TileVisuals.subTagFor(tile, torchEnabled, appLockArmed),
                                    icon = TileVisuals.iconFor(tile),
                                    isLockedOrRisky = TileVisuals.isRisky(tile),
                                    onLongClick = { onTileLongPress(tile) },
                                    onClick = { onTileTap(tile) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AkCommandRow(
                            command = "Rename",
                            leadingIcon = Icons.Outlined.Edit,
                            modifier = Modifier.weight(1f),
                            onClick = { renaming = !renaming },
                        )
                        AkCommandRow(
                            command = "Dissolve",
                            leadingIcon = Icons.Outlined.DeleteSweep,
                            isLockedOrRisky = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDissolveFolder,
                        )
                    }

                    if (children.isNotEmpty()) {
                        Text(
                            text = "TIP: LONG-PRESS ANY TILE OUTSIDE TO MOVE OR REORDER",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                    }
                }
            }
        }
    }
}
