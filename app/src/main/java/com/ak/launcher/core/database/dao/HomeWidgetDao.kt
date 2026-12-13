package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ak.launcher.core.database.entity.HomeWidgetEntity
import com.ak.launcher.core.database.entity.QuickNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeWidgetDao {
    @Query("SELECT * FROM home_widgets ORDER BY sortOrder ASC")
    fun observeWidgets(): Flow<List<HomeWidgetEntity>>

    @Query("SELECT * FROM home_widgets ORDER BY sortOrder ASC")
    suspend fun getWidgetsOnce(): List<HomeWidgetEntity>

    @Query("SELECT COUNT(*) FROM home_widgets")
    suspend fun countWidgets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidgets(widgets: List<HomeWidgetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWidget(widget: HomeWidgetEntity)

    @Query("DELETE FROM home_widgets WHERE id = :id")
    suspend fun deleteWidget(id: String)

    @Query("SELECT * FROM quick_notes WHERE id = 1 LIMIT 1")
    fun observeQuickNote(): Flow<QuickNoteEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveQuickNote(note: QuickNoteEntity)
}
