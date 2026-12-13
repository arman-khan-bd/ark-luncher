package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.LearnedWordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LearnedWordDao {
    @Query("SELECT * FROM learned_words WHERE word LIKE :prefix || '%' ORDER BY usageCount DESC, lastUsedEpochMs DESC LIMIT :limit")
    fun suggestByPrefix(prefix: String, limit: Int = 6): Flow<List<LearnedWordEntity>>

    @Query("SELECT * FROM learned_words WHERE word = :word LIMIT 1")
    suspend fun getWord(word: String): LearnedWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnedWordEntity)

    @Query("DELETE FROM learned_words")
    suspend fun clearAll()
}
