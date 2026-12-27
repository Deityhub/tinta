package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WallpaperDao {
    @Query("SELECT * FROM wallpapers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE isUserGenerated = 1 ORDER BY createdAt DESC")
    fun observeGenerated(): Flow<List<WallpaperEntity>>

    @Query("SELECT * FROM wallpapers WHERE isDailyFresh = 1 ORDER BY createdAt DESC")
    suspend fun getDailyFreshSnapshot(): List<WallpaperEntity>

    @Query("SELECT * FROM wallpapers ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<WallpaperEntity>

    @Query("SELECT * FROM wallpapers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WallpaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WallpaperEntity)

    @Query("UPDATE wallpapers SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("DELETE FROM wallpapers WHERE id = :id")
    suspend fun deleteById(id: String)
}
