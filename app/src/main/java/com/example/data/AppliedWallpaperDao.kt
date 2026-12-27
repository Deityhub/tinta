package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppliedWallpaperDao {
    @Query("SELECT * FROM applied_history ORDER BY appliedAt DESC, id DESC LIMIT 60")
    fun observeHistory(): Flow<List<AppliedWallpaperEntity>>

    @Query("SELECT * FROM applied_history ORDER BY appliedAt DESC, id DESC")
    suspend fun getAllSnapshot(): List<AppliedWallpaperEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AppliedWallpaperEntity)

    @Query("DELETE FROM applied_history WHERE wallpaperId = :wallpaperId")
    suspend fun deleteForWallpaper(wallpaperId: String)

    @Query("DELETE FROM applied_history")
    suspend fun clearAll()
}
