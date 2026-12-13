package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_history")
data class NotificationHistoryEntity(
    @PrimaryKey val historyKey: String,
    val notificationKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val subText: String,
    val bodyText: String,
    val isConversation: Boolean,
    val isOngoing: Boolean,
    val isSilent: Boolean,
    val postedAtMs: Long,
    val updatedAtMs: Long,
    val removedAtMs: Long,
    val status: String,
)
