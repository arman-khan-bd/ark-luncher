package com.ak.launcher.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeLayoutDao {
    @Query("SELECT * FROM home_tiles ORDER BY isDock DESC, pageIndex ASC, positionOrder ASC")
    fun observeAllTiles(): Flow<List<HomeTileEntity>>

    @Query("SELECT * FROM home_tiles")
    suspend fun getAllTilesOnce(): List<HomeTileEntity>

    @Query("SELECT COUNT(*) FROM home_tiles")
    suspend fun countTiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTiles(tiles: List<HomeTileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTile(tile: HomeTileEntity)

    @Query("DELETE FROM home_tiles WHERE id = :tileId")
    suspend fun deleteTile(tileId: String)

    @Query("DELETE FROM home_tiles WHERE packageName = :packageName")
    suspend fun deleteTilesForPackage(packageName: String)

    @Query("UPDATE home_tiles SET label = :newLabel WHERE packageName = :packageName AND kind = 'APP'")
    suspend fun updateAppLabel(packageName: String, newLabel: String)

    @Query("SELECT * FROM home_folders ORDER BY isDock DESC, pageIndex ASC, positionOrder ASC")
    fun observeAllFolders(): Flow<List<HomeFolderEntity>>

    @Query("SELECT * FROM home_folders WHERE folderId = :folderId LIMIT 1")
    suspend fun getFolder(folderId: String): HomeFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: HomeFolderEntity)

    @Query("DELETE FROM home_folders WHERE folderId = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("DELETE FROM home_tiles")
    suspend fun clearTiles()

    @Query("DELETE FROM home_folders")
    suspend fun clearFolders()

    @Transaction
    suspend fun replaceTiles(tiles: List<HomeTileEntity>) {
        upsertTiles(tiles)
    }
}
