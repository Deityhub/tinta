package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperEditConfigDao {
    @Query("SELECT * FROM wallpaper_edit_configs")
    fun observeAll(): Flow<List<WallpaperEditConfigEntity>>

    @Query("SELECT * FROM wallpaper_edit_configs")
    suspend fun getAllSnapshot(): List<WallpaperEditConfigEntity>

    @Query("SELECT * FROM wallpaper_edit_configs WHERE wallpaperId = :wallpaperId LIMIT 1")
    suspend fun getById(wallpaperId: String): WallpaperEditConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WallpaperEditConfigEntity)

    @Query("DELETE FROM wallpaper_edit_configs WHERE wallpaperId = :wallpaperId")
    suspend fun deleteById(wallpaperId: String)
}
