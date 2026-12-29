package com.example.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class CollectionPackExportSummary(
    val collectionName: String,
    val wallpaperCount: Int,
    val imageCount: Int,
)

data class CollectionPackImportSummary(
    val collectionId: String,
    val collectionName: String,
    val wallpapersAdded: Int,
    val wallpapersReused: Int,
    val imagesRestored: Int,
    val editConfigsRestored: Int,
) {
    val wallpaperCount: Int get() = wallpapersAdded + wallpapersReused
}

object CollectionPackManager {
    private const val MANIFEST_NAME = "tinta_collection_pack.json"
    private const val IMAGES_DIR = "images/"
    private const val FORMAT_NAME = "tinta_collection_pack"
    private const val FORMAT_VERSION = 1
    private const val MAX_ENTRIES = 1_000
    private const val MAX_MANIFEST_BYTES = 2 * 1024 * 1024
    private const val MAX_IMAGE_BYTES = 64 * 1024 * 1024
    private val ID_REGEX = Regex("[A-Za-z0-9_\\-]+")

    suspend fun exportCollectionPack(
        context: Context,
        destUri: Uri,
        collectionId: String,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<CollectionPackExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: throw IllegalStateException("Could not open collection pack destination.")
            out.use { stream ->
                writeCollectionPackZip(
                    out = stream,
                    collectionId = collectionId,
                    db = db,
                    deviceHelper = deviceHelper,
                )
            }
        }
    }

    suspend fun exportCollectionPackToFile(
        destFile: File,
        collectionId: String,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<CollectionPackExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            destFile.parentFile?.mkdirs()
            FileOutputStream(destFile).use { stream ->
                writeCollectionPackZip(
                    out = stream,
                    collectionId = collectionId,
                    db = db,
                    deviceHelper = deviceHelper,
                )
            }
        }
    }

    suspend fun importCollectionPack(
        context: Context,
        sourceUri: Uri,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<CollectionPackImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Could not open collection pack file.")
            input.use { stream ->
                importCollectionPackStream(
                    input = stream,
                    tempRoot = context.cacheDir,
                    db = db,
                    deviceHelper = deviceHelper,
                )
            }
        }
    }

    suspend fun importCollectionPackFromFile(
        context: Context,
        sourceFile: File,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<CollectionPackImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            FileInputStream(sourceFile).use { stream ->
                importCollectionPackStream(
                    input = stream,
                    tempRoot = context.cacheDir,
                    db = db,
                    deviceHelper = deviceHelper,
                )
            }
        }
    }

    private suspend fun writeCollectionPackZip(
        out: OutputStream,
        collectionId: String,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): CollectionPackExportSummary {
        val collectionDao = db.collectionDao()
        val collection = collectionDao.getAllCollectionsSnapshot()
            .firstOrNull { it.id == collectionId }
            ?: throw IllegalStateException("Collection not found.")
        val crossRefs = collectionDao.getAllCrossRefsSnapshot()
            .filter { it.collectionId == collectionId }
            .sortedWith(compareBy<WallpaperCollectionCrossRef> { it.addedAt }.thenBy { it.wallpaperId })
        val savedById = db.wallpaperDao().getAllSnapshot().associateBy { it.id }
        val curatedById = CuratedCatalog.starterWallpapers.associateBy { it.id }
        val itemsById = buildMap {
            curatedById.forEach { (id, item) -> put(id, item) }
            savedById.forEach { (id, entity) -> put(id, entity.toDomain()) }
        }
        val members = crossRefs.mapNotNull { ref ->
            itemsById[ref.wallpaperId]?.let { item -> ref to item }
        }
        val items = members.map { it.second }.distinctBy { it.id }
        val itemIds = items.map { it.id }.toSet()
        val editConfigs = db.editConfigDao().getAllSnapshot().filter { it.wallpaperId in itemIds }
        val wallsDirPath = deviceHelper.wallpapersDir.canonicalPath

        fun canProvideImage(item: WallpaperItem): Boolean {
            val localPath = item.localPath
            if (localPath.isNullOrBlank()) return false
            val file = File(localPath)
            return file.exists() && file.canonicalPath.startsWith(wallsDirPath)
        }

        val manifest = JSONObject().apply {
            put("format", FORMAT_NAME)
            put("version", FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put(
                "collection",
                JSONObject()
                    .put("name", collection.name)
                    .put("createdAt", collection.createdAt),
            )
            put(
                "wallpapers",
                JSONArray().apply {
                    items.forEach { item ->
                        put(
                            JSONObject().apply {
                                put("id", item.id)
                                put("title", item.title)
                                put("prompt", item.prompt)
                                put("style", item.style)
                                put("aspectRatio", item.aspectRatio)
                                put("resolution", item.resolution)
                                put("isUserGenerated", item.isUserGenerated)
                                put("width", item.width)
                                put("height", item.height)
                                put("createdAt", item.createdAt)
                                put("hasFile", canProvideImage(item))
                            },
                        )
                    }
                },
            )
            put(
                "members",
                JSONArray().apply {
                    members.forEach { (ref, _) ->
                        put(
                            JSONObject()
                                .put("wallpaperId", ref.wallpaperId)
                                .put("addedAt", ref.addedAt),
                        )
                    }
                },
            )
            put(
                "editConfigs",
                JSONArray().apply {
                    editConfigs.forEach { put(it.toPackJson()) }
                },
            )
        }

        var imageCount = 0
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_NAME))
            zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            items.forEach { item ->
                if (!canProvideImage(item)) return@forEach
                val localPath = item.localPath
                val localFile = localPath?.let(::File)
                val insideWallpapersDir = localFile != null &&
                    localFile.exists() &&
                    localFile.canonicalPath.startsWith(wallsDirPath)
                if (insideWallpapersDir) {
                    zip.putNextEntry(ZipEntry("$IMAGES_DIR${item.id}.png"))
                    localFile.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                    imageCount++
                }
            }
        }

        return CollectionPackExportSummary(
            collectionName = collection.name,
            wallpaperCount = items.size,
            imageCount = imageCount,
        )
    }

    private suspend fun importCollectionPackStream(
        input: InputStream,
        tempRoot: File,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): CollectionPackImportSummary {
        val tempDir = File(tempRoot, "collection_pack_import_${UUID.randomUUID().toString().take(10)}")
        tempDir.mkdirs()
        val newlyCreatedFiles = mutableListOf<File>()
        try {
            var manifestText: String? = null
            var entryCount = 0
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_ENTRIES) {
                        throw IllegalArgumentException("Collection pack contains too many files.")
                    }
                    val name = entry.name
                    if (!entry.isDirectory) {
                        when {
                            name == MANIFEST_NAME -> {
                                manifestText = readEntryText(zip, MAX_MANIFEST_BYTES)
                            }
                            name.startsWith(IMAGES_DIR) && name.endsWith(".png") -> {
                                val id = name.removePrefix(IMAGES_DIR).removeSuffix(".png")
                                if (id.matches(ID_REGEX)) {
                                    val tempFile = File(tempDir, "$id.png")
                                    FileOutputStream(tempFile).use { out ->
                                        copyEntryWithLimit(
                                            input = zip,
                                            output = out,
                                            maxBytes = MAX_IMAGE_BYTES,
                                            label = "image $id",
                                        )
                                    }
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawManifest = manifestText
                ?: throw IllegalArgumentException("Collection pack is missing $MANIFEST_NAME.")
            val root = JSONObject(rawManifest)
            if (root.optString("format") != FORMAT_NAME) {
                throw IllegalArgumentException("Select a valid Tinta collection pack file.")
            }
            val version = root.optInt("version", 0)
            if (version != FORMAT_VERSION) {
                throw IllegalArgumentException("Unsupported collection pack version ($version).")
            }
            val collectionJson = root.optJSONObject("collection")
                ?: throw IllegalArgumentException("Collection pack is missing collection details.")
            val rawName = collectionJson.optString("name").trim()
            if (rawName.isEmpty()) {
                throw IllegalArgumentException("Collection pack has no collection name.")
            }

            val wallpaperEntries = parsePackWallpapers(root.optJSONArray("wallpapers"))
            if (wallpaperEntries.isEmpty()) {
                throw IllegalArgumentException("Collection pack contains no wallpapers.")
            }
            val packedIds = wallpaperEntries.map { it.id }.toSet()
            val memberEntries = parsePackMembers(root.optJSONArray("members"), packedIds)
            val editConfigsById = parsePackEditConfigs(root.optJSONArray("editConfigs"), packedIds)

            val existingIds = db.wallpaperDao().getAllSnapshot().map { it.id }.toSet()
            val restoredPaths = mutableMapOf<String, String?>()
            wallpaperEntries.forEach { entry ->
                val tempImage = File(tempDir, "${entry.id}.png")
                if (entry.id !in existingIds && tempImage.exists() && tempImage.length() > 0L) {
                    val target = File(deviceHelper.wallpapersDir, "${entry.id}.png")
                    val existedBefore = target.exists()
                    tempImage.inputStream().use { source ->
                        FileOutputStream(target).use { dest -> source.copyTo(dest) }
                    }
                    restoredPaths[entry.id] = target.absolutePath
                    if (!existedBefore) newlyCreatedFiles += target
                } else {
                    restoredPaths[entry.id] = null
                }
            }

            val existingCollectionNames = db.collectionDao().getAllCollectionsSnapshot()
                .map { it.name }
                .toSet()
            val collectionName = uniqueCollectionName(rawName, existingCollectionNames)
            val newCollectionId = "col_${UUID.randomUUID().toString().take(10)}"
            var added = 0
            var reused = 0
            var editsRestored = 0
            var restoredImages = 0

            try {
                db.withTransaction {
                    val restoredIds = mutableSetOf<String>()
                    wallpaperEntries.forEach { entry ->
                        val existing = db.wallpaperDao().getById(entry.id)
                        if (existing != null) {
                            reused++
                            restoredIds += entry.id
                            return@forEach
                        }
                        val localPath = restoredPaths[entry.id]
                        val isCurated = CuratedCatalog.drawableResForId(entry.id) != null
                        if (localPath == null && !isCurated) {
                            return@forEach
                        }
                        val entity = WallpaperEntity(
                            id = entry.id,
                            title = entry.title,
                            prompt = entry.prompt,
                            style = entry.style,
                            aspectRatio = entry.aspectRatio,
                            resolution = entry.resolution,
                            localPath = localPath,
                            isFavorite = false,
                            isUserGenerated = localPath != null && !isCurated,
                            isDailyFresh = false,
                            width = entry.width,
                            height = entry.height,
                            createdAt = entry.createdAt,
                        )
                        db.wallpaperDao().upsert(entity)
                        added++
                        restoredIds += entry.id
                        if (localPath != null) restoredImages++

                        val editConfig = editConfigsById[entry.id]
                        if (editConfig != null && db.editConfigDao().getById(entry.id) == null) {
                            db.editConfigDao().upsert(editConfig)
                            editsRestored++
                        }
                    }

                    db.collectionDao().insertCollection(
                        CollectionEntity(
                            id = newCollectionId,
                            name = collectionName,
                            createdAt = System.currentTimeMillis(),
                        ),
                    )

                    val now = System.currentTimeMillis()
                    memberEntries.forEachIndexed { index, member ->
                        if (member.wallpaperId !in restoredIds) return@forEachIndexed
                        db.collectionDao().insertCrossRef(
                            WallpaperCollectionCrossRef(
                                collectionId = newCollectionId,
                                wallpaperId = member.wallpaperId,
                                addedAt = if (member.addedAt > 0L) member.addedAt else now + index,
                            ),
                        )
                    }
                }
            } catch (error: Throwable) {
                newlyCreatedFiles.forEach { runCatching { it.delete() } }
                throw error
            }

            return CollectionPackImportSummary(
                collectionId = newCollectionId,
                collectionName = collectionName,
                wallpapersAdded = added,
                wallpapersReused = reused,
                imagesRestored = restoredImages,
                editConfigsRestored = editsRestored,
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private data class PackWallpaper(
        val id: String,
        val title: String,
        val prompt: String,
        val style: String,
        val aspectRatio: String,
        val resolution: String,
        val width: Int,
        val height: Int,
        val createdAt: Long,
    )

    private data class PackMember(
        val wallpaperId: String,
        val addedAt: Long,
    )

    private fun parsePackWallpapers(array: JSONArray?): List<PackWallpaper> {
        if (array == null) return emptyList()
        val seen = mutableSetOf<String>()
        return buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val id = obj.optString("id").trim()
                if (!id.matches(ID_REGEX) || !seen.add(id)) continue
                add(
                    PackWallpaper(
                        id = id,
                        title = obj.optString("title", "Wallpaper").trim().takeIf { it.isNotEmpty() } ?: "Wallpaper",
                        prompt = obj.optString("prompt", ""),
                        style = obj.optString("style", WallpaperStyle.ABSTRACT_3D.displayName),
                        aspectRatio = obj.optString("aspectRatio", "9:16"),
                        resolution = obj.optString("resolution", "2K"),
                        width = obj.optInt("width", 0).coerceAtLeast(0),
                        height = obj.optInt("height", 0).coerceAtLeast(0),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    ),
                )
            }
        }
    }

    private fun parsePackMembers(
        array: JSONArray?,
        packedIds: Set<String>,
    ): List<PackMember> {
        if (array == null) return packedIds.map { PackMember(it, 0L) }
        val seen = mutableSetOf<String>()
        return buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val id = obj.optString("wallpaperId").trim()
                if (id in packedIds && seen.add(id)) {
                    add(PackMember(id, obj.optLong("addedAt", 0L)))
                }
            }
        }
    }

    private fun parsePackEditConfigs(
        array: JSONArray?,
        packedIds: Set<String>,
    ): Map<String, WallpaperEditConfigEntity> {
        if (array == null) return emptyMap()
        val result = linkedMapOf<String, WallpaperEditConfigEntity>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val wallpaperId = obj.optString("wallpaperId").trim()
            if (wallpaperId !in packedIds) continue
            result[wallpaperId] = WallpaperEditConfigEntity(
                wallpaperId = wallpaperId,
                scale = obj.optDouble("scale", 1.0).toFloat(),
                offsetXFraction = obj.optDouble("offsetXFraction", 0.0).toFloat(),
                offsetYFraction = obj.optDouble("offsetYFraction", 0.0).toFloat(),
                cropAlignment = obj.optString("cropAlignment", CropAlignment.CENTER.name),
                rotationDegrees = obj.optInt("rotationDegrees", 0),
                flipHorizontal = obj.optBoolean("flipHorizontal", false),
                dimAlpha = obj.optDouble("dimAlpha", 0.0).toFloat(),
                blurRadius = obj.optInt("blurRadius", 0),
                brightness = obj.optDouble("brightness", 0.0).toFloat(),
                contrast = obj.optDouble("contrast", 1.0).toFloat(),
                saturation = obj.optDouble("saturation", 1.0).toFloat(),
                warmth = obj.optDouble("warmth", 0.0).toFloat(),
                vignette = obj.optDouble("vignette", 0.0).toFloat(),
                grain = obj.optDouble("grain", 0.0).toFloat(),
                topScrimAlpha = obj.optDouble("topScrimAlpha", 0.0).toFloat(),
                bottomScrimAlpha = obj.optDouble("bottomScrimAlpha", 0.0).toFloat(),
                oledBlackBoost = obj.optDouble("oledBlackBoost", 0.0).toFloat(),
                sharpness = obj.optDouble("sharpness", 0.0).toFloat(),
                deband = obj.optDouble("deband", 0.0).toFloat(),
                presetName = obj.optString("presetName", WallpaperFilterPreset.ORIGINAL.name),
            )
        }
        return result
    }

    private fun WallpaperEditConfigEntity.toPackJson(): JSONObject = JSONObject()
        .put("wallpaperId", wallpaperId)
        .put("scale", scale.toDouble())
        .put("offsetXFraction", offsetXFraction.toDouble())
        .put("offsetYFraction", offsetYFraction.toDouble())
        .put("cropAlignment", cropAlignment)
        .put("rotationDegrees", rotationDegrees)
        .put("flipHorizontal", flipHorizontal)
        .put("dimAlpha", dimAlpha.toDouble())
        .put("blurRadius", blurRadius)
        .put("brightness", brightness.toDouble())
        .put("contrast", contrast.toDouble())
        .put("saturation", saturation.toDouble())
        .put("warmth", warmth.toDouble())
        .put("vignette", vignette.toDouble())
        .put("grain", grain.toDouble())
        .put("topScrimAlpha", topScrimAlpha.toDouble())
        .put("bottomScrimAlpha", bottomScrimAlpha.toDouble())
        .put("oledBlackBoost", oledBlackBoost.toDouble())
        .put("sharpness", sharpness.toDouble())
        .put("deband", deband.toDouble())
        .put("presetName", presetName)

    private fun uniqueCollectionName(base: String, existing: Set<String>): String {
        val trimmed = base.trim().take(40).ifEmpty { "Imported Collection" }
        if (trimmed !in existing) return trimmed
        val imported = "$trimmed (Imported)"
        if (imported !in existing) return imported
        var index = 2
        while ("$trimmed (Imported $index)" in existing) index++
        return "$trimmed (Imported $index)"
    }

    private fun readEntryText(input: InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        copyEntryWithLimit(input, output, maxBytes, "manifest")
        return output.toString(Charsets.UTF_8.name())
    }

    private fun copyEntryWithLimit(
        input: InputStream,
        output: OutputStream,
        maxBytes: Int,
        label: String,
    ) {
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Collection pack $label is too large.")
            }
            output.write(buffer, 0, read)
        }
    }
}
