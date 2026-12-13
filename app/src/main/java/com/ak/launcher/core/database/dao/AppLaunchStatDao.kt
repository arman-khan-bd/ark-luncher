package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.AppLaunchStatEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLaunchStatDao {
    @Query("SELECT * FROM app_launch_stats ORDER BY lastLaunchedEpochMs DESC LIMIT :limit")
    fun observeRecentApps(limit: Int = 12): Flow<List<AppLaunchStatEntity>>

    @Query("SELECT * FROM app_launch_stats WHERE packageName = :packageName LIMIT 1")
    suspend fun getStat(packageName: String): AppLaunchStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppLaunchStatEntity)

    @Query("DELETE FROM app_launch_stats WHERE packageName = :packageName")
    suspend fun delete(packageName: String)

    @Query("DELETE FROM app_launch_stats")
    suspend fun clearAll()
}
