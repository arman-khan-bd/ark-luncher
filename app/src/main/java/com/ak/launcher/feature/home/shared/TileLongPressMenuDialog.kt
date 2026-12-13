package com.ak.launcher.feature.home.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar

/**
 * Long-press context action sheet for any Home tile, command, dock slot, or folder.
 */
@Composable
fun TileLongPressMenuDialog(
    tile: HomeTileEntity,
    pageCount: Int,
    folders: List<HomeFolderEntity>,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onMoveToDock: () -> Unit,
    onMoveToPage: (Int) -> Unit,
    onCreateFolder: () -> Unit,
    onMoveOutOfFolder: () -> Unit,
    onToggleLock: () -> Unit,
    onAppInfo: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onUninstallApp: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = tile.label,
                statusTag = tile.kind,
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AkCommandRow(
                        command = "Open / Execute",
                        leadingIcon = Icons.AutoMirrored.Outlined.Launch,
                        active = true,
                        onClick = onOpen,
                    )

                    if (!tile.isDock && tile.folderId == null) {
                        AkCommandRow(
                            command = "Pin to Dock",
                            leadingIcon = Icons.Outlined.PushPin,
                            onClick = onMoveToDock,
                        )
                    }

                    if (tile.folderId != null) {
                        AkCommandRow(
                            command = "Move out of Folder",
                            leadingIcon = Icons.Outlined.SwapHoriz,
                            onClick = onMoveOutOfFolder,
                        )
                    } else if (tile.kind != HomeTileKind.FOLDER) {
                        AkCommandRow(
                            command = "Create Folder Here",
                            leadingIcon = Icons.Outlined.CreateNewFolder,
                            onClick = onCreateFolder,
                        )
                    }

                    val targetPages = (0 until (pageCount + 1).coerceAtMost(4))
                        .filter { tile.isDock || it != tile.pageIndex }
                    targetPages.forEach { targetPage ->
                        AkCommandRow(
                            command = "Move to Page ${targetPage + 1}",
                            leadingIcon = Icons.Outlined.SwapHoriz,
                            onClick = { onMoveToPage(targetPage) },
                        )
                    }

                    AkCommandRow(
                        command = if (tile.isLocked) "Unlock Item" else "Lock Item",
                        metaTag = if (tile.isLocked) "UNLOCK" else "LOCK",
                        leadingIcon = Icons.Outlined.Lock,
                        isLockedOrRisky = true,
                        onClick = onToggleLock,
                    )

                    if (tile.kind == HomeTileKind.APP && tile.packageName != null) {
                        AkCommandRow(
                            command = "App Info",
                            leadingIcon = Icons.Outlined.Info,
                            onClick = onAppInfo,
                        )
                        AkCommandRow(
                            command = "Uninstall App",
                            leadingIcon = Icons.Outlined.DeleteSweep,
                            isLockedOrRisky = true,
                            onClick = onUninstallApp,
                        )
                    }

                    AkCommandRow(
                        command = if (tile.kind == HomeTileKind.FOLDER) "Dissolve Folder" else "Remove from Home",
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        isLockedOrRisky = true,
                        onClick = onRemoveFromHome,
                    )
                }
            }
        }
    }
}
