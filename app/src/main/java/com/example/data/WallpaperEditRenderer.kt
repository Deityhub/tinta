package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.scale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure math & bitmap rendering pipeline shared between in-app previews
 * (WallpaperPreviewScreen, LiveWallpaperSheet) and device exports/applies
 * (WallpaperDeviceHelper) so edits match 1:1.
 */
object WallpaperEditRenderer {
    const val MAX_DIM_ALPHA = 0.7f
    const val MAX_SCRIM_ALPHA = 0.7f
    const val TOP_SCRIM_END_FRACTION = 0.42f
    const val BOTTOM_SCRIM_START_FRACTION = 0.62f
    const val MAX_VIGNETTE = 0.85f
    const val VIGNETTE_INNER_STOP = 0.48f
    const val VIGNETTE_RADIUS_FACTOR = 0.72f
    const val VIGNETTE_ALPHA_MULTIPLIER = 0.85f
    const val MAX_OLED_BOOST = 0.45f
    const val MAX_GRAIN = 0.45f
    const val GRAIN_AMPLITUDE_SCALE = 68f
    const val GRAIN_RANDOM_SEED = 42
    const val BLUR_REFERENCE_WIDTH_DP = 360f
    const val SKIA_RADIUS_TO_SIGMA = 0.57735f
    const val PREVIEW_MAX_DIMENSION = 720
    const val GRAIN_TILE_SIZE = 256

    data class CropRect(
        val left: Int,
        val top: Int,
        val width: Int,
        val height: Int,
    )

    data class BlurParams(
        val sigmaPx: Float,
        val downsampleFactor: Int,
        val scaledRadius: Int,
    )

    fun needsColorMatrix(editParams: WallpaperEditParams): Boolean =
        abs(editParams.brightness) > 0.005f ||
            abs(editParams.contrast - 1f) > 0.01f ||
            abs(editParams.saturation - 1f) > 0.01f ||
            abs(editParams.warmth) > 0.005f

    fun needsRotationOrFlip(editParams: WallpaperEditParams): Boolean {
        val rot = ((editParams.rotationDegrees % 360) + 360) % 360
        return rot != 0 || editParams.flipHorizontal
    }

    /**
     * Returns true when Compose cannot match the exported bitmap accurately via GPU layers alone
     * and should render through [processPreviewBitmap] instead.
     */
    fun needsPixelPreviewBitmap(editParams: WallpaperEditParams): Boolean =
        editParams.oledBlackBoost > 0.005f ||
            editParams.blurRadius > 0 ||
            needsRotationOrFlip(editParams)

    fun clampedDimAlpha(dimAlpha: Float): Float = dimAlpha.coerceIn(0f, MAX_DIM_ALPHA)

    fun clampedScrimAlpha(scrimAlpha: Float): Float = scrimAlpha.coerceIn(0f, MAX_SCRIM_ALPHA)

    fun effectiveVignetteAlpha(vignette: Float): Float =
        (vignette.coerceIn(0f, MAX_VIGNETTE) * VIGNETTE_ALPHA_MULTIPLIER).coerceIn(0f, MAX_VIGNETTE)

    fun vignetteRadius(width: Float, height: Float): Float = max(width, height) * VIGNETTE_RADIUS_FACTOR

    fun oledThreshold(strength: Float): Int =
        (strength.coerceIn(0f, MAX_OLED_BOOST) * 255f).toInt().coerceIn(8, 120)

    fun grainAmplitude(intensity: Float): Int =
        (intensity.coerceIn(0f, MAX_GRAIN) * GRAIN_AMPLITUDE_SCALE).toInt().coerceAtLeast(1)

