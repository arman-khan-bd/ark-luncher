package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores non-sensitive user vocabulary on-device only. Never populated during password input.
 */
@Entity(tableName = "learned_words")
data class LearnedWordEntity(
    @PrimaryKey val word: String,
    val usageCount: Int,
    val lastUsedEpochMs: Long,
)
