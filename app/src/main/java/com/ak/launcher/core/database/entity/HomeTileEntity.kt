package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

object HomeTileKind {
    const val APP = "APP"
    const val COMMAND = "COMMAND"
    const val FOLDER = "FOLDER"
}

@Entity(tableName = "home_tiles")
data class HomeTileEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val label: String,
    val packageName: String? = null,
    val commandId: String? = null,
    val folderId: String? = null,
    val isDock: Boolean = false,
    val pageIndex: Int = 0,
    val positionOrder: Int = 0,
    val isLocked: Boolean = false,
)
