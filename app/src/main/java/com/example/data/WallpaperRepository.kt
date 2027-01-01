package com.example.data

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

const val PREVIEW_WALLPAPER_ID_PREFIX = "preview_"
const val DRAFT_WALLPAPER_ID_PREFIX = "draft_"

class WallpaperRepository(
    private val dao: WallpaperDao,
    private val appliedDao: AppliedWallpaperDao,
    private val collectionDao: CollectionDao,
    private val editConfigDao: WallpaperEditConfigDao,
    private val promptRecipeDao: PromptRecipeDao,
    private val customEditorLookDao: CustomEditorLookDao,
    private val deviceHelper: WallpaperDeviceHelper,
) {
    val allSavedFlow: Flow<List<WallpaperItem>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val promptRecipesFlow: Flow<List<PromptRecipe>> = promptRecipeDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val customEditorLooksFlow: Flow<List<CustomEditorLook>> = customEditorLookDao.observeAll().map { entities ->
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
        titleOverride: String? = null,
        isDailyFresh: Boolean = false,
    ): WallpaperItem {
        val item = buildGeneratedWallpaper(
            idPrefix = "gen",
            bitmap = bitmap,
            prompt = prompt,
            style = style,
            aspect = aspect,
            resolution = resolution,
            titleOverride = titleOverride,
            isDailyFresh = isDailyFresh,
        )
        dao.upsert(item.toEntity())
        return item
    }

    suspend fun createPreviewWallpaper(
        bitmap: Bitmap,
        prompt: String,
        style: WallpaperStyle,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        titleOverride: String? = null,
    ): WallpaperItem = buildGeneratedWallpaper(
        idPrefix = PREVIEW_WALLPAPER_ID_PREFIX.removeSuffix("_"),
        bitmap = bitmap,
        prompt = prompt,
        style = style,
        aspect = aspect,
        resolution = resolution,
        titleOverride = titleOverride,
        isDailyFresh = false,
    )

    suspend fun createDraftWallpaper(
        bitmap: Bitmap,
        prompt: String,
        style: WallpaperStyle,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        titleOverride: String? = null,
        isDailyFresh: Boolean = false,
    ): WallpaperItem = buildGeneratedWallpaper(
        idPrefix = DRAFT_WALLPAPER_ID_PREFIX.removeSuffix("_"),
        bitmap = bitmap,
        prompt = prompt,
        style = style,
        aspect = aspect,
        resolution = resolution,
        titleOverride = titleOverride,
        isDailyFresh = isDailyFresh,
    )

    suspend fun isWallpaperSaved(id: String): Boolean = dao.getById(id) != null

    suspend fun ensureWallpaperSaved(item: WallpaperItem): WallpaperItem {
        val existing = dao.getById(item.id)
        if (existing != null) return existing.toDomain()
        dao.upsert(item.toEntity())
        return item
    }

    private suspend fun buildGeneratedWallpaper(
        idPrefix: String,
        bitmap: Bitmap,
        prompt: String,
        style: WallpaperStyle,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        titleOverride: String?,
        isDailyFresh: Boolean,
    ): WallpaperItem {
        val id = "${idPrefix}_${UUID.randomUUID().toString().take(12)}"
        val file = deviceHelper.saveInternalBitmap(id, bitmap)
        val title = titleOverride?.trim()?.takeIf { it.isNotEmpty() } ?: deriveTitle(prompt)
        return WallpaperItem(
            id = id,
            title = title,
            prompt = prompt.trim(),
            style = style.displayName,
            aspectRatio = aspect.label,
            resolution = resolution.label,
            localPath = file.absolutePath,
            isFavorite = false,
            isUserGenerated = true,
            isDailyFresh = isDailyFresh,
            width = bitmap.width,
            height = bitmap.height,
            createdAt = System.currentTimeMillis(),
        )
    }

    suspend fun ensureStarterRecipes() {
        if (promptRecipeDao.count() > 0) return
        val now = System.currentTimeMillis()
        val starters = listOf(
            PromptRecipeEntity(
                id = "recipe_starter_glass",
                name = "Obsidian Refraction",
                promptMode = PromptMode.CUSTOM.name,
                promptText = "Sculpted translucent smoked glass ribbons floating over pure obsidian black, delicate electric violet and cyan caustic light refractions, generous calm space near the top clock zone",
                styleName = WallpaperStyle.OLED_DARK.name,
                negativePresetsCsv = "${NegativePromptPreset.NO_TEXT.name},${NegativePromptPreset.NO_BLUR.name},${NegativePromptPreset.MINIMAL_CLUTTER.name}",
                customNegative = "",
                createdAt = now,
            ),
            PromptRecipeEntity(
                id = "recipe_starter_morning",
                name = "Morning Alpine Mist",
                promptMode = PromptMode.CUSTOM.name,
                promptText = "Serene snow-dusted dolomite peaks emerging above soft pearl valley fog at golden sunrise, clean atmospheric sky in upper third, fine medium format film grain",
                styleName = WallpaperStyle.EDITORIAL_PHOTO.name,
                negativePresetsCsv = "${NegativePromptPreset.NO_TEXT.name},${NegativePromptPreset.NO_PEOPLE.name}",
                customNegative = "",
                createdAt = now - 1_000L,
            ),
            PromptRecipeEntity(
                id = "recipe_starter_arch",
                name = "Travertine Daylight",
                promptMode = PromptMode.CUSTOM.name,
                promptText = "Minimalist warm travertine architectural arches casting crisp diagonal golden hour shadows beside a tranquil turquoise reflection pool",
                styleName = WallpaperStyle.ARCHITECTURE.name,
                negativePresetsCsv = "${NegativePromptPreset.NO_TEXT.name},${NegativePromptPreset.NO_PEOPLE.name},${NegativePromptPreset.CLEAN_EDGES.name}",
                customNegative = "",
                createdAt = now - 2_000L,
            ),
        )
        starters.forEach { promptRecipeDao.upsert(it) }
    }

    suspend fun savePromptRecipe(
        name: String,
        promptMode: PromptMode,
        promptText: String,
        style: WallpaperStyle,
        negativePresets: Set<NegativePromptPreset>,
        customNegative: String,
    ): PromptRecipe {
        val entity = PromptRecipeEntity(
            id = "recipe_${UUID.randomUUID().toString().take(10)}",
            name = name.trim().ifBlank { "Untitled Recipe" },
            promptMode = promptMode.name,
            promptText = promptText.trim(),
            styleName = style.name,
            negativePresetsCsv = negativePresets.joinToString(",") { it.name },
            customNegative = customNegative.trim(),
            createdAt = System.currentTimeMillis(),
        )
        promptRecipeDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun deletePromptRecipe(id: String) {
        promptRecipeDao.deleteById(id)
    }

    suspend fun saveImportedPhoto(
        bitmap: Bitmap,
        title: String? = null,
    ): WallpaperItem {
        val id = "imp_${UUID.randomUUID().toString().take(12)}"
        val file = deviceHelper.saveInternalBitmap(id, bitmap)
        val aspect = when {
            bitmap.height > bitmap.width * 1.45f -> WallpaperAspect.PORTRAIT_9_16.label
            bitmap.height > bitmap.width * 1.15f -> WallpaperAspect.PORTRAIT_3_4.label
            bitmap.width > bitmap.height * 1.25f -> WallpaperAspect.LANDSCAPE_16_9.label
            else -> WallpaperAspect.SQUARE_1_1.label
        }
        val resolution = when {
            maxOf(bitmap.width, bitmap.height) >= 2800 -> "4K"
            maxOf(bitmap.width, bitmap.height) >= 1400 -> "2K"
            else -> "HD"
        }
        val item = WallpaperItem(
            id = id,
            title = title?.trim()?.takeIf { it.isNotEmpty() } ?: "Imported Photo",
            prompt = "Imported from your device gallery",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = aspect,
            resolution = resolution,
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

    suspend fun setFavoritesBatch(items: List<WallpaperItem>, favorite: Boolean) {
        for (item in items) {
            val existing = dao.getById(item.id)
            if (existing != null) {
                dao.setFavorite(item.id, favorite)
            } else if (favorite) {
                dao.upsert(item.toEntity(favoriteOverride = true))
            }
        }
    }

    suspend fun addItemsToCollection(collectionId: String, items: List<WallpaperItem>) {
        val now = System.currentTimeMillis()
        items.forEachIndexed { index, item ->
            if (dao.getById(item.id) == null) {
                dao.upsert(item.toEntity())
            }
            if (collectionDao.contains(collectionId, item.id) == 0) {
                collectionDao.insertCrossRef(
                    WallpaperCollectionCrossRef(
                        collectionId = collectionId,
                        wallpaperId = item.id,
                        addedAt = now + index,
                    ),
                )
            }
        }
    }

    suspend fun removeItemsFromCollection(collectionId: String, items: List<WallpaperItem>) {
        items.forEach { item ->
            collectionDao.deleteCrossRef(collectionId, item.id)
        }
    }

    suspend fun removeItemFromCollection(collectionId: String, itemId: String) {
        collectionDao.deleteCrossRef(collectionId, itemId)
    }

    suspend fun deleteGenerated(item: WallpaperItem) {
        if (!item.isUserGenerated) {
            dao.setFavorite(item.id, false)
            return
        }
        dao.deleteById(item.id)
        deviceHelper.deleteInternalFile(item.localPath)
    }

    suspend fun deleteWallpapersBatch(items: List<WallpaperItem>) {
        for (item in items) {
            deleteGenerated(item)
        }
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

    suspend fun saveCustomEditorLook(name: String, params: WallpaperEditParams): CustomEditorLook {
        val id = "look_${UUID.randomUUID().toString().take(10)}"
        val look = params.toCustomEditorLook(id = id, name = name)
        customEditorLookDao.upsert(look.toEntity())
        return look
    }

    suspend fun deleteCustomEditorLook(id: String) {
        customEditorLookDao.deleteById(id)
    }

    suspend fun applyCustomLookToCollection(collectionId: String, look: CustomEditorLook): Int {
        val members = collectionDao.getWallpaperIdsInCollection(collectionId)
        for (wallpaperId in members) {
            val existing = editConfigDao.getById(wallpaperId)?.toParams() ?: WallpaperEditParams()
            val updated = existing.withCustomLook(look)
            editConfigDao.upsert(updated.toEntity(wallpaperId))
        }
        return members.size
    }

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

    suspend fun pruneDailyFreshWallpapers(
        keepLatest: Int = DAILY_FRESH_KEEP_LATEST,
        protectedIds: Set<String> = emptySet(),
    ): Int {
        val dailyFresh = dao.getDailyFreshSnapshot()
        val keptByCount = dailyFresh.take(keepLatest.coerceAtLeast(0)).map { it.id }.toSet()
        val keptInCollections = collectionDao.getAllCrossRefsSnapshot().map { it.wallpaperId }.toSet()
        val toDelete = dailyFresh.filterNot { entity ->
            entity.isFavorite ||
                entity.id in keptByCount ||
                entity.id in protectedIds ||
                entity.id in keptInCollections
        }
        toDelete.forEach { entity ->
            dao.deleteById(entity.id)
            appliedDao.deleteForWallpaper(entity.id)
            editConfigDao.deleteById(entity.id)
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
