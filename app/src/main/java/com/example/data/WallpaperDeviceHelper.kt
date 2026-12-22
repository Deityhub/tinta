package com.example.data

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.WindowManager
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max

private const val TAG = "WallpaperDeviceHelper"
private const val MAX_IMPORT_DIMENSION = 1600

data class StorageStats(
    val generatedCount: Int = 0,
    val generatedBytes: Long = 0L,
    val cacheBytes: Long = 0L,
)

class WallpaperBlockedBySystemException(message: String) : IOException(message)

class WallpaperDeviceHelper(private val context: Context) {
    val wallpapersDir: File
        get() = File(context.filesDir, "wallpapers").apply { if (!exists()) mkdirs() }

    val shareCacheDir: File
        get() = File(context.cacheDir, "shared_wallpapers").apply { if (!exists()) mkdirs() }

    val widgetPreviewFile: File
        get() = File(context.filesDir, "widget_current.png")

    val liveWallpaperDir: File
        get() = File(context.filesDir, "live_wallpaper").apply { if (!exists()) mkdirs() }

    suspend fun loadBitmapFromUri(uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver

            // 1. Primary path (Android 9+): ImageDecoder handles HEIC/HEIF/AVIF/WebP/PNG/JPEG,
            //    EXIF orientation, and Photo Picker / cloud URIs in a single pass.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val direct = runCatching {
                    val source = ImageDecoder.createSource(resolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxSide = maxOf(info.size.width, info.size.height)
                        if (maxSide > MAX_IMPORT_DIMENSION && maxSide > 0) {
                            val ratio = MAX_IMPORT_DIMENSION.toFloat() / maxSide.toFloat()
                            val targetW = (info.size.width * ratio).toInt().coerceAtLeast(1)
                            val targetH = (info.size.height * ratio).toInt().coerceAtLeast(1)
                            decoder.setTargetSize(targetW, targetH)
                        }
                    }
                }.onFailure {
                    Log.w(TAG, "Direct ImageDecoder failed for $uri, falling back to stream copy", it)
                }.getOrNull()

