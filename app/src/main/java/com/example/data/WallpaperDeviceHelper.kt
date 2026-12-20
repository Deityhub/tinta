package com.example.data

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val TAG = "WallpaperDeviceHelper"
private const val MAX_IMPORT_DIMENSION = 1600

class WallpaperDeviceHelper(private val context: Context) {
    private val wallpapersDir: File
        get() = File(context.filesDir, "wallpapers").apply { if (!exists()) mkdirs() }

    private val shareCacheDir: File
        get() = File(context.cacheDir, "shared_wallpapers").apply { if (!exists()) mkdirs() }

    suspend fun loadBitmapFromUri(uri: Uri): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IOException("Unable to read selected image.")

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
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: throw IOException("Unable to decode selected image.")
        }.onFailure { Log.e(TAG, "Failed to load bitmap from URI", it) }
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
                BitmapFactory.decodeFile(item.localPath)
                    ?: throw IOException("Unable to read saved wallpaper file.")
            }
            item.drawableRes != null -> {
                val options = BitmapFactory.Options().apply { inScaled = false }
                BitmapFactory.decodeResource(context.resources, item.drawableRes, options)
                    ?: throw IOException("Unable to decode bundled wallpaper.")
            }
            else -> throw IOException("Wallpaper image source is unavailable.")
        }
    }

    suspend fun downloadToGallery(item: WallpaperItem): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = loadBitmap(item)
            val sanitizedName = item.title
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "wallpaper" }
            val fileName = "kromell_${sanitizedName}_${System.currentTimeMillis()}.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Kromell",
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
                "Saved to Pictures/Kromell"
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Kromell",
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
                "Saved to Pictures/Kromell"
            }
        }.onFailure { Log.e(TAG, "Download to gallery failed", it) }
    }

    suspend fun setDeviceWallpaper(
        item: WallpaperItem,
        target: WallpaperTarget,
        editParams: WallpaperEditParams = WallpaperEditParams(),
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = loadBitmap(item)
            val wallpaperManager = WallpaperManager.getInstance(context)
            val metrics = context.resources.displayMetrics
            val screenW = metrics.widthPixels.coerceAtLeast(1080)
            val screenH = metrics.heightPixels.coerceAtLeast(1920)
            val processedBitmap = processBitmapForWallpaper(
                source = sourceBitmap,
                targetW = screenW,
                targetH = screenH,
                editParams = editParams,
            )

            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wallpaperManager.setBitmap(processedBitmap, null, true, flags)

            if (processedBitmap !== sourceBitmap) {
                processedBitmap.recycle()
            }
            when (target) {
                WallpaperTarget.HOME -> "Applied to Home Screen"
                WallpaperTarget.LOCK -> "Applied to Lock Screen"
                WallpaperTarget.BOTH -> "Applied to Home & Lock Screen"
            }
        }.onFailure { Log.e(TAG, "Failed to set wallpaper", it) }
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
                putExtra(Intent.EXTRA_TEXT, "${item.title} — created with Kromell")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.onFailure { Log.e(TAG, "Failed to prepare share intent", it) }
    }

    private fun processBitmapForWallpaper(
        source: Bitmap,
        targetW: Int,
        targetH: Int,
        editParams: WallpaperEditParams,
    ): Bitmap {
        val cropped = cropBitmapWithEdits(source, targetW, targetH, editParams)
        var current = cropped

        if (editParams.blurRadius > 0) {
            val blurred = applyFastBoxBlur(current, editParams.blurRadius.coerceIn(1, 25))
            if (current !== source && current !== blurred) {
                current.recycle()
            }
            current = blurred
        }

        if (editParams.dimAlpha > 0.005f) {
            val mutable = if (current.isMutable && current !== source) {
                current
            } else {
                val copy = current.copy(Bitmap.Config.ARGB_8888, true)
                if (current !== source) current.recycle()
                copy
            }
            val canvas = Canvas(mutable)
            val alphaInt = (editParams.dimAlpha.coerceIn(0f, 0.7f) * 255f).toInt()
            canvas.drawColor(Color.argb(alphaInt, 0, 0, 0))
            current = mutable
        }

        return current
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
            kotlin.math.abs(editParams.offsetXFraction) <= 0.005f &&
            kotlin.math.abs(editParams.offsetYFraction) <= 0.005f
        ) {
            return source
        }

        val srcRatio = srcW.toFloat() / srcH.toFloat()
        val targetRatio = targetW.toFloat() / targetH.toFloat()

        // Base cover-crop dimensions before applying interactive zoom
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

        // offsetXFraction in -0.5..0.5 represents panning across the visible viewport;
        // positive drag moves the image right, so the crop window shifts left.
        val centerX = (srcW - cropW) / 2f - editParams.offsetXFraction * srcW / zoom
        val centerY = (srcH - cropH) / 2f - editParams.offsetYFraction * srcH / zoom

        val offsetX = centerX.toInt().coerceIn(0, (srcW - cropW).coerceAtLeast(0))
        val offsetY = centerY.toInt().coerceIn(0, (srcH - cropH).coerceAtLeast(0))

        val cropped = Bitmap.createBitmap(source, offsetX, offsetY, cropW, cropH)
        val scaled = cropped.scale(targetW, targetH)
        if (cropped !== scaled && cropped !== source) {
            cropped.recycle()
        }
        return scaled
    }

    /**
     * Pure-Kotlin two-pass separable box blur executed on a smoothly downsampled buffer
     * so wallpapers blur cleanly on every API level without deprecated RenderScript.
     */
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
