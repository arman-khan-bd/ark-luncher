package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey val trigger: String,
    val actionCommand: String,
    val createdAtEpochMs: Long,
)
