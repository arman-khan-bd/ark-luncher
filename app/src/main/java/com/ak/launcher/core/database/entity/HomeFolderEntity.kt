package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_folders")
data class HomeFolderEntity(
    @PrimaryKey val folderId: String,
    val title: String,
    val pageIndex: Int,
    val positionOrder: Int,
    val isDock: Boolean = false,
)
