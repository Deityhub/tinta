package com.example.data

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class WallpaperRepository(
    private val dao: WallpaperDao,
    private val deviceHelper: WallpaperDeviceHelper,
) {
    val allSavedFlow: Flow<List<WallpaperItem>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val favoritesFlow: Flow<List<WallpaperItem>> = dao.observeFavorites().map { entities ->
        entities.map { it.toDomain() }
    }

    val generatedFlow: Flow<List<WallpaperItem>> = dao.observeGenerated().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun saveGeneratedWallpaper(
        bitmap: Bitmap,
        prompt: String,
        style: WallpaperStyle,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
    ): WallpaperItem {
        val id = "gen_${UUID.randomUUID().toString().take(12)}"
        val file = deviceHelper.saveInternalBitmap(id, bitmap)
        val title = deriveTitle(prompt)
        val item = WallpaperItem(
            id = id,
            title = title,
            prompt = prompt.trim(),
            style = style.displayName,
            aspectRatio = aspect.label,
            resolution = resolution.label,
            localPath = file.absolutePath,
            isFavorite = false,
            isUserGenerated = true,
            width = bitmap.width,
            height = bitmap.height,
            createdAt = System.currentTimeMillis(),
        )
        dao.upsert(item.toEntity())
        return item
    }

    suspend fun toggleFavorite(item: WallpaperItem): Boolean {
        val existing = dao.getById(item.id)
        val newFavorite = !(existing?.isFavorite ?: item.isFavorite)
        if (existing != null) {
            dao.setFavorite(item.id, newFavorite)
        } else {
            dao.upsert(item.toEntity(favoriteOverride = newFavorite))
        }
        return newFavorite
    }

    suspend fun deleteGenerated(item: WallpaperItem) {
        if (!item.isUserGenerated) {
            dao.setFavorite(item.id, false)
            return
        }
        dao.deleteById(item.id)
        deviceHelper.deleteInternalFile(item.localPath)
    }

    private fun deriveTitle(prompt: String): String {
        val cleaned = prompt
            .replace(Regex("[^A-Za-z0-9\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.length > 2 }
            .take(3)
        return if (cleaned.isEmpty()) {
            "Untitled Study"
        } else {
            cleaned.joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
    }
}
