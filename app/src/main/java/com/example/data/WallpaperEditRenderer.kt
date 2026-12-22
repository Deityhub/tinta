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
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure math & bitmap rendering pipeline shared between in-app preview
 * (WallpaperPreviewScreen) and device exports/applies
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
    const val PREVIEW_MAX_DIMENSION = 2560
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

    fun hasFramingCropOrZoom(editParams: WallpaperEditParams): Boolean =
        editParams.scale > 1.01f ||
            abs(editParams.offsetXFraction) > 0.005f ||
            abs(editParams.offsetYFraction) > 0.005f ||
            editParams.cropAlignment != CropAlignment.CENTER

    /**
     * Returns true when Compose cannot match the exported bitmap accurately via GPU layers alone
     * and should render through [processPreviewBitmap] instead.
     * Note: flipHorizontal alone (with rotationDegrees == 0) runs losslessly on GPU via graphicsLayer.
     */
    fun needsPixelPreviewBitmap(editParams: WallpaperEditParams): Boolean {
        val rot = ((editParams.rotationDegrees % 360) + 360) % 360
        return editParams.oledBlackBoost > 0.005f ||
            editParams.blurRadius > 0 ||
            editParams.sharpness > 0.005f ||
            editParams.deband > 0.005f ||
            rot != 0
    }

    fun clampedDimAlpha(dimAlpha: Float): Float = dimAlpha.coerceIn(0f, MAX_DIM_ALPHA)

    fun clampedScrimAlpha(scrimAlpha: Float): Float = scrimAlpha.coerceIn(0f, MAX_SCRIM_ALPHA)

    fun effectiveVignetteAlpha(vignette: Float): Float =
        (vignette.coerceIn(0f, MAX_VIGNETTE) * VIGNETTE_ALPHA_MULTIPLIER).coerceIn(0f, MAX_VIGNETTE)

    fun vignetteRadius(width: Float, height: Float): Float = max(width, height) * VIGNETTE_RADIUS_FACTOR

    fun oledThreshold(strength: Float): Int {
        val s = strength.coerceIn(0f, MAX_OLED_BOOST)
        if (s <= 0.002f) return 0
        return (s * 0.28f * 255f).roundToInt().coerceIn(0, 40)
    }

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

    /**
     * Smooth, hue-preserving OLED shadow toe curve.
     * Deepest shadows fade smoothly to true #000000 so OLED subpixels turn off without
     * hard contour cliffs, banding, or per-channel hue shifts in dark colors and midtones.
     */
    fun applyOledCrushToPixels(pixels: IntArray, strength: Float) {
        val s = strength.coerceIn(0f, MAX_OLED_BOOST)
        if (s <= 0.002f) return

        val blackFloor = s * 0.28f
        val kneeTop = (blackFloor + 0.16f + s * 0.32f).coerceAtMost(0.68f)
        val kneeSpan = (kneeTop - blackFloor).coerceAtLeast(1e-4f)

        // Precompute luminance -> scalar gain LUT so R:G:B hue ratios are preserved identically
        val gainLut = FloatArray(256)
        for (l in 0..255) {
            val lumaNorm = l / 255f
            gainLut[l] = when {
                lumaNorm <= blackFloor -> 0f
                lumaNorm >= kneeTop -> 1f
                else -> {
                    val t = (lumaNorm - blackFloor) / kneeSpan
                    t * t * (3f - 2f * t)
                }
            }
        }

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val luma = (r * 77 + g * 150 + b * 29) shr 8
            val gain = gainLut[luma]
            if (gain <= 0f) {
                pixels[i] = 0xFF000000.toInt()
            } else if (gain < 1f) {
                val nr = (r * gain).roundToInt().coerceIn(0, 255)
                val ng = (g * gain).roundToInt().coerceIn(0, 255)
                val nb = (b * gain).roundToInt().coerceIn(0, 255)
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
        return scaleBitmapHighQuality(source, outW, outH)
    }

    /**
     * Resolves export dimensions for Save Copy / Download so uncropped edits preserve exact
     * native source resolution, and cropped/zoomed edits preserve at least screen resolution
     * and never discard higher-resolution source detail (up to 3840px).
     */
    fun resolveExportDimensions(
        srcW: Int,
        srcH: Int,
        screenW: Int,
        screenH: Int,
        editParams: WallpaperEditParams,
    ): Pair<Int, Int> {
        val rot = ((editParams.rotationDegrees % 360) + 360) % 360
        val orientedW = if (rot == 90 || rot == 270) srcH else srcW
        val orientedH = if (rot == 90 || rot == 270) srcW else srcH

        if (!hasFramingCropOrZoom(editParams)) {
            return orientedW.coerceAtLeast(1) to orientedH.coerceAtLeast(1)
        }

        val rect = computeCropRect(orientedW, orientedH, screenW, screenH, editParams)
        val targetW = max(screenW, rect.width).coerceAtMost(3840)
        val aspect = screenW.coerceAtLeast(1).toFloat() / screenH.coerceAtLeast(1).toFloat()
        var outW = targetW
        var outH = (outW / aspect).roundToInt().coerceAtLeast(1)
        if (outH > 3840) {
            outH = 3840
            outW = (outH * aspect).roundToInt().coerceAtLeast(1)
        }
        return outW to outH
    }

    /**
     * High-quality ARGB_8888 scaler using progressive 2x mipmap steps for large downscales
     * and filtered, dithered Canvas sampling so edits never introduce pixelation or banding.
     */
    fun scaleBitmapHighQuality(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val safeW = targetW.coerceAtLeast(1)
        val safeH = targetH.coerceAtLeast(1)
        if (source.width == safeW && source.height == safeH) return source

        var current = source
        while (current.width / 2 >= safeW && current.height / 2 >= safeH) {
            val nextW = (current.width / 2).coerceAtLeast(safeW)
            val nextH = (current.height / 2).coerceAtLeast(safeH)
            val step = Bitmap.createBitmap(nextW, nextH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(step)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(
                current,
                Rect(0, 0, current.width, current.height),
                RectF(0f, 0f, nextW.toFloat(), nextH.toFloat()),
                paint,
            )
            if (current !== source && !current.isRecycled) current.recycle()
            current = step
        }

        if (current.width == safeW && current.height == safeH) {
            return current
        }

        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(
            current,
            Rect(0, 0, current.width, current.height),
            RectF(0f, 0f, safeW.toFloat(), safeH.toFloat()),
            paint,
        )
        if (current !== source && !current.isRecycled) current.recycle()
        return out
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

        if (editParams.sharpness > 0.005f) {
            working = applySharpness(working, source, editParams.sharpness)
        }

        if (editParams.deband > 0.005f) {
            working = applyDeband(working, source, editParams.deband)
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

        if (editParams.sharpness > 0.005f) {
            working = applySharpness(working, source, editParams.sharpness)
        }

        if (editParams.deband > 0.005f) {
            working = applyDeband(working, source, editParams.deband)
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

    /**
     * Pure-Kotlin edge-aware unsharp mask sharpening.
     * Enhances micro-contrast along edges while suppressing flat-area noise amplification.
     */
    fun applySharpnessToPixels(pixels: IntArray, width: Int, height: Int, strength: Float) {
        val amount = strength.coerceIn(0f, 1f) * 1.45f
        if (amount <= 0.01f || width < 3 || height < 3) return
        val copy = pixels.copyOf()
        for (y in 1 until height - 1) {
            val row = y * width
            val rowUp = (y - 1) * width
            val rowDown = (y + 1) * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val c = copy[idx]
                val l = copy[idx - 1]
                val rt = copy[idx + 1]
                val u = copy[rowUp + x]
                val d = copy[rowDown + x]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((l shr 16) and 0xFF) + ((rt shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) shr 2
                val avgG = (((l shr 8) and 0xFF) + ((rt shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) shr 2
                val avgB = ((l and 0xFF) + (rt and 0xFF) + (u and 0xFF) + (d and 0xFF)) shr 2

                val dr = cr - avgR
                val dg = cg - avgG
                val db = cb - avgB

                // Small coring threshold avoids boosting flat-sky compression noise
                val nr = if (abs(dr) <= 2) cr else (cr + (dr * amount)).roundToInt().coerceIn(0, 255)
                val ng = if (abs(dg) <= 2) cg else (cg + (dg * amount)).roundToInt().coerceIn(0, 255)
                val nb = if (abs(db) <= 2) cb else (cb + (db * amount)).roundToInt().coerceIn(0, 255)
                pixels[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
    }

    /**
     * Pure-Kotlin gradient de-banding: smooths low-contrast stair-step bands without softening edges,
     * followed by subtle deterministic interleaved dithering for clean 8-bit OLED gradients.
     */
    fun applyDebandToPixels(pixels: IntArray, width: Int, height: Int, strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        if (s <= 0.01f || width < 3 || height < 3) return
        val copy = pixels.copyOf()
        val threshold = (4f + s * 14f).roundToInt()
        val ditherAmp = s * 2.2f
        val stride = (1 + (s * 2f).roundToInt()).coerceAtLeast(1)

        for (y in 0 until height) {
            val row = y * width
            val yUp = (y - stride).coerceAtLeast(0) * width
            val yDn = (y + stride).coerceAtMost(height - 1) * width
            for (x in 0 until width) {
                val idx = row + x
                val c = copy[idx]
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val xLt = (x - stride).coerceAtLeast(0)
                val xRt = (x + stride).coerceAtMost(width - 1)
                val n1 = copy[row + xLt]
                val n2 = copy[row + xRt]
                val n3 = copy[yUp + x]
                val n4 = copy[yDn + x]

                val avgR = (((n1 shr 16) and 0xFF) + ((n2 shr 16) and 0xFF) + ((n3 shr 16) and 0xFF) + ((n4 shr 16) and 0xFF)) shr 2
                val avgG = (((n1 shr 8) and 0xFF) + ((n2 shr 8) and 0xFF) + ((n3 shr 8) and 0xFF) + ((n4 shr 8) and 0xFF)) shr 2
                val avgB = ((n1 and 0xFF) + (n2 and 0xFF) + (n3 and 0xFF) + (n4 and 0xFF)) shr 2

                val outR: Float
                val outG: Float
                val outB: Float
                if (abs(cr - avgR) <= threshold && abs(cg - avgG) <= threshold && abs(cb - avgB) <= threshold) {
                    val blend = 0.55f * s + 0.25f
                    outR = cr + (avgR - cr) * blend
                    outG = cg + (avgG - cg) * blend
                    outB = cb + (avgB - cb) * blend
                } else {
                    outR = cr.toFloat()
                    outG = cg.toFloat()
                    outB = cb.toFloat()
                }

                // Deterministic interleaved gradient noise breaks up 8-bit quantization bands
                val ign = ((52.9829189f * ((0.06711056f * x + 0.00583715f * y) % 1f)) % 1f)
                val dither = (ign - 0.5f) * 2f * ditherAmp
                val nr = (outR + dither).roundToInt().coerceIn(0, 255)
                val ng = (outG + dither).roundToInt().coerceIn(0, 255)
                val nb = (outB + dither).roundToInt().coerceIn(0, 255)
                pixels[idx] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
    }

    private fun applySharpness(current: Bitmap, source: Bitmap, strength: Float): Bitmap {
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
        applySharpnessToPixels(pixels, w, h, strength)
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    private fun applyDeband(current: Bitmap, source: Bitmap, strength: Float): Bitmap {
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
        applyDebandToPixels(pixels, w, h, strength)
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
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
        val cropped = if (rect.left == 0 && rect.top == 0 && rect.width == srcW && rect.height == srcH) {
            source
        } else {
            Bitmap.createBitmap(source, rect.left, rect.top, rect.width, rect.height)
        }
        val scaled = scaleBitmapHighQuality(cropped, targetW, targetH)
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
        val small = if (factor > 1) scaleBitmapHighQuality(source, smallW, smallH) else source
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
        val result = scaleBitmapHighQuality(blurredSmall, source.width, source.height)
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
