package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "prompt_recipes")
data class PromptRecipeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val promptMode: String,
    val promptText: String,
    val styleName: String,
    val negativePresetsCsv: String,
    val customNegative: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class PromptRecipe(
    val id: String,
    val name: String,
    val promptMode: PromptMode,
    val promptText: String,
    val style: WallpaperStyle,
    val negativePresets: Set<NegativePromptPreset>,
    val customNegative: String,
    val createdAt: Long,
)

fun PromptRecipeEntity.toDomain(): PromptRecipe {
    val parsedMode = runCatching { PromptMode.valueOf(promptMode) }.getOrDefault(PromptMode.CUSTOM)
    val parsedStyle = runCatching { WallpaperStyle.valueOf(styleName) }.getOrDefault(WallpaperStyle.ABSTRACT_3D)
    val parsedNegatives = negativePresetsCsv
        .split(",")
        .mapNotNull { token ->
            token.trim().takeIf { it.isNotEmpty() }?.let { name ->
                runCatching { NegativePromptPreset.valueOf(name) }.getOrNull()
            }
        }
        .toSet()
    return PromptRecipe(
        id = id,
        name = name,
        promptMode = parsedMode,
        promptText = promptText,
        style = parsedStyle,
        negativePresets = parsedNegatives,
        customNegative = customNegative,
        createdAt = createdAt,
    )
}