                if (direct != null) {
                    return@runCatching ensureSoftwareArgb8888(direct)
                }
            }

            // 2. Fallback: copy the URI stream ONCE into a temporary cache file so single-use
            //    or virtual cloud/picker providers are never opened twice.
            val tempFile = File.createTempFile("kromell_import_", ".img", context.cacheDir)
            try {
                val copied = copyUriToFile(uri, tempFile)
                if (!copied || tempFile.length() == 0L) {
                    throw IOException("Unable to read selected image. If it is stored in the cloud, download it first and try again.")
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val fromTemp = runCatching {
                        val source = ImageDecoder.createSource(tempFile)
                        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            val maxSide = maxOf(info.size.width, info.size.height)
                            if (maxSide > MAX_IMPORT_DIMENSION && maxSide > 0) {
                                val ratio = MAX_IMPORT_DIMENSION.toFloat() / maxSide.toFloat()
                                val targetW = (info.size.width * ratio).toInt().coerceAtLeast(1)
                                val targetH = (info.size.height * ratio).toInt().coerceAtLeast(1)
                                decoder.setTargetSize(targetW, targetH)
                            }
                        }
                    }.getOrNull()
                    if (fromTemp != null) {
                        return@runCatching ensureSoftwareArgb8888(fromTemp)
                    }
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw IOException("Selected file is not a supported image format.")
                }

                var sampleSize = 1
                while (bounds.outWidth / sampleSize > MAX_IMPORT_DIMENSION ||
                    bounds.outHeight / sampleSize > MAX_IMPORT_DIMENSION
                ) {
                    sampleSize *= 2
                }

                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, options)
                    ?: throw IOException("Unable to decode selected image.")
                ensureSoftwareArgb8888(decoded)
            } finally {
                runCatching { tempFile.delete() }
            }
        }.onFailure { Log.e(TAG, "Failed to load bitmap from URI: $uri", it) }
    }

    private fun copyUriToFile(uri: Uri, target: File): Boolean {
        val resolver = context.contentResolver

        // Try standard input stream first
        val viaStream = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
                true
            } ?: false
        }.getOrDefault(false)
        if (viaStream && target.length() > 0L) return true

        // Try asset file descriptor (handles some gallery/media providers)
        val viaAfd = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.createInputStream().use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                true
            } ?: false
        }.getOrDefault(false)
        if (viaAfd && target.length() > 0L) return true

        // Try typed asset file descriptor (handles virtual cloud documents)
        val viaTyped = runCatching {
            resolver.openTypedAssetFileDescriptor(uri, "image/*", null)?.use { afd ->
                afd.createInputStream().use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                true
            } ?: false
        }.getOrDefault(false)
        if (viaTyped && target.length() > 0L) return true

        // Try raw parcel file descriptor
        return runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                target.length() > 0L
            } ?: false
        }.getOrDefault(false)
    }

    private fun ensureSoftwareArgb8888(bitmap: Bitmap): Bitmap {
        return if (bitmap.config == Bitmap.Config.HARDWARE || bitmap.config != Bitmap.Config.ARGB_8888) {
            val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            if (copy != null) {
                if (copy !== bitmap) bitmap.recycle()
                copy
            } else {
                bitmap
            }
        } else {
            bitmap
        }
    }

    suspend fun saveInternalBitmap(id: String, bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        val target = File(wallpapersDir, "$id.png")
        FileOutputStream(target).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IOException("Failed to encode wallpaper image.")
            }
        }
        target
    }

    suspend fun deleteInternalFile(localPath: String?) = withContext(Dispatchers.IO) {
        if (localPath.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(localPath)
            if (file.exists() && file.canonicalPath.startsWith(wallpapersDir.canonicalPath)) {
                file.delete()
            }
        }.onFailure { Log.w(TAG, "Failed to delete local wallpaper file", it) }
    }

    suspend fun loadBitmap(item: WallpaperItem): Bitmap = withContext(Dispatchers.IO) {
        when {
            !item.localPath.isNullOrBlank() -> {
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(item.localPath, options)
                    ?: throw IOException("Unable to read saved wallpaper file.")
            }
            item.drawableRes != null -> {
                val options = BitmapFactory.Options().apply {
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(context.resources, item.drawableRes, options)
                    ?: throw IOException("Unable to decode bundled wallpaper.")
            }
            else -> throw IOException("Wallpaper image source is unavailable.")
        }
    }

    suspend fun extractPalette(item: WallpaperItem): Result<ExtractedPalette> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = loadBitmap(item)
            ColorPaletteExtractor.extractFromBitmap(bmp)
        }
    }

    suspend fun renderEditedBitmap(
        item: WallpaperItem,
        editParams: WallpaperEditParams,
    ): Bitmap = withContext(Dispatchers.IO) {
        val source = loadBitmap(item)
        val (targetW, targetH) = resolveScreenDimensions()
        processBitmapForWallpaper(source, targetW, targetH, editParams)
    }

    /**
     * Ensures the live wallpaper service always has a durable, readable image source matching
     * the exact wallpaper opened in preview (including any edits when modified).
     */
    suspend fun prepareLiveWallpaperSource(
        item: WallpaperItem,
        editParams: WallpaperEditParams,
        version: Long,
    ): Pair<String?, Int?> = withContext(Dispatchers.IO) {
        if (!editParams.isModified) {
            if (!item.localPath.isNullOrBlank()) {
                val srcFile = File(item.localPath)
                if (srcFile.exists() && srcFile.canRead() && srcFile.length() > 0L) {
                    // If the file sits in cacheDir, copy to durable liveWallpaperDir so OS cleanup never breaks it
                    val isVolatileCache = runCatching {
                        srcFile.canonicalPath.startsWith(context.cacheDir.canonicalPath)
                    }.getOrDefault(false)
                    if (!isVolatileCache) {
                        return@withContext item.localPath to null
                    }
                    val target = File(liveWallpaperDir, "live_active_$version.png")
                    srcFile.copyTo(target, overwrite = true)
                    pruneOldLiveSnapshots(keepFile = target)
                    return@withContext target.absolutePath to null
                }
            }
            if (item.drawableRes != null && item.drawableRes != 0) {
                return@withContext null to item.drawableRes
            }
        }

        val rendered = renderEditedBitmap(item, editParams)
        val target = File(liveWallpaperDir, "live_active_$version.png")
        try {
            FileOutputStream(target).use { out ->
                if (!rendered.compress(Bitmap.CompressFormat.PNG, 95, out)) {
                    throw IOException("Failed to save live wallpaper snapshot.")
                }
            }
        } finally {
            if (!rendered.isRecycled) {
                rendered.recycle()
            }
        }
        pruneOldLiveSnapshots(keepFile = target)
        target.absolutePath to null
    }

    private fun pruneOldLiveSnapshots(keepFile: File) {
        runCatching {
            liveWallpaperDir.listFiles()?.forEach { file ->
                if (file.isFile && file.absolutePath != keepFile.absolutePath) {
                    file.delete()
                }
            }
        }
    }

    suspend fun downloadToGallery(
        item: WallpaperItem,
        editParams: WallpaperEditParams? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = if (editParams != null && editParams.isModified) {
                val src = loadBitmap(item)
                val (targetW, targetH) = resolveScreenDimensions()
                processBitmapForWallpaper(
                    source = src,
                    targetW = targetW,
                    targetH = targetH,
                    editParams = editParams,
                )
            } else {
                loadBitmap(item)
            }

            val suffix = if (editParams != null && editParams.isModified) "_edited" else ""
            saveBitmapToGallery(
                bitmap = bitmap,
                title = item.title,
                suffix = suffix,
                successMsg = if (suffix.isNotEmpty()) "Saved edited copy to Pictures/Tinta" else "Saved to Pictures/Tinta",
            )
        }.onFailure { Log.e(TAG, "Download to gallery failed", it) }
    }

    suspend fun exportMultipleSizes(
        item: WallpaperItem,
        editParams: WallpaperEditParams,
        sizes: List<ExportAspectSize>,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(sizes.isNotEmpty()) { "Select at least one export size." }
            val source = loadBitmap(item)
            var savedCount = 0
            try {
                for (size in sizes) {
                    val rendered = processBitmapForWallpaper(
                        source = source,
                        targetW = size.width,
                        targetH = size.height,
                        editParams = editParams,
                    )
                    saveBitmapToGallery(
                        bitmap = rendered,
                        title = item.title,
                        suffix = "_${size.id}",
                        successMsg = "",
                    )
                    if (rendered !== source && !rendered.isRecycled) {
                        rendered.recycle()
                    }
                    savedCount++
                }
            } finally {
                if (!source.isRecycled) source.recycle()
            }
            if (savedCount == 1) {
                "Exported 1 size to Pictures/Tinta"
            } else {
                "Exported $savedCount sizes to Pictures/Tinta"
            }
        }.onFailure { Log.e(TAG, "Multi-aspect export failed", it) }
    }

    suspend fun exportProceduralMultipleSizes(
        config: ProceduralConfig,
        sizes: List<ExportAspectSize>,
        sourcePhoto: Bitmap? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(sizes.isNotEmpty()) { "Select at least one export size." }
            var savedCount = 0
            for (size in sizes) {
                val base = ProceduralWallpaperEngine.generate(
                    config = config,
                    aspect = size.proceduralAspect,
                    resolution = WallpaperResolution.RES_2K,
                    calmHomeVariant = false,
                    sourcePhoto = sourcePhoto,
                )
                val finalBmp = if (base.width != size.width || base.height != size.height) {
                    cropBitmapWithEdits(base, size.width, size.height, WallpaperEditParams()).also {
                        if (it !== base && !base.isRecycled) base.recycle()
                    }
                } else {
                    base
                }
                saveBitmapToGallery(
                    bitmap = finalBmp,
                    title = config.deriveTitle(),
                    suffix = "_${size.id}",
                    successMsg = "",
                )
                if (!finalBmp.isRecycled) finalBmp.recycle()
                savedCount++
            }
            if (savedCount == 1) {
                "Exported 1 design size to Pictures/Tinta"
            } else {
                "Exported $savedCount design sizes to Pictures/Tinta"
            }
        }.onFailure { Log.e(TAG, "Multi-aspect procedural export failed", it) }
    }

    private fun saveBitmapToGallery(
        bitmap: Bitmap,
        title: String,
        suffix: String,
        successMsg: String,
    ): String {
        val sanitizedName = title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "wallpaper" }
        val fileName = "tinta_${sanitizedName}${suffix}_${System.currentTimeMillis()}.png"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Tinta",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create MediaStore entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IOException("Failed to save wallpaper bytes.")
                    }
                } ?: throw IOException("Could not open output stream.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            successMsg
        } else {
            @Suppress("DEPRECATION")
            val picturesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "Tinta",
            ).apply { if (!exists()) mkdirs() }
            val dest = File(picturesDir, fileName)
            FileOutputStream(dest).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("Failed to save wallpaper bytes.")
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DATA, dest.absolutePath)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            }
            context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            successMsg
        }
    }

    suspend fun setDeviceWallpaper(
        item: WallpaperItem,
        target: WallpaperTarget,
        editParams: WallpaperEditParams = WallpaperEditParams(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val wallpaperManager = WallpaperManager.getInstance(context)
            ensureWallpaperAllowed(wallpaperManager)

            val sourceBitmap = loadBitmap(item)
            val (screenW, screenH) = resolveScreenDimensions()

            if (target == WallpaperTarget.PAIRED) {
                val lockBitmap = ensureSoftwareArgb8888(
                    processBitmapForWallpaper(sourceBitmap, screenW, screenH, editParams),
                )
                val homeParams = editParams.copy(
                    blurRadius = max(editParams.blurRadius, 12),
                    dimAlpha = max(editParams.dimAlpha, 0.16f),
                )
                val homeBitmap = ensureSoftwareArgb8888(
                    processBitmapForWallpaper(sourceBitmap, screenW, screenH, homeParams),
                )

                val lockApplied = applyBitmapToFlag(wallpaperManager, lockBitmap, WallpaperManager.FLAG_LOCK)
                val homeApplied = applyBitmapToFlag(wallpaperManager, homeBitmap, WallpaperManager.FLAG_SYSTEM)
                if (!lockApplied || !homeApplied) {
                    if (lockBitmap !== sourceBitmap) lockBitmap.recycle()
                    if (homeBitmap !== sourceBitmap) homeBitmap.recycle()
                    throw WallpaperBlockedBySystemException(
                        "Opening system wallpaper picker to finish applying on this device.",
                    )
                }
                saveWidgetPreview(lockBitmap)

                if (lockBitmap !== sourceBitmap) lockBitmap.recycle()
                if (homeBitmap !== sourceBitmap) homeBitmap.recycle()
                "Paired: crisp Lock Screen & soft Home Screen"
            } else {
                val processedBitmap = ensureSoftwareArgb8888(
                    processBitmapForWallpaper(
                        source = sourceBitmap,
                        targetW = screenW,
                        targetH = screenH,
                        editParams = editParams,
                    ),
                )

                val applied = when (target) {
                    WallpaperTarget.HOME -> applyBitmapToFlag(wallpaperManager, processedBitmap, WallpaperManager.FLAG_SYSTEM)
                    WallpaperTarget.LOCK -> applyBitmapToFlag(wallpaperManager, processedBitmap, WallpaperManager.FLAG_LOCK)
                    WallpaperTarget.BOTH, WallpaperTarget.PAIRED -> {
                        // Apply Home and Lock sequentially rather than combined bitmask for Samsung One UI / Android 14+ reliability.
                        val homeOk = applyBitmapToFlag(wallpaperManager, processedBitmap, WallpaperManager.FLAG_SYSTEM)
                        val lockOk = applyBitmapToFlag(wallpaperManager, processedBitmap, WallpaperManager.FLAG_LOCK)
                        homeOk && lockOk
                    }
                }
                if (!applied) {
                    if (processedBitmap !== sourceBitmap) processedBitmap.recycle()
                    throw WallpaperBlockedBySystemException(
                        "Opening system wallpaper picker to finish applying on this device.",
                    )
                }

                saveWidgetPreview(processedBitmap)

                if (processedBitmap !== sourceBitmap) {
                    processedBitmap.recycle()
                }
                when (target) {
                    WallpaperTarget.HOME -> "Applied to Home Screen"
                    WallpaperTarget.LOCK -> "Applied to Lock Screen"
                    WallpaperTarget.BOTH -> "Applied to Home & Lock Screen"
                    WallpaperTarget.PAIRED -> "Paired Mode applied"
                }
            }
        }.onFailure { Log.e(TAG, "Failed to set wallpaper", it) }
    }

    suspend fun setPairedWallpapers(
        lockItem: WallpaperItem,
        homeItem: WallpaperItem,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val wallpaperManager = WallpaperManager.getInstance(context)
            ensureWallpaperAllowed(wallpaperManager)

            val (screenW, screenH) = resolveScreenDimensions()

            val lockSrc = loadBitmap(lockItem)
            val homeSrc = loadBitmap(homeItem)

            val lockFinal = ensureSoftwareArgb8888(
                processBitmapForWallpaper(lockSrc, screenW, screenH, WallpaperEditParams()),
            )
            val homeFinal = ensureSoftwareArgb8888(
                processBitmapForWallpaper(homeSrc, screenW, screenH, WallpaperEditParams()),
            )

            val lockApplied = applyBitmapToFlag(wallpaperManager, lockFinal, WallpaperManager.FLAG_LOCK)
            val homeApplied = applyBitmapToFlag(wallpaperManager, homeFinal, WallpaperManager.FLAG_SYSTEM)
            if (!lockApplied || !homeApplied) {
                if (lockFinal !== lockSrc) lockFinal.recycle()
                if (homeFinal !== homeSrc) homeFinal.recycle()
                if (lockSrc !== homeSrc) {
                    lockSrc.recycle()
                    homeSrc.recycle()
                }
                throw WallpaperBlockedBySystemException(
                    "Opening system wallpaper picker to finish applying this pair.",
                )
            }
            saveWidgetPreview(lockFinal)

            if (lockFinal !== lockSrc) lockFinal.recycle()
            if (homeFinal !== homeSrc) homeFinal.recycle()
            if (lockSrc !== homeSrc) {
                lockSrc.recycle()
                homeSrc.recycle()
            }
            "Applied Lock & Home companion pair"
        }.onFailure { Log.e(TAG, "Failed to set wallpaper pair", it) }
    }

    suspend fun buildSystemWallpaperIntent(
        item: WallpaperItem,
        editParams: WallpaperEditParams = WallpaperEditParams(),
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val source = loadBitmap(item)
            val (screenW, screenH) = resolveScreenDimensions()
            val processed = ensureSoftwareArgb8888(
                processBitmapForWallpaper(source, screenW, screenH, editParams),
            )
            val destFile = File(shareCacheDir, "apply_${item.id}_${System.currentTimeMillis()}.png")
            FileOutputStream(destFile).use { out ->
                if (!processed.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("Could not encode wallpaper for system picker.")
                }
            }
            if (processed !== source) processed.recycle()
            if (!source.isRecycled) source.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile,
            )
            val wm = WallpaperManager.getInstance(context)
            runCatching {
                wm.getCropAndSetWallpaperIntent(uri).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }.getOrElse {
                Intent(Intent.ACTION_ATTACH_DATA).apply {
                    setDataAndType(uri, "image/png")
                    putExtra("mimeType", "image/png")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }.onFailure { Log.e(TAG, "Failed to prepare system wallpaper picker intent", it) }
    }

    private fun ensureWallpaperAllowed(wallpaperManager: WallpaperManager) {
        if (!wallpaperManager.isWallpaperSupported) {
            throw IOException("Wallpapers are not supported on this user profile.")
        }
        if (!wallpaperManager.isSetWallpaperAllowed) {
            throw IOException("Setting wallpapers is restricted on this device.")
        }
    }

    private fun resolveScreenDimensions(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = runCatching {
                val wm = context.getSystemService(WindowManager::class.java)
                wm?.maximumWindowMetrics?.bounds
            }.getOrNull()
            if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                return clampWallpaperSize(bounds.width(), bounds.height())
            }
        }
        val metrics = context.resources.displayMetrics
        return clampWallpaperSize(metrics.widthPixels, metrics.heightPixels)
    }

    private fun clampWallpaperSize(rawW: Int, rawH: Int): Pair<Int, Int> =
        WallpaperEditRenderer.normalizeScreenDimensions(rawW, rawH)

    private fun applyBitmapToFlag(
        wallpaperManager: WallpaperManager,
        bitmap: Bitmap,
        flag: Int,
    ): Boolean {
        val fullHint = Rect(0, 0, bitmap.width, bitmap.height)
        val directId = runCatching {
            wallpaperManager.setBitmap(bitmap, null, true, flag)
        }.onFailure {
            Log.w(TAG, "setBitmap(null) threw for flag=$flag", it)
        }.getOrDefault(0)
        if (directId > 0) return true

        val croppedId = runCatching {
            wallpaperManager.setBitmap(bitmap, fullHint, true, flag)
        }.onFailure {
            Log.w(TAG, "setBitmap(fullHint) threw for flag=$flag", it)
        }.getOrDefault(0)
        if (croppedId > 0) return true

        val pngBytes = ByteArrayOutputStream().use { out ->
            if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) out.toByteArray() else null
        } ?: return false

        val streamId = runCatching {
            ByteArrayInputStream(pngBytes).use { input ->
                wallpaperManager.setStream(input, null, true, flag)
            }
        }.onFailure {
            Log.w(TAG, "setStream threw for flag=$flag", it)
        }.getOrDefault(0)
        return streamId > 0
    }

    suspend fun prepareOutpaintCanvas(
        item: WallpaperItem,
        targetAspect: WallpaperAspect = WallpaperAspect.PORTRAIT_9_16,
    ): Bitmap = withContext(Dispatchers.IO) {
        val src = loadBitmap(item)
        val outW = 1080
        val outH = when (targetAspect) {
            WallpaperAspect.PORTRAIT_9_16 -> 1920
            WallpaperAspect.PORTRAIT_3_4 -> 1440
            WallpaperAspect.SQUARE_1_1 -> 1080
            WallpaperAspect.LANDSCAPE_16_9 -> 1920
        }
        val targetRatio = outW.toFloat() / outH.toFloat()
        val srcRatio = src.width.toFloat() / src.height.coerceAtLeast(1).toFloat()

        val fitW: Int
        val fitH: Int
        if (srcRatio > targetRatio) {
            fitW = outW
            fitH = (outW / srcRatio).toInt().coerceIn(1, outH)
        } else {
            fitH = outH
            fitW = (outH * srcRatio).toInt().coerceIn(1, outW)
        }

        val canvasBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)

        // Draw heavily blurred ambient backdrop first to hint seamless color & lighting transitions
        val bgScaled = src.scale(outW, outH)
        val blurredBg = applyFastBoxBlur(bgScaled, 22)
        if (bgScaled !== blurredBg) bgScaled.recycle()
        canvas.drawBitmap(blurredBg, 0f, 0f, null)
        blurredBg.recycle()

        val scaledCenter = src.scale(fitW, fitH)
        val left = (outW - fitW) / 2f
        val top = (outH - fitH) / 2f
        canvas.drawBitmap(scaledCenter, left, top, Paint(Paint.FILTER_BITMAP_FLAG))
        if (scaledCenter !== src) scaledCenter.recycle()
        src.recycle()

        canvasBitmap
    }

    private fun saveWidgetPreview(bitmap: Bitmap) {
        runCatching {
            val w = 360
            val h = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * w).toInt().coerceIn(200, 640)
            val thumb = bitmap.scale(w, h)
            FileOutputStream(widgetPreviewFile).use { out ->
                thumb.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            if (thumb !== bitmap) thumb.recycle()
        }
    }

    suspend fun buildShareIntent(item: WallpaperItem): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val fileToShare = if (!item.localPath.isNullOrBlank() && File(item.localPath).exists()) {
                File(item.localPath)
            } else {
                val bitmap = loadBitmap(item)
                val cached = File(shareCacheDir, "${item.id}.png")
                FileOutputStream(cached).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                cached
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                fileToShare,
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${item.title} — created with Tinta")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.onFailure { Log.e(TAG, "Failed to prepare share intent", it) }
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val genFiles = wallpapersDir.listFiles().orEmpty().filter { it.isFile }
        val cacheFiles = shareCacheDir.listFiles().orEmpty().filter { it.isFile }
        StorageStats(
            generatedCount = genFiles.size,
            generatedBytes = genFiles.sumOf { it.length() },
            cacheBytes = cacheFiles.sumOf { it.length() },
        )
    }

    suspend fun clearShareCache(): Long = withContext(Dispatchers.IO) {
        val files = shareCacheDir.listFiles().orEmpty()
        var freed = 0L
        files.forEach { file ->
            if (file.isFile) {
                freed += file.length()
                file.delete()
            }
        }
        freed
    }

    private fun processBitmapForWallpaper(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        editParams: WallpaperEditParams,
    ): Bitmap = WallpaperEditRenderer.processBitmapForWallpaper(source, targetW, targetH, editParams)

    private fun cropBitmapWithEdits(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        editParams: WallpaperEditParams,
    ): Bitmap = WallpaperEditRenderer.cropBitmapWithEdits(source, targetW, targetH, editParams)

    private fun applyFastBoxBlur(source: Bitmap, radius: Int): Bitmap =
        WallpaperEditRenderer.applyFastBoxBlur(source, radius)
}
