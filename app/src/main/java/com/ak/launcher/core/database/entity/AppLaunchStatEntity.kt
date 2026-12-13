package com.ak.launcher.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_launch_stats")
data class AppLaunchStatEntity(
    @PrimaryKey val packageName: String,
    val lastLaunchedEpochMs: Long,
    val launchCount: Int,
)
