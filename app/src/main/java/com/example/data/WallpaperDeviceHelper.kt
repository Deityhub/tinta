package com.example.data

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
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
import kotlin.random.Random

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
        val metrics = context.resources.displayMetrics
        val targetW = metrics.widthPixels.coerceAtLeast(1080)
        val targetH = metrics.heightPixels.coerceAtLeast(1920)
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
                val metrics = context.resources.displayMetrics
                processBitmapForWallpaper(
                    source = src,
                    targetW = metrics.widthPixels.coerceAtLeast(1080),
                    targetH = metrics.heightPixels.coerceAtLeast(1920),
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

    private fun clampWallpaperSize(rawW: Int, rawH: Int): Pair<Int, Int> {
        val w = rawW.coerceAtLeast(1080)
        val h = rawH.coerceAtLeast(1920)
        val maxSide = max(w, h)
        if (maxSide <= 3840) return w to h
        val scale = 3840f / maxSide.toFloat()
        return ((w * scale).toInt().coerceAtLeast(1)) to ((h * scale).toInt().coerceAtLeast(1))
    }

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
    ): Bitmap {
        var working = transformBitmap(source, editParams.rotationDegrees, editParams.flipHorizontal)
        val cropped = cropBitmapWithEdits(working, targetW, targetH, editParams)
        if (working !== source && working !== cropped) {
            working.recycle()
        }
        working = cropped

        // Tone ColorMatrix (brightness, contrast, saturation, warmth)
        val needsColorMatrix = kotlin.math.abs(editParams.brightness) > 0.005f ||
            kotlin.math.abs(editParams.contrast - 1f) > 0.01f ||
            kotlin.math.abs(editParams.saturation - 1f) > 0.01f ||
            kotlin.math.abs(editParams.warmth) > 0.005f

        if (needsColorMatrix) {
            val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(editParams.toColorMatrixArray()))
            }
            canvas.drawBitmap(working, 0f, 0f, paint)
            if (working !== source) working.recycle()
            working = out
        }

        // OLED pure-black shadow crusher
        if (editParams.oledBlackBoost > 0.005f) {
            working = applyOledBlackCrush(working, source, editParams.oledBlackBoost.coerceIn(0f, 0.45f))
        }

        // Pure-Kotlin box blur
        if (editParams.blurRadius > 0) {
            val blurred = applyFastBoxBlur(working, editParams.blurRadius.coerceIn(1, 25))
            if (working !== source && working !== blurred) working.recycle()
            working = blurred
        }

        // Overlay effects drawn onto a single mutable copy
        val needsOverlay = editParams.dimAlpha > 0.005f ||
            editParams.topScrimAlpha > 0.005f ||
            editParams.bottomScrimAlpha > 0.005f ||
            editParams.vignette > 0.005f ||
            editParams.grain > 0.005f

        if (needsOverlay) {
            val mutable = if (working.isMutable && working !== source) {
                working
            } else {
                val copy = working.copy(Bitmap.Config.ARGB_8888, true)
                if (working !== source) working.recycle()
                copy
            }
            val canvas = Canvas(mutable)
            val w = mutable.width.toFloat()
            val h = mutable.height.toFloat()

            if (editParams.dimAlpha > 0.005f) {
                val alphaInt = (editParams.dimAlpha.coerceIn(0f, 0.7f) * 255f).toInt()
                canvas.drawColor(Color.argb(alphaInt, 0, 0, 0))
            }

            if (editParams.topScrimAlpha > 0.005f) {
                val topAlpha = (editParams.topScrimAlpha.coerceIn(0f, 0.7f) * 255f).toInt()
                val paint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h * 0.42f,
                        Color.argb(topAlpha, 0, 0, 0),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w, h * 0.42f, paint)
            }

            if (editParams.bottomScrimAlpha > 0.005f) {
                val bottomAlpha = (editParams.bottomScrimAlpha.coerceIn(0f, 0.7f) * 255f).toInt()
                val paint = Paint().apply {
                    shader = LinearGradient(
                        0f, h * 0.62f, 0f, h,
                        Color.TRANSPARENT,
                        Color.argb(bottomAlpha, 0, 0, 0),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, h * 0.62f, w, h, paint)
            }

            if (editParams.vignette > 0.005f) {
                val edgeAlpha = (editParams.vignette.coerceIn(0f, 0.85f) * 220f).toInt()
                val radius = max(w, h) * 0.72f
                val paint = Paint().apply {
                    shader = RadialGradient(
                        w / 2f, h / 2f, radius,
                        intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(edgeAlpha, 0, 0, 0)),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w, h, paint)
            }

            if (editParams.grain > 0.005f) {
                applyFilmGrain(mutable, editParams.grain.coerceIn(0f, 0.45f))
            }

            working = mutable
        }

        return working
    }

    private fun transformBitmap(source: Bitmap, rotationDegrees: Int, flipHorizontal: Boolean): Bitmap {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot == 0 && !flipHorizontal) return source
        val matrix = Matrix().apply {
            if (flipHorizontal) postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            if (rot != 0) postRotate(rot.toFloat())
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun applyOledBlackCrush(current: Bitmap, source: Bitmap, strength: Float): Bitmap {
        val w = current.width
        val h = current.height
        val mutable = if (current.isMutable && current !== source) {
            current
        } else {
            val copy = current.copy(Bitmap.Config.ARGB_8888, true)
            if (current !== source) current.recycle()
            copy
        }
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)
        val threshold = (strength * 255f).toInt().coerceIn(8, 120)
        val range = (255 - threshold).coerceAtLeast(1)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val luma = (r * 77 + g * 150 + b * 29) shr 8
            if (luma <= threshold) {
                pixels[i] = 0xFF000000.toInt()
            } else {
                val nr = (((r - threshold).coerceAtLeast(0)) * 255 / range).coerceIn(0, 255)
                val ng = (((g - threshold).coerceAtLeast(0)) * 255 / range).coerceIn(0, 255)
                val nb = (((b - threshold).coerceAtLeast(0)) * 255 / range).coerceIn(0, 255)
                pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    private fun applyFilmGrain(bitmap: Bitmap, intensity: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val rng = Random(42)
        val amplitude = (intensity * 68f).toInt().coerceAtLeast(1)
        val doubleAmp = amplitude * 2 + 1
        for (i in pixels.indices) {
            val noise = rng.nextInt(doubleAmp) - amplitude
            val p = pixels[i]
            val r = (((p shr 16) and 0xFF) + noise).coerceIn(0, 255)
            val g = (((p shr 8) and 0xFF) + noise).coerceIn(0, 255)
            val b = ((p and 0xFF) + noise).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun cropBitmapWithEdits(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        editParams: WallpaperEditParams,
    ): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val zoom = editParams.scale.coerceIn(1f, 3f)
        if (srcW == targetW && srcH == targetH && zoom <= 1.01f &&
            editParams.cropAlignment == CropAlignment.CENTER &&
            kotlin.math.abs(editParams.offsetXFraction) <= 0.005f &&
            kotlin.math.abs(editParams.offsetYFraction) <= 0.005f
        ) {
            return source
        }

        val srcRatio = srcW.toFloat() / srcH.toFloat()
        val targetRatio = targetW.toFloat() / targetH.toFloat()

        val baseCropW: Float
        val baseCropH: Float
        if (srcRatio > targetRatio) {
            baseCropH = srcH.toFloat()
            baseCropW = srcH * targetRatio
        } else {
            baseCropW = srcW.toFloat()
            baseCropH = srcW / targetRatio
        }

        val cropW = (baseCropW / zoom).toInt().coerceIn(1, srcW)
        val cropH = (baseCropH / zoom).toInt().coerceIn(1, srcH)

        val baseTop = when (editParams.cropAlignment) {
            CropAlignment.TOP -> 0f
            CropAlignment.CENTER -> (srcH - cropH) / 2f
            CropAlignment.BOTTOM -> (srcH - cropH).toFloat()
        }

        val centerX = (srcW - cropW) / 2f - editParams.offsetXFraction * srcW / zoom
        val centerY = baseTop - editParams.offsetYFraction * srcH / zoom

        val offsetX = centerX.toInt().coerceIn(0, (srcW - cropW).coerceAtLeast(0))
        val offsetY = centerY.toInt().coerceIn(0, (srcH - cropH).coerceAtLeast(0))

        val cropped = Bitmap.createBitmap(source, offsetX, offsetY, cropW, cropH)
        val scaled = cropped.scale(targetW, targetH)
        if (cropped !== scaled && cropped !== source) {
            cropped.recycle()
        }
        return scaled
    }

    private fun applyFastBoxBlur(source: Bitmap, radius: Int): Bitmap {
        val factor = when {
            radius >= 16 -> 6
            radius >= 8 -> 4
            else -> 3
        }
        val smallW = (source.width / factor).coerceAtLeast(24)
        val smallH = (source.height / factor).coerceAtLeast(24)
        val small = source.scale(smallW, smallH)
        val scaledRadius = (radius / factor).coerceAtLeast(1)

        val pixels = IntArray(smallW * smallH)
        val temp = IntArray(smallW * smallH)
        small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)

        repeat(2) {
            boxBlurPass(pixels, temp, smallW, smallH, scaledRadius, horizontal = true)
            boxBlurPass(temp, pixels, smallW, smallH, scaledRadius, horizontal = false)
        }

        val blurredSmall = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        blurredSmall.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (small !== source) small.recycle()

        val result = blurredSmall.scale(source.width, source.height)
        if (blurredSmall !== result) blurredSmall.recycle()
        return result
    }

    private fun boxBlurPass(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean,
    ) {
        val window = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val rowOffset = y * width
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val x = i.coerceIn(0, width - 1)
                    val c = src[rowOffset + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until width) {
                    dst[rowOffset + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val removeX = (x - radius).coerceIn(0, width - 1)
                    val addX = (x + radius + 1).coerceIn(0, width - 1)
                    val cOut = src[rowOffset + removeX]
                    val cIn = src[rowOffset + addX]
                    rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        } else {
            for (x in 0 until width) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val y = i.coerceIn(0, height - 1)
                    val c = src[y * width + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until height) {
                    dst[y * width + x] = (0xFF shl 24) or
                        ((rSum / window) shl 16) or
                        ((gSum / window) shl 8) or
                        (bSum / window)
                    val removeY = (y - radius).coerceIn(0, height - 1)
                    val addY = (y + radius + 1).coerceIn(0, height - 1)
                    val cOut = src[removeY * width + x]
                    val cIn = src[addY * width + x]
                    rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        }
    }
}
