package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomEditorLookDao {
    @Query("SELECT * FROM custom_editor_looks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomEditorLookEntity>>

    @Query("SELECT * FROM custom_editor_looks ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<CustomEditorLookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomEditorLookEntity)

    @Query("DELETE FROM custom_editor_looks WHERE id = :id")
    suspend fun deleteById(id: String)
}