    /**
     * Computes target screen dimensions preserving exact device aspect ratio so exports
     * never crop differently than the on-screen preview (e.g. 720x1600 -> 1080x2400).
     */
    fun normalizeScreenDimensions(rawW: Int, rawH: Int, minShortSide: Int = 1080, maxLongSide: Int = 3840): Pair<Int, Int> {
        val safeW = rawW.coerceAtLeast(1)
        val safeH = rawH.coerceAtLeast(1)
        val shortSide = min(safeW, safeH)
        val longSide = max(safeW, safeH)

        var scale = 1f
        if (shortSide < minShortSide) {
            scale = minShortSide.toFloat() / shortSide.toFloat()
        }
        if (longSide * scale > maxLongSide) {
            scale = maxLongSide.toFloat() / longSide.toFloat()
        }

        val outW = (safeW * scale).roundToInt().coerceAtLeast(1)
        val outH = (safeH * scale).roundToInt().coerceAtLeast(1)
        return outW to outH
    }

    /**
     * Computes Gaussian-equivalent blur parameters matching dp-scaled preview blur across
     * arbitrary output resolutions (phone screen, 4K export, or downscaled preview).
     */
    fun computeBlurParams(blurRadius: Int, width: Int, height: Int): BlurParams {
        val clampedRadius = blurRadius.coerceIn(1, 25)
        val minDim = min(width, height).coerceAtLeast(1).toFloat()
        val radiusPx = clampedRadius * (minDim / BLUR_REFERENCE_WIDTH_DP)
        val sigmaPx = radiusPx * SKIA_RADIUS_TO_SIGMA + 0.5f
        val minFactor = if (max(width, height) > 1400) 2 else 1
        val factor = (sigmaPx / 4.5f).toInt().coerceIn(minFactor, 8)
        val scaledRadius = (sigmaPx / factor).roundToInt().coerceAtLeast(1)
        return BlurParams(
            sigmaPx = sigmaPx,
            downsampleFactor = factor,
            scaledRadius = scaledRadius,
        )
    }

    /**
     * Computes the exact source crop rectangle corresponding to ContentScale.Crop +
     * cropAlignment + center-pivoted zoom + container-fraction pan in WallpaperPreviewScreen.
     */
    fun computeCropRect(
        srcW: Int,
        srcH: Int,
        targetW: Int,
        targetH: Int,
        editParams: WallpaperEditParams,
    ): CropRect {
        val safeSrcW = srcW.coerceAtLeast(1)
        val safeSrcH = srcH.coerceAtLeast(1)
        val zoom = editParams.scale.coerceIn(1f, 3f)
        val srcRatio = safeSrcW.toFloat() / safeSrcH.toFloat()
        val targetRatio = targetW.coerceAtLeast(1).toFloat() / targetH.coerceAtLeast(1).toFloat()

        val baseCropW: Float
        val baseCropH: Float
        if (srcRatio > targetRatio) {
            baseCropH = safeSrcH.toFloat()
            baseCropW = safeSrcH * targetRatio
        } else {
            baseCropW = safeSrcW.toFloat()
            baseCropH = safeSrcW / targetRatio
        }

        val cropW = (baseCropW / zoom).roundToInt().coerceIn(1, safeSrcW)
        val cropH = (baseCropH / zoom).roundToInt().coerceIn(1, safeSrcH)

        // Match Compose graphicsLayer scaling around the center of the aligned base crop window
        val baseTop = when (editParams.cropAlignment) {
            CropAlignment.TOP -> (baseCropH - cropH) / 2f
            CropAlignment.CENTER -> (safeSrcH - cropH) / 2f
            CropAlignment.BOTTOM -> safeSrcH - (baseCropH + cropH) / 2f
        }

        val visiblePanSpanX = baseCropW / zoom
        val visiblePanSpanY = baseCropH / zoom

        val rawLeft = (safeSrcW - cropW) / 2f - editParams.offsetXFraction * visiblePanSpanX
        val rawTop = baseTop - editParams.offsetYFraction * visiblePanSpanY

        val left = rawLeft.roundToInt().coerceIn(0, (safeSrcW - cropW).coerceAtLeast(0))
        val top = rawTop.roundToInt().coerceIn(0, (safeSrcH - cropH).coerceAtLeast(0))
        return CropRect(left = left, top = top, width = cropW, height = cropH)
    }

