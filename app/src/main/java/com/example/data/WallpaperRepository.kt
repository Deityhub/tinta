package com.example.data

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class WallpaperRepository(
    private val dao: WallpaperDao,
    private val appliedDao: AppliedWallpaperDao,
    private val collectionDao: CollectionDao,
    private val editConfigDao: WallpaperEditConfigDao,
    private val deviceHelper: WallpaperDeviceHelper,
) {
    val allSavedFlow: Flow<List<WallpaperItem>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val editConfigsFlow: Flow<Map<String, WallpaperEditParams>> = editConfigDao.observeAll().map { list ->
        list.associate { it.wallpaperId to it.toParams() }
    }

    val appliedHistoryFlow: Flow<List<AppliedHistoryItem>> = appliedDao.observeHistory().map { list ->
        list.map { it.toHistoryItem() }
    }

    val collectionsSummaryFlow: Flow<List<CollectionSummary>> = combine(
        collectionDao.observeCollections(),
        collectionDao.observeAllCrossRefs(),
        allSavedFlow,
    ) { collections, crossRefs, saved ->
        val itemsById = buildMap<String, WallpaperItem> {
            CuratedCatalog.starterWallpapers.forEach { put(it.id, it) }
            saved.forEach { put(it.id, it) }
        }
        val refsByCollection = crossRefs.groupBy { it.collectionId }
        collections.map { col ->
            val refs = refsByCollection[col.id].orEmpty()
            val ids = refs.map { it.wallpaperId }.toSet()
            val cover = refs.firstNotNullOfOrNull { itemsById[it.wallpaperId] }
            CollectionSummary(
                id = col.id,
                name = col.name,
                createdAt = col.createdAt,
                wallpaperIds = ids,
                coverItem = cover,
            )
        }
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

    suspend fun recordAppliedWallpaper(item: WallpaperItem, target: WallpaperTarget) {
        appliedDao.insert(
            AppliedWallpaperEntity(
                wallpaperId = item.id,
                target = target.name,
                appliedAt = System.currentTimeMillis(),
                title = item.title,
                prompt = item.prompt,
                style = item.style,
                aspectRatio = item.aspectRatio,
                resolution = item.resolution,
                localPath = item.localPath,
                width = item.width,
                height = item.height,
                isUserGenerated = item.isUserGenerated,
            ),
        )
    }

    suspend fun clearAppliedHistory() {
        appliedDao.clearAll()
    }

    suspend fun createCollection(name: String): String {
        val trimmed = name.trim()
        val id = "col_${UUID.randomUUID().toString().take(10)}"
        collectionDao.insertCollection(
            CollectionEntity(
                id = id,
                name = trimmed,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return id
    }

    suspend fun renameCollection(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            collectionDao.renameCollection(id, trimmed)
        }
    }

    suspend fun deleteCollection(id: String) {
        collectionDao.deleteCollection(id)
    }

    suspend fun toggleItemInCollection(collectionId: String, item: WallpaperItem): Boolean {
        val alreadyIn = collectionDao.contains(collectionId, item.id) > 0
        return if (alreadyIn) {
            collectionDao.deleteCrossRef(collectionId, item.id)
            false
        } else {
            if (dao.getById(item.id) == null) {
                dao.upsert(item.toEntity())
            }
            collectionDao.insertCrossRef(
                WallpaperCollectionCrossRef(
                    collectionId = collectionId,
                    wallpaperId = item.id,
                    addedAt = System.currentTimeMillis(),
                ),
            )
            true
        }
    }

    suspend fun saveEditConfig(wallpaperId: String, params: WallpaperEditParams) {
        if (!params.isModified) {
            editConfigDao.deleteById(wallpaperId)
        } else {
            editConfigDao.upsert(params.toEntity(wallpaperId))
        }
    }

    suspend fun getEditConfig(wallpaperId: String): WallpaperEditParams? =
        editConfigDao.getById(wallpaperId)?.toParams()

    suspend fun saveEditedCopy(source: WallpaperItem, editParams: WallpaperEditParams): WallpaperItem {
        val rendered = deviceHelper.renderEditedBitmap(source, editParams)
        val id = "edit_${UUID.randomUUID().toString().take(12)}"
        val file = deviceHelper.saveInternalBitmap(id, rendered)
        val copyItem = source.copy(
            id = id,
            title = "${source.title} (Edited)",
            localPath = file.absolutePath,
            drawableRes = null,
            isFavorite = false,
            isUserGenerated = true,
            width = rendered.width,
            height = rendered.height,
            createdAt = System.currentTimeMillis(),
        )
        dao.upsert(copyItem.toEntity())
        rendered.recycle()
        return copyItem
    }

    suspend fun deleteUnfavoritedGenerated(): Int {
        val toDelete = dao.getAllSnapshot().filter { it.isUserGenerated && !it.isFavorite }
        toDelete.forEach { entity ->
            dao.deleteById(entity.id)
            deviceHelper.deleteInternalFile(entity.localPath)
        }
        return toDelete.size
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
