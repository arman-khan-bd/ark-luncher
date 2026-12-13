package com.ak.launcher.feature.home.shared

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind

object TileVisuals {
    fun iconFor(tile: HomeTileEntity): ImageVector {
        if (tile.kind == HomeTileKind.FOLDER) return Icons.Outlined.Folder
        if (tile.kind == HomeTileKind.APP) return Icons.Outlined.Apps
        return when (tile.commandId) {
            "apps" -> Icons.Outlined.Apps
            "open" -> Icons.AutoMirrored.Outlined.Launch
            "call" -> Icons.Outlined.Call
            "widgets" -> Icons.Outlined.Widgets
            "settings" -> Icons.Outlined.Settings
            "wifi" -> Icons.Outlined.Wifi
            "bluetooth" -> Icons.Outlined.Bluetooth
            "torch" -> Icons.Outlined.FlashlightOn
            "lock_apps" -> Icons.Outlined.Lock
            "clear" -> Icons.Outlined.DeleteSweep
            "locate me" -> Icons.Outlined.MyLocation
            "power" -> Icons.Outlined.PowerSettingsNew
            else -> Icons.Outlined.Terminal
        }
    }

    fun subTagFor(tile: HomeTileEntity, torchEnabled: Boolean, appLockArmed: Boolean): String {
        if (tile.isLocked) return "LOCK"
        return when (tile.kind) {
            HomeTileKind.FOLDER -> "DIR"
            HomeTileKind.APP -> "APP"
            HomeTileKind.COMMAND -> when (tile.commandId) {
                "torch" -> if (torchEnabled) "ON" else "OFF"
                "lock_apps" -> if (appLockArmed) "ARMED" else "SEC"
                "power" -> "PWR"
                else -> "CMD"
            }
            else -> "SYS"
        }
    }

    fun isRisky(tile: HomeTileEntity): Boolean {
        return tile.isLocked || tile.commandId == "lock_apps" || tile.commandId == "power"
    }
}
