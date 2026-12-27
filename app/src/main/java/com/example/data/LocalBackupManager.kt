package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupImportSummary(
    val wallpapersRestored: Int,
    val collectionsRestored: Int,
    val editConfigsRestored: Int,
)

object LocalBackupManager {
    private const val MANIFEST_NAME = "tinta_manifest.json"
    private const val IMAGES_DIR = "images/"

    suspend fun exportBackupZip(
        context: Context,
        destUri: Uri,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val wallpapers = db.wallpaperDao().getAllSnapshot()
            val collections = db.collectionDao().getAllCollectionsSnapshot()
            val crossRefs = db.collectionDao().getAllCrossRefsSnapshot()
            val editConfigs = db.editConfigDao().getAllSnapshot()

            val manifest = JSONObject().apply {
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())

                put(
                    "wallpapers",
                    JSONArray().apply {
                        wallpapers.forEach { w ->
                            put(
                                JSONObject().apply {
                                    put("id", w.id)
                                    put("title", w.title)
                                    put("prompt", w.prompt)
                                    put("style", w.style)
                                    put("aspectRatio", w.aspectRatio)
                                    put("resolution", w.resolution)
                                    put("isFavorite", w.isFavorite)
                                    put("isUserGenerated", w.isUserGenerated)
                                    put("isDailyFresh", w.isDailyFresh)
                                    put("width", w.width)
                                    put("height", w.height)
                                    put("createdAt", w.createdAt)
                                    put("hasFile", !w.localPath.isNullOrBlank() && File(w.localPath).exists())
                                },
                            )
                        }
                    },
                )

                put(
                    "collections",
                    JSONArray().apply {
                        collections.forEach { c ->
                            put(
                                JSONObject().apply {
                                    put("id", c.id)
                                    put("name", c.name)
                                    put("createdAt", c.createdAt)
                                },
                            )
                        }
                    },
                )

                put(
                    "crossRefs",
                    JSONArray().apply {
                        crossRefs.forEach { r ->
                            put(
                                JSONObject().apply {
                                    put("collectionId", r.collectionId)
                                    put("wallpaperId", r.wallpaperId)
                                    put("addedAt", r.addedAt)
                                },
                            )
                        }
                    },
                )

                put(
                    "editConfigs",
                    JSONArray().apply {
                        editConfigs.forEach { e ->
                            put(
                                JSONObject().apply {
                                    put("wallpaperId", e.wallpaperId)
                                    put("scale", e.scale.toDouble())
                                    put("offsetXFraction", e.offsetXFraction.toDouble())
                                    put("offsetYFraction", e.offsetYFraction.toDouble())
                                    put("cropAlignment", e.cropAlignment)
                                    put("rotationDegrees", e.rotationDegrees)
                                    put("flipHorizontal", e.flipHorizontal)
                                    put("dimAlpha", e.dimAlpha.toDouble())
                                    put("blurRadius", e.blurRadius)
                                    put("brightness", e.brightness.toDouble())
                                    put("contrast", e.contrast.toDouble())
                                    put("saturation", e.saturation.toDouble())
                                    put("warmth", e.warmth.toDouble())
                                    put("vignette", e.vignette.toDouble())
                                    put("grain", e.grain.toDouble())
                                    put("topScrimAlpha", e.topScrimAlpha.toDouble())
                                    put("bottomScrimAlpha", e.bottomScrimAlpha.toDouble())
                                    put("oledBlackBoost", e.oledBlackBoost.toDouble())
                                    put("sharpness", e.sharpness.toDouble())
                                    put("deband", e.deband.toDouble())
                                    put("presetName", e.presetName)
                                },
                            )
                        }
                    },
                )
            }

            var fileCount = 0
            val outStream = context.contentResolver.openOutputStream(destUri)
                ?: throw IllegalStateException("Could not open backup destination.")
            ZipOutputStream(outStream).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST_NAME))
                zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                wallpapers.forEach { w ->
                    val path = w.localPath
                    if (!path.isNullOrBlank()) {
                        val file = File(path)
                        if (file.exists() && file.canonicalPath.startsWith(deviceHelper.wallpapersDir.canonicalPath)) {
                            zip.putNextEntry(ZipEntry("$IMAGES_DIR${w.id}.png"))
                            file.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                            fileCount++
                        }
                    }
                }
            }
            fileCount
        }
    }

    suspend fun importBackupZip(
        context: Context,
        sourceUri: Uri,
        db: PrismWallDatabase,
        deviceHelper: WallpaperDeviceHelper,
    ): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Could not open backup file.")

            var manifestText: String? = null
            val restoredFiles = HashMap<String, String>()

            ZipInputStream(inStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory) {
                        if (name == MANIFEST_NAME) {
                            manifestText = zip.readBytes().toString(Charsets.UTF_8)
                        } else if (name.startsWith(IMAGES_DIR) && name.endsWith(".png")) {
                            val id = name.removePrefix(IMAGES_DIR).removeSuffix(".png")
                            if (id.matches(Regex("[A-Za-z0-9_\\-]+"))) {
                                val target = File(deviceHelper.wallpapersDir, "$id.png")
                                FileOutputStream(target).use { out -> zip.copyTo(out) }
                                restoredFiles[id] = target.absolutePath
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawManifest = manifestText
                ?: throw IllegalArgumentException("Backup archive is missing $MANIFEST_NAME.")
            val root = JSONObject(rawManifest)

            var wallpapersRestored = 0
            root.optJSONArray("wallpapers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.getString("id")
                    val localPath = restoredFiles[id]
                    val entity = WallpaperEntity(
                        id = id,
                        title = obj.optString("title", "Restored Wallpaper"),
                        prompt = obj.optString("prompt", ""),
                        style = obj.optString("style", WallpaperStyle.ABSTRACT_3D.displayName),
                        aspectRatio = obj.optString("aspectRatio", "9:16"),
                        resolution = obj.optString("resolution", "2K"),
                        localPath = localPath,
                        isFavorite = obj.optBoolean("isFavorite", false),
                        isUserGenerated = obj.optBoolean("isUserGenerated", localPath != null),
                        isDailyFresh = obj.optBoolean("isDailyFresh", false),
                        width = obj.optInt("width", 0),
                        height = obj.optInt("height", 0),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    )
                    db.wallpaperDao().upsert(entity)
                    wallpapersRestored++
                }
            }

            var collectionsRestored = 0
            root.optJSONArray("collections")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    db.collectionDao().insertCollection(
                        CollectionEntity(
                            id = obj.getString("id"),
                            name = obj.optString("name", "Restored"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        ),
                    )
                    collectionsRestored++
                }
            }

            root.optJSONArray("crossRefs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    db.collectionDao().insertCrossRef(
                        WallpaperCollectionCrossRef(
                            collectionId = obj.getString("collectionId"),
                            wallpaperId = obj.getString("wallpaperId"),
                            addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                        ),
                    )
                }
            }

            var editConfigsRestored = 0
            root.optJSONArray("editConfigs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    db.editConfigDao().upsert(
                        WallpaperEditConfigEntity(
                            wallpaperId = obj.getString("wallpaperId"),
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
                        ),
                    )
                    editConfigsRestored++
                }
            }

            BackupImportSummary(
                wallpapersRestored = wallpapersRestored,
                collectionsRestored = collectionsRestored,
                editConfigsRestored = editConfigsRestored,
            )
        }
    }
}
