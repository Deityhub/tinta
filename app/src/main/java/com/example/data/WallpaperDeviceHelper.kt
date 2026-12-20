package com.example.data

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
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
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceBitmap = loadBitmap(item)
            val wallpaperManager = WallpaperManager.getInstance(context)
            val metrics = context.resources.displayMetrics
            val screenW = metrics.widthPixels.coerceAtLeast(1080)
            val screenH = metrics.heightPixels.coerceAtLeast(1920)
            val scaledBitmap = centerCropBitmap(sourceBitmap, screenW, screenH)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val flags = when (target) {
                    WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                wallpaperManager.setBitmap(scaledBitmap, null, true, flags)
            } else {
                wallpaperManager.setBitmap(scaledBitmap)
            }

            if (scaledBitmap !== sourceBitmap) {
                scaledBitmap.recycle()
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

    private fun centerCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val srcW = source.width
        val srcH = source.height
        if (srcW == targetW && srcH == targetH) return source

        val srcRatio = srcW.toFloat() / srcH.toFloat()
        val targetRatio = targetW.toFloat() / targetH.toFloat()

        val (cropW, cropH, offsetX, offsetY) = if (srcRatio > targetRatio) {
            val w = (srcH * targetRatio).toInt().coerceIn(1, srcW)
            CropRegion(w, srcH, (srcW - w) / 2, 0)
        } else {
            val h = (srcW / targetRatio).toInt().coerceIn(1, srcH)
            CropRegion(srcW, h, 0, (srcH - h) / 2)
        }

        val cropped = Bitmap.createBitmap(source, offsetX, offsetY, cropW, cropH)
        val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        if (cropped !== scaled && cropped !== source) {
            cropped.recycle()
        }
        return scaled
    }

    private data class CropRegion(val width: Int, val height: Int, val x: Int, val y: Int)
}
