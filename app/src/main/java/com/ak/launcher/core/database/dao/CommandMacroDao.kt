package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.CommandMacroEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommandMacroDao {
    @Query("SELECT * FROM command_macros ORDER BY name ASC")
    fun observeAll(): Flow<List<CommandMacroEntity>>

    @Query("SELECT * FROM command_macros")
    suspend fun getAllOnce(): List<CommandMacroEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(macro: CommandMacroEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(macros: List<CommandMacroEntity>)

    @Query("DELETE FROM command_macros WHERE name = :name")
    suspend fun delete(name: String)

    @Query("DELETE FROM command_macros")
    suspend fun clearAll()
}