    fun applyOledCrushToPixels(pixels: IntArray, strength: Float) {
        val threshold = oledThreshold(strength)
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
    }

    fun applyFilmGrainToPixels(pixels: IntArray, intensity: Float, seed: Int = GRAIN_RANDOM_SEED) {
        val rng = Random(seed)
        val amplitude = grainAmplitude(intensity)
        val doubleAmp = amplitude * 2 + 1
        for (i in pixels.indices) {
            val noise = rng.nextInt(doubleAmp) - amplitude
            val p = pixels[i]
            val r = (((p shr 16) and 0xFF) + noise).coerceIn(0, 255)
            val g = (((p shr 8) and 0xFF) + noise).coerceIn(0, 255)
            val b = ((p and 0xFF) + noise).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    /**
     * Generates a reusable monochrome grain overlay tile at [MAX_GRAIN] amplitude so the UI
     * can scale its layer alpha smoothly at 60+ FPS with zero allocations while sliding.
     */
    fun createMaxGrainTileBitmap(size: Int = GRAIN_TILE_SIZE): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(GRAIN_RANDOM_SEED)
        val amplitude = grainAmplitude(MAX_GRAIN)
        val doubleAmp = amplitude * 2 + 1
        for (i in pixels.indices) {
            val noise = rng.nextInt(doubleAmp) - amplitude
            pixels[i] = if (noise >= 0) {
                (noise shl 24) or 0x00FFFFFF
            } else {
                ((-noise) shl 24)
            }
        }
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, size, 0, 0, size, size)
        }
    }

    fun downscaleForPreview(source: Bitmap, maxSide: Int = PREVIEW_MAX_DIMENSION): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxSide) return source
        val scale = maxSide.toFloat() / longest.toFloat()
        val outW = (w * scale).roundToInt().coerceAtLeast(1)
        val outH = (h * scale).roundToInt().coerceAtLeast(1)
        return source.scale(outW, outH)
    }

    /**
     * Fast preview bitmap pipeline mirroring export order for pixel-level effects:
     * rotate/flip -> tone ColorMatrix -> OLED black crush -> Gaussian-matched blur.
     * Zoom/pan/cropAlignment/dim/scrims/vignette/grain stay GPU-composited for instant responsiveness.
     * Never recycles [source].
     */
    fun processPreviewBitmap(
        source: Bitmap,
        editParams: WallpaperEditParams,
    ): Bitmap {
        var working = transformBitmap(source, editParams.rotationDegrees, editParams.flipHorizontal)

        if (needsColorMatrix(editParams)) {
            val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(editParams.toColorMatrixArray()))
            }
            canvas.drawBitmap(working, 0f, 0f, paint)
            if (working !== source) working.recycle()
            working = out
        }

        if (editParams.oledBlackBoost > 0.005f) {
            working = applyOledBlackCrush(working, source, editParams.oledBlackBoost)
        }

        if (editParams.blurRadius > 0) {
            val blurred = applyFastBoxBlur(working, editParams.blurRadius)
            if (working !== source && working !== blurred) working.recycle()
            working = blurred
        }

        // Return an independent copy if nothing created a new bitmap so UI callers never alias cache
        return if (working === source) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            working
        }
    }

    /**
     * Full-resolution export/apply pipeline. Never recycles [source].
     */
    fun processBitmapForWallpaper(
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

        if (needsColorMatrix(editParams)) {
            val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(editParams.toColorMatrixArray()))
            }
            canvas.drawBitmap(working, 0f, 0f, paint)
            if (working !== source) working.recycle()
            working = out
        }

        if (editParams.oledBlackBoost > 0.005f) {
            working = applyOledBlackCrush(working, source, editParams.oledBlackBoost)
        }

        if (editParams.blurRadius > 0) {
            val blurred = applyFastBoxBlur(working, editParams.blurRadius)
            if (working !== source && working !== blurred) working.recycle()
            working = blurred
        }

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
                val alphaInt = (clampedDimAlpha(editParams.dimAlpha) * 255f).roundToInt()
                canvas.drawColor(Color.argb(alphaInt, 0, 0, 0))
            }

            if (editParams.topScrimAlpha > 0.005f) {
                val topAlpha = (clampedScrimAlpha(editParams.topScrimAlpha) * 255f).roundToInt()
                val paint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, h * TOP_SCRIM_END_FRACTION,
                        Color.argb(topAlpha, 0, 0, 0),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w, h * TOP_SCRIM_END_FRACTION, paint)
            }

            if (editParams.bottomScrimAlpha > 0.005f) {
                val bottomAlpha = (clampedScrimAlpha(editParams.bottomScrimAlpha) * 255f).roundToInt()
                val paint = Paint().apply {
                    shader = LinearGradient(
                        0f, h * BOTTOM_SCRIM_START_FRACTION, 0f, h,
                        Color.TRANSPARENT,
                        Color.argb(bottomAlpha, 0, 0, 0),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, h * BOTTOM_SCRIM_START_FRACTION, w, h, paint)
            }

            if (editParams.vignette > 0.005f) {
                val edgeAlpha = (effectiveVignetteAlpha(editParams.vignette) * 255f).roundToInt()
                val radius = vignetteRadius(w, h)
                val paint = Paint().apply {
                    shader = RadialGradient(
                        w / 2f, h / 2f, radius,
                        intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(edgeAlpha, 0, 0, 0)),
                        floatArrayOf(0f, VIGNETTE_INNER_STOP, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w, h, paint)
            }

            if (editParams.grain > 0.005f) {
                applyFilmGrain(mutable, editParams.grain)
            }

            working = mutable
        }

        return working
    }

    fun transformBitmap(source: Bitmap, rotationDegrees: Int, flipHorizontal: Boolean): Bitmap {
        val rot = ((rotationDegrees % 360) + 360) % 360
        if (rot == 0 && !flipHorizontal) return source
        val matrix = Matrix().apply {
            if (flipHorizontal) postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            if (rot != 0) postRotate(rot.toFloat())
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    fun applyOledBlackCrush(current: Bitmap, source: Bitmap, strength: Float): Bitmap {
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
        applyOledCrushToPixels(pixels, strength)
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    fun applyFilmGrain(bitmap: Bitmap, intensity: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        applyFilmGrainToPixels(pixels, intensity)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    fun cropBitmapWithEdits(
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
            abs(editParams.offsetXFraction) <= 0.005f &&
            abs(editParams.offsetYFraction) <= 0.005f
        ) {
            return source
        }

        val rect = computeCropRect(srcW, srcH, targetW, targetH, editParams)
        val cropped = Bitmap.createBitmap(source, rect.left, rect.top, rect.width, rect.height)
        val scaled = cropped.scale(targetW, targetH)
        if (cropped !== scaled && cropped !== source) {
            cropped.recycle()
        }
        return scaled
    }

    /**
     * 3-pass separable box blur approximating Skia's Gaussian blur radius closely.
     */
    fun applyFastBoxBlur(source: Bitmap, blurRadius: Int): Bitmap {
        val params = computeBlurParams(blurRadius, source.width, source.height)
        val factor = params.downsampleFactor
        val smallW = (source.width / factor).coerceAtLeast(24)
        val smallH = (source.height / factor).coerceAtLeast(24)
        val small = if (factor > 1) source.scale(smallW, smallH) else source
        val scaledRadius = params.scaledRadius

        val pixels = IntArray(smallW * smallH)
        val temp = IntArray(smallW * smallH)
        small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)

        repeat(3) {
            boxBlurPass(pixels, temp, smallW, smallH, scaledRadius, horizontal = true)
            boxBlurPass(temp, pixels, smallW, smallH, scaledRadius, horizontal = false)
        }

        val blurredSmall = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        blurredSmall.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (small !== source) small.recycle()

        if (smallW == source.width && smallH == source.height) {
            return blurredSmall
        }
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
