package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PromptRecipeDao {
    @Query("SELECT * FROM prompt_recipes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PromptRecipeEntity>>

    @Query("SELECT * FROM prompt_recipes ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<PromptRecipeEntity>

    @Query("SELECT COUNT(*) FROM prompt_recipes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: PromptRecipeEntity)

    @Query("DELETE FROM prompt_recipes WHERE id = :id")
    suspend fun deleteById(id: String)
}
