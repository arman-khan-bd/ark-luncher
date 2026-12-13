package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_macros")
data class CommandMacroEntity(
    @PrimaryKey val name: String,
    val stepsSerialized: String,
    val createdAtEpochMs: Long,
)
