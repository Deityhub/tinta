package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM wallpaper_collection_cross_ref ORDER BY addedAt DESC")
    fun observeAllCrossRefs(): Flow<List<WallpaperCollectionCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(entity: CollectionEntity)

    @Query("UPDATE collections SET name = :newName WHERE id = :id")
    suspend fun renameCollection(id: String, newName: String)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(ref: WallpaperCollectionCrossRef)

    @Query("DELETE FROM wallpaper_collection_cross_ref WHERE collectionId = :collectionId AND wallpaperId = :wallpaperId")
    suspend fun deleteCrossRef(collectionId: String, wallpaperId: String)

    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    suspend fun getAllCollectionsSnapshot(): List<CollectionEntity>

    @Query("SELECT * FROM wallpaper_collection_cross_ref")
    suspend fun getAllCrossRefsSnapshot(): List<WallpaperCollectionCrossRef>

    @Query("SELECT wallpaperId FROM wallpaper_collection_cross_ref WHERE collectionId = :collectionId ORDER BY addedAt DESC")
    suspend fun getWallpaperIdsInCollection(collectionId: String): List<String>

    @Query("SELECT COUNT(*) FROM wallpaper_collection_cross_ref WHERE collectionId = :collectionId AND wallpaperId = :wallpaperId")
    suspend fun contains(collectionId: String, wallpaperId: String): Int
}
