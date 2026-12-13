package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_notification_rules")
data class AppNotificationRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isPinned: Boolean,
    val isHidden: Boolean,
    val updatedAtMs: Long,
)
