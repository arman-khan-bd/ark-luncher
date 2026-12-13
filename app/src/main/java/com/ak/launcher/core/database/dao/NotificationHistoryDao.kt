package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.NotificationHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationHistoryDao {
    @Query("SELECT * FROM notification_history ORDER BY updatedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 150): Flow<List<NotificationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<NotificationHistoryEntity>)

    @Query(
        "UPDATE notification_history SET status = :status, removedAtMs = :removedAtMs, updatedAtMs = :removedAtMs " +
            "WHERE notificationKey = :key AND status = 'ACTIVE'",
    )
    suspend fun markStatusByKey(key: String, status: String, removedAtMs: Long)

    @Query(
        "UPDATE notification_history SET status = 'CLEARED', removedAtMs = :nowMs, updatedAtMs = :nowMs " +
            "WHERE status = 'ACTIVE' AND isOngoing = 0",
    )
    suspend fun markActiveClearableCleared(nowMs: Long)

    @Query("DELETE FROM notification_history WHERE historyKey = :historyKey")
    suspend fun deleteByKey(historyKey: String)

    @Query(
        "DELETE FROM notification_history WHERE historyKey NOT IN " +
            "(SELECT historyKey FROM notification_history ORDER BY updatedAtMs DESC LIMIT :keepCount)",
    )
    suspend fun trimOld(keepCount: Int = 250)

    @Query("DELETE FROM notification_history")
    suspend fun clearAll()
}
