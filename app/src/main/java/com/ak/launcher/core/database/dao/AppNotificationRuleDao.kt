package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.AppNotificationRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppNotificationRuleDao {
    @Query("SELECT * FROM app_notification_rules ORDER BY isPinned DESC, appName ASC")
    fun observeAll(): Flow<List<AppNotificationRuleEntity>>

    @Query("SELECT * FROM app_notification_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRule(packageName: String): AppNotificationRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppNotificationRuleEntity)

    @Query("DELETE FROM app_notification_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("UPDATE app_notification_rules SET isHidden = 0")
    suspend fun unhideAll()

    @Query("DELETE FROM app_notification_rules")
    suspend fun clearAll()
}
