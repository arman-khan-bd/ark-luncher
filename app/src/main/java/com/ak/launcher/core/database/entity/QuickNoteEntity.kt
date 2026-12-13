package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "quick_notes")
data class QuickNoteEntity(
    @PrimaryKey val id: Int = 1,
    val content: String,
    val updatedAtEpochMs: Long,
)
