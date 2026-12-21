package com.example.data

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class ProceduralPattern(
    val label: String,
    val subtitle: String,
) {
    MESH_GRADIENT("Mesh", "Layered silky organic color pools"),
    AURORA_WAVES("Aurora", "Luminous atmospheric ribbons"),
    FROSTED_GLASS("Frost Glass", "Diffused etched light & translucent panes"),
    LIQUID_SILK("Pleated Silk", "Flowing diagonal studio folds & satin sheen"),
    SOLAR_HALO("Halo Orb", "Minimalist eclipse glow & luminous ring"),
    PRISM_RIBBON("Prism Beams", "Refracted diagonal glass light shafts"),
    TOPO_CONTOUR("Contour", "Organic topographic lines over ambient glow"),
    AMOLED_DOT_GRID("AMOLED Grid", "True black OLED dot matrix"),
}

data class ProceduralPalettePreset(
    val id: String,
    val label: String,
    val hexColors: List<String>,
)

object ProceduralPresets {
    val palettes: List<ProceduralPalettePreset> = listOf(
        ProceduralPalettePreset("prism_noir", "Prism Noir", listOf("#11101C", "#5642E6", "#E06C4F", "#12A89D")),
        ProceduralPalettePreset("aurora_mint", "Aurora", listOf("#071318", "#0F5B5E", "#38E2B0", "#8CA0FF")),
        ProceduralPalettePreset("sunset_clay", "Terracotta", listOf("#231218", "#B94832", "#EE9B59", "#F7D3A6")),
        ProceduralPalettePreset("midnight_ink", "Midnight", listOf("#06070B", "#18244D", "#4F6FE8", "#A3C8FF")),
        ProceduralPalettePreset("rose_velvet", "Velvet Rose", listOf("#190E1A", "#6B2D5C", "#C95D7A", "#F2B6C4")),
        ProceduralPalettePreset("oled_ember", "OLED Ember", listOf("#000000", "#1E0E0A", "#E85D2A", "#FFBE5C")),
    )
}

data class ProceduralConfig(
    val pattern: ProceduralPattern = ProceduralPattern.MESH_GRADIENT,
    val hexStops: List<String> = ProceduralPresets.palettes.first().hexColors,
    val seed: Long = 104729L,
    val softGrain: Float = 0.14f,
    val patternScale: Float = 0.65f,
    val photoOverlayStrength: Float = 0.55f,
    val photoBlur: Float = 0.20f,
    val photoDim: Float = 0.16f,
) {
    fun parsedColors(): List<Int> {
        val valid = hexStops.mapNotNull { parseHexOrNull(it) }
        return when {
            valid.size >= 2 -> valid
            valid.size == 1 -> listOf(valid.first(), darkenColor(valid.first(), 0.45f))
            else -> listOf(0xFF11101C.toInt(), 0xFF5642E6.toInt(), 0xFFE06C4F.toInt())
        }
    }

    fun deriveTitle(): String = "${pattern.label} Study"

    fun describePrompt(): String = buildString {
        append("Procedural ")
        append(pattern.label)
        append(" wallpaper using colors ")
        append(hexStops.joinToString(", "))
    }

    companion object {
        fun parseHexOrNull(raw: String): Int? {
            val cleaned = raw.trim().removePrefix("#")
            val normalized = when (cleaned.length) {
                6 -> "#FF$cleaned"
                8 -> "#$cleaned"
                else -> return null
            }
            return runCatching { Color.parseColor(normalized) }.getOrNull()
        }

        private fun darkenColor(argb: Int, factor: Float): Int {
            val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
            val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
            return Color.rgb(r, g, b)
        }
    }
}

object ProceduralWallpaperEngine {

    suspend fun generate(
        config: ProceduralConfig,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        calmHomeVariant: Boolean = false,
        sourcePhoto: Bitmap? = null,
    ): Bitmap = withContext(Dispatchers.Default) {
        val (w, h) = targetDimensions(aspect, resolution)
        renderProcedural(
            config = config,
            w = w,
            h = h,
            calmHomeVariant = calmHomeVariant,
            sourcePhoto = sourcePhoto,
            grainScale = 1f,
        )
    }

    suspend fun generatePreview(
        config: ProceduralConfig,
        aspect: WallpaperAspect = WallpaperAspect.PORTRAIT_9_16,
        calmHomeVariant: Boolean = false,
        sourcePhoto: Bitmap? = null,
    ): Bitmap = withContext(Dispatchers.Default) {
        val longEdge = 560
        val (w, h) = when (aspect) {
            WallpaperAspect.PORTRAIT_9_16 -> ((longEdge * 9f / 16f).toInt()) to longEdge
            WallpaperAspect.PORTRAIT_3_4 -> ((longEdge * 3f / 4f).toInt()) to longEdge
            WallpaperAspect.SQUARE_1_1 -> 480 to 480
            WallpaperAspect.LANDSCAPE_16_9 -> longEdge to ((longEdge * 9f / 16f).toInt())
        }
        renderProcedural(
            config = config,
            w = w,
            h = h,
            calmHomeVariant = calmHomeVariant,
            sourcePhoto = sourcePhoto,
            grainScale = 0.7f,
        )
    }

    private fun renderProcedural(
        config: ProceduralConfig,
        w: Int,
        h: Int,
        calmHomeVariant: Boolean,
        sourcePhoto: Bitmap?,
        grainScale: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val colors = config.parsedColors()
        val rng = Random(config.seed)

        if (sourcePhoto != null && !sourcePhoto.isRecycled) {
            drawBasePhoto(
                canvas = canvas,
                w = w,
                h = h,
                source = sourcePhoto,
                blurAmount = if (calmHomeVariant) (config.photoBlur + 0.25f).coerceAtMost(1f) else config.photoBlur,
                dimAmount = if (calmHomeVariant) (config.photoDim + 0.20f).coerceAtMost(0.85f) else config.photoDim,
            )

            val overlayStrength = if (calmHomeVariant) {
                (config.photoOverlayStrength * 0.72f).coerceIn(0f, 1f)
            } else {
                config.photoOverlayStrength.coerceIn(0f, 1f)
            }
            if (overlayStrength > 0.02f) {
                val overlayBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val overlayCanvas = Canvas(overlayBmp)
                drawPatternLayer(overlayCanvas, w, h, config, colors, rng, calmHomeVariant)
                val blendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    alpha = (overlayStrength * 255f).toInt().coerceIn(0, 255)
                }
                canvas.drawBitmap(overlayBmp, 0f, 0f, blendPaint)
                overlayBmp.recycle()
            }
        } else {
            drawPatternLayer(canvas, w, h, config, colors, rng, calmHomeVariant)
            if (calmHomeVariant) {
                // Subtle calm veil so Home Screen app icons remain effortlessly legible
                canvas.drawColor(Color.argb(46, 8, 8, 14))
            }
        }

        val grainStrength = (if (calmHomeVariant) (config.softGrain * 0.6f) else config.softGrain) * grainScale
        if (grainStrength > 0.02f) {
            applyFineNoise(bitmap, grainStrength.coerceIn(0f, 0.35f), rng)
        }

        return bitmap
    }

    private fun drawPatternLayer(
        canvas: Canvas,
        w: Int,
        h: Int,
        config: ProceduralConfig,
        colors: List<Int>,
        rng: Random,
        calmHomeVariant: Boolean,
    ) {
        when (config.pattern) {
            ProceduralPattern.MESH_GRADIENT -> drawMeshGradient(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.AURORA_WAVES -> drawAuroraWaves(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.FROSTED_GLASS -> drawFrostedGlass(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.LIQUID_SILK -> drawLiquidSilk(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.SOLAR_HALO -> drawSolarHalo(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.PRISM_RIBBON -> drawPrismRibbon(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.TOPO_CONTOUR -> drawTopoContour(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
            ProceduralPattern.AMOLED_DOT_GRID -> drawAmoledDotGrid(canvas, w, h, colors, rng, config.patternScale, calmHomeVariant)
        }
    }

    private fun drawBasePhoto(
        canvas: Canvas,
        w: Int,
        h: Int,
        source: Bitmap,
        blurAmount: Float,
        dimAmount: Float,
    ) {
        // Fast center-crop math
        val srcRatio = source.width.toFloat() / source.height.coerceAtLeast(1).toFloat()
        val dstRatio = w.toFloat() / h.coerceAtLeast(1).toFloat()
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (source.height * dstRatio).toInt().coerceIn(1, source.width)
            val left = (source.width - cropW) / 2
            Rect(left, 0, left + cropW, source.height)
        } else {
            val cropH = (source.width / dstRatio).toInt().coerceIn(1, source.height)
            val top = (source.height - cropH) / 2
            Rect(0, top, source.width, top + cropH)
        }
        val dstRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val clampedBlur = blurAmount.coerceIn(0f, 1f)
        if (clampedBlur > 0.03f) {
            // Smooth multi-pass bilinear downscale/upscale blur (works fast on all API levels)
            val cropped = Bitmap.createBitmap(
                source,
                srcRect.left,
                srcRect.top,
                srcRect.width().coerceAtLeast(1),
                srcRect.height().coerceAtLeast(1),
            )
            val factor = 1f + clampedBlur * 22f
            val smallW = (w / factor).toInt().coerceIn(18, w)
            val smallH = (h / factor).toInt().coerceIn(18, h)
            val tiny = Bitmap.createScaledBitmap(cropped, smallW, smallH, true)
            if (cropped !== source) cropped.recycle()
            val blurred = Bitmap.createScaledBitmap(tiny, w, h, true)
            if (tiny !== blurred) tiny.recycle()
            canvas.drawBitmap(blurred, null, dstRect, paint)
            blurred.recycle()
        } else {
            canvas.drawBitmap(source, srcRect, dstRect, paint)
        }

        val clampedDim = dimAmount.coerceIn(0f, 0.85f)
        if (clampedDim > 0.01f) {
            canvas.drawColor(Color.argb((clampedDim * 255f).toInt().coerceIn(0, 220), 6, 6, 12))
        }
    }

    private fun targetDimensions(
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
    ): Pair<Int, Int> {
        val longEdge = when (resolution) {
            WallpaperResolution.RES_1K -> 1440
            WallpaperResolution.RES_2K -> 2160
            WallpaperResolution.RES_4K -> 2880
        }
        return when (aspect) {
            WallpaperAspect.PORTRAIT_9_16 -> ((longEdge * 9f / 16f).toInt()) to longEdge
            WallpaperAspect.PORTRAIT_3_4 -> ((longEdge * 3f / 4f).toInt()) to longEdge
            WallpaperAspect.SQUARE_1_1 -> (longEdge * 3 / 4) to (longEdge * 3 / 4)
            WallpaperAspect.LANDSCAPE_16_9 -> longEdge to ((longEdge * 9f / 16f).toInt())
        }
    }

    private fun drawMeshGradient(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                colors.first(), colors.last(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, basePaint)

        val blobCount = if (calm) 5 else 7
        val radiusScale = (0.55f + scale * 0.45f) * max(wf, hf)
        for (i in 0 until blobCount) {
            val c = colors[i % colors.size]
            val cx = wf * rng.nextFloat().let { 0.08f + it * 0.84f }
            val cy = hf * rng.nextFloat().let { 0.06f + it * 0.88f }
            val radius = radiusScale * (0.42f + rng.nextFloat() * 0.45f)
            val alpha = if (calm) 155 else 205
            val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(
                        withAlpha(c, alpha),
                        withAlpha(c, alpha / 2),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, radius, blobPaint)
        }
    }

    private fun drawAuroraWaves(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, hf,
                darken(colors.first(), 0.38f),
                darken(colors.last(), 0.25f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, bgPaint)

        val ribbonCount = if (calm) 3 else 5
        val blurPx = max(wf, hf) * (0.045f + (1f - scale) * 0.03f)
        for (i in 0 until ribbonCount) {
            val color = colors[(i + 1) % colors.size]
            val baseY = hf * (0.24f + i * 0.14f)
            val amplitude = hf * (0.06f + rng.nextFloat() * 0.08f) * (if (calm) 0.7f else 1f)
            val phase = rng.nextFloat() * (2f * PI.toFloat())
            val path = Path().apply {
                moveTo(-wf * 0.1f, baseY)
                val steps = 16
                for (s in 0..steps) {
                    val t = s / steps.toFloat()
                    val x = -wf * 0.1f + wf * 1.2f * t
                    val y = baseY + sin(t * 2.2f * PI.toFloat() + phase) * amplitude +
                        cos(t * 1.1f * PI.toFloat() - phase) * (amplitude * 0.4f)
                    lineTo(x, y)
                }
                lineTo(wf * 1.1f, hf * 1.1f)
                lineTo(-wf * 0.1f, hf * 1.1f)
                close()
            }

            val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                shader = LinearGradient(
                    0f, baseY - amplitude,
                    0f, baseY + hf * 0.38f,
                    intArrayOf(
                        withAlpha(color, if (calm) 125 else 185),
                        withAlpha(colors[i % colors.size], if (calm) 55 else 90),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(path, ribbonPaint)
        }
    }

    private fun drawFrostedGlass(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()

        // 1. Render vibrant mesh into an offscreen buffer and optically diffuse it like ground glass
        val rawLayer = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(rawLayer)
        drawMeshGradient(rawCanvas, w, h, colors, rng, scale, calm = false)

        val blurSampleW = (24 + ((1f - scale) * 18f)).toInt().coerceIn(18, w.coerceAtLeast(18))
        val blurSampleH = (blurSampleW * (hf / wf.coerceAtLeast(1f))).toInt().coerceIn(18, h.coerceAtLeast(18))
        val tiny = Bitmap.createScaledBitmap(rawLayer, blurSampleW, blurSampleH, true)
        rawLayer.recycle()
        val diffused = Bitmap.createScaledBitmap(tiny, w.coerceAtLeast(1), h.coerceAtLeast(1), true)
        if (tiny !== diffused) tiny.recycle()

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(diffused, 0f, 0f, bitmapPaint)
        diffused.recycle()

        // Milky frosted atmospheric haze over the diffused color field
        val frostVeilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                intArrayOf(
                    Color.argb(if (calm) 26 else 36, 255, 255, 255),
                    withAlpha(colors[1 % colors.size], 22),
                    Color.argb(14, 240, 244, 255),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, frostVeilPaint)

        // 2. Subtle smooth optical flutes (diagonal soft light dispersion — zero harsh dark lines)
        val fluteCount = ((7 + (1f - scale) * 7f).toInt()).coerceIn(6, 16)
        val diagSpan = wf * 1.6f
        val fluteWidth = diagSpan / fluteCount
        canvas.save()
        canvas.rotate(if (rng.nextBoolean()) 9f else -9f, wf * 0.5f, hf * 0.5f)
        for (i in -2 until fluteCount + 2) {
            val left = -wf * 0.3f + i * fluteWidth
            val right = left + fluteWidth
            val fluteAlpha = if (calm) 16 else 28
            val flutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left, 0f, right, 0f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(fluteAlpha, 255, 255, 255),
                        withAlpha(colors[(i.coerceAtLeast(0)) % colors.size], fluteAlpha / 2),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.22f, 0.65f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(left, -hf * 0.2f, right, hf * 1.2f, flutePaint)
        }
        canvas.restore()

        // 3. Soft floating translucent frosted glass panes with delicate specular rim light
        val paneCount = if (calm) 2 else 3
        val minDim = min(wf, hf)
        val corner = minDim * (0.06f + scale * 0.04f)
        for (p in 0 until paneCount) {
            val paneW = wf * (0.56f + rng.nextFloat() * 0.24f)
            val paneH = hf * (0.28f + rng.nextFloat() * 0.18f)
            val cx = wf * (0.30f + rng.nextFloat() * 0.42f)
            val cy = hf * (0.28f + p * 0.24f + rng.nextFloat() * 0.08f)
            val angle = (rng.nextFloat() - 0.5f) * 18f
            val rect = RectF(cx - paneW * 0.5f, cy - paneH * 0.5f, cx + paneW * 0.5f, cy + paneH * 0.5f)

            canvas.save()
            canvas.rotate(angle, cx, cy)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        Color.argb(if (calm) 28 else 42, 255, 255, 255),
                        withAlpha(colors[(p + 1) % colors.size], if (calm) 16 else 28),
                        Color.argb(8, 255, 255, 255),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, corner, corner, fillPaint)

            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = max(1.6f, minDim * 0.0022f)
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    intArrayOf(
                        Color.argb(if (calm) 44 else 72, 255, 255, 255),
                        Color.argb(12, 255, 255, 255),
                        Color.argb(if (calm) 24 else 38, 255, 255, 255),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, corner, corner, rimPaint)
            canvas.restore()
        }
    }

    private fun drawLiquidSilk(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                darken(colors.first(), 0.42f),
                darken(colors.last(), 0.30f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, basePaint)

        val foldCount = if (calm) 5 else (6 + (scale * 3).toInt())
        val blurPx = max(wf, hf) * (0.028f + (1f - scale) * 0.02f)
        val diagAngle = if (rng.nextBoolean()) -26f else 24f

        canvas.save()
        canvas.rotate(diagAngle, wf * 0.5f, hf * 0.5f)
        val spanW = wf * 1.9f
        val spanH = hf * 1.9f
        val startX = -wf * 0.45f
        val startY = -hf * 0.45f
        val bandStep = spanH / foldCount

        for (i in 0 until foldCount) {
            val foldColor = colors[i % colors.size]
            val highlightColor = blendColors(colors[(i + 1) % colors.size], Color.WHITE, 0.32f)
            val yBase = startY + i * bandStep
            val waveAmp = bandStep * (0.35f + rng.nextFloat() * 0.35f) * (0.6f + scale * 0.5f)
            val phase = rng.nextFloat() * (2f * PI.toFloat())

            val path = Path().apply {
                moveTo(startX, yBase)
                val segments = 18
                for (s in 0..segments) {
                    val t = s / segments.toFloat()
                    val x = startX + spanW * t
                    val y = yBase + sin(t * 2.4f * PI.toFloat() + phase) * waveAmp
                    lineTo(x, y)
                }
                lineTo(startX + spanW, startY + spanH)
                lineTo(startX, startY + spanH)
                close()
            }

            val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                shader = LinearGradient(
                    0f, yBase - waveAmp,
                    0f, yBase + bandStep * 1.45f,
                    intArrayOf(
                        withAlpha(highlightColor, if (calm) 115 else 190),
                        withAlpha(foldColor, if (calm) 140 else 210),
                        withAlpha(darken(foldColor, 0.32f), 175),
                    ),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(path, foldPaint)
        }
        canvas.restore()
    }

    private fun drawSolarHalo(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val primary = colors[1 % colors.size]
        val glowAccent = colors.last()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, hf,
                darken(colors.first(), 0.24f),
                darken(primary, 0.20f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, bgPaint)

        val cx = wf * (0.44f + rng.nextFloat() * 0.12f)
        val cy = hf * (0.50f + rng.nextFloat() * 0.08f)
        val minDim = min(wf, hf)
        val orbRadius = minDim * (0.20f + scale * 0.16f)
        val bloomRadius = orbRadius * 2.5f

        val outerBloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, bloomRadius,
                intArrayOf(
                    withAlpha(glowAccent, if (calm) 115 else 185),
                    withAlpha(primary, if (calm) 65 else 110),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0.28f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, bloomRadius, outerBloomPaint)

        val coronaBlurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = orbRadius * 0.20f
            maskFilter = BlurMaskFilter(orbRadius * 0.24f, BlurMaskFilter.Blur.NORMAL)
            color = withAlpha(blendColors(glowAccent, Color.WHITE, 0.45f), if (calm) 140 else 215)
        }
        canvas.drawCircle(cx, cy, orbRadius * 1.02f, coronaBlurPaint)

        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy - orbRadius * 0.14f, orbRadius,
                intArrayOf(
                    darken(colors.first(), 0.15f),
                    darken(colors.first(), 0.28f),
                    withAlpha(primary, 175),
                ),
                floatArrayOf(0f, 0.84f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, orbRadius, corePaint)

        val rimHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, minDim * 0.004f)
            shader = LinearGradient(
                cx - orbRadius, cy - orbRadius, cx + orbRadius, cy + orbRadius,
                intArrayOf(
                    Color.argb(if (calm) 120 else 195, 255, 255, 255),
                    withAlpha(glowAccent, if (calm) 95 else 160),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, orbRadius, rimHighlightPaint)
    }

    private fun drawPrismRibbon(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                darken(colors.first(), 0.34f),
                darken(colors[1 % colors.size], 0.38f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, basePaint)

        val shaftCount = if (calm) 4 else 6
        val blurPx = max(wf, hf) * 0.018f
        val baseAngle = (rng.nextFloat() - 0.5f) * 34f
        canvas.save()
        canvas.rotate(baseAngle, wf * 0.5f, hf * 0.5f)

        for (i in 0 until shaftCount) {
            val c1 = colors[i % colors.size]
            val c2 = colors[(i + 1) % colors.size]
            val widthFactor = (0.18f + rng.nextFloat() * 0.22f) * (0.65f + scale * 0.55f)
            val shaftW = wf * widthFactor
            val left = wf * (-0.25f + (i / shaftCount.toFloat()) * 1.15f + (rng.nextFloat() - 0.5f) * 0.14f)
            val right = left + shaftW

            val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
                shader = LinearGradient(
                    left, 0f, right, 0f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(c1, if (calm) 85 else 135),
                        withAlpha(blendColors(c2, Color.WHITE, 0.35f), if (calm) 110 else 175),
                        withAlpha(c2, if (calm) 45 else 80),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(left, -hf * 0.4f, right, hf * 1.4f, beamPaint)

            val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = max(1.8f, wf * 0.0028f)
                color = Color.argb(if (calm) 42 else 82, 255, 255, 255)
            }
            val rayX = left + shaftW * 0.52f
            canvas.drawLine(rayX, -hf * 0.4f, rayX, hf * 1.4f, rayPaint)
        }
        canvas.restore()
    }

    private fun drawTopoContour(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        drawMeshGradient(canvas, w, h, colors, rng, scale, calm = true)

        val wf = w.toFloat()
        val hf = h.toFloat()
        val minDim = min(wf, hf)
        val cx = wf * (0.35f + rng.nextFloat() * 0.30f)
        val cy = hf * (0.38f + rng.nextFloat() * 0.26f)
        val ringCount = if (calm) 11 else (12 + ((1f - scale) * 12).toInt())
        val maxRadius = max(wf, hf) * (0.72f + scale * 0.22f)
        val phase1 = rng.nextFloat() * (2f * PI.toFloat())
        val phase2 = rng.nextFloat() * (2f * PI.toFloat())
        val lineAccent = blendColors(colors[1 % colors.size], Color.WHITE, 0.48f)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.4f, minDim * 0.0022f)
        }

        val steps = 96
        for (ring in 1..ringCount) {
            val tRing = ring / ringCount.toFloat()
            val baseR = maxRadius * (0.08f + tRing * 0.92f)
            val path = Path()
            for (s in 0..steps) {
                val theta = (s / steps.toFloat()) * (2f * PI.toFloat())
                val wobble = 1f +
                    0.16f * sin(2f * theta + phase1 + tRing * 1.4f) +
                    0.10f * cos(3f * theta - phase2) +
                    0.05f * sin(5f * theta + phase1 * 0.7f)
                val r = baseR * wobble
                val x = cx + cos(theta) * r
                val y = cy + sin(theta) * r
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val alpha = ((1f - tRing * 0.55f) * (if (calm) 78f else 128f)).toInt().coerceIn(22, 160)
            strokePaint.color = withAlpha(
                blendColors(lineAccent, colors.last(), tRing),
                alpha,
            )
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawAmoledDotGrid(
        canvas: Canvas,
        w: Int,
        h: Int,
        colors: List<Int>,
        rng: Random,
        scale: Float,
        calm: Boolean,
    ) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        canvas.drawColor(Color.BLACK)

        // Subtle ambient glow pool behind the dots
        val primary = colors.getOrElse(1) { colors.first() }
        val secondary = colors.last()
        val glowCenterX = wf * (0.3f + rng.nextFloat() * 0.4f)
        val glowCenterY = hf * (0.28f + rng.nextFloat() * 0.44f)
        val glowRadius = max(wf, hf) * (0.48f + scale * 0.25f)

        val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowCenterX, glowCenterY, glowRadius,
                intArrayOf(
                    withAlpha(primary, if (calm) 55 else 92),
                    withAlpha(secondary, if (calm) 22 else 40),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(glowCenterX, glowCenterY, glowRadius, ambientPaint)

        // Precision dot matrix whose brightness responds to distance from glow focal point
        val spacing = (min(wf, hf) / (26f + (1f - scale) * 18f)).coerceAtLeast(18f)
        val maxDotRadius = spacing * (if (calm) 0.16f else 0.22f)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cols = (wf / spacing).toInt() + 1
        val rows = (hf / spacing).toInt() + 1

        for (r in 0..rows) {
            val y = r * spacing + spacing * 0.5f
            for (c in 0..cols) {
                val x = c * spacing + spacing * 0.5f
                val dx = x - glowCenterX
                val dy = y - glowCenterY
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                val falloff = (1f - (dist / glowRadius)).coerceIn(0.08f, 1f)
                val dotColor = blendColors(primary, secondary, (r.toFloat() / rows.coerceAtLeast(1)))
                dotPaint.color = withAlpha(dotColor, (falloff * (if (calm) 150 else 235)).toInt().coerceIn(18, 255))
                val radius = maxDotRadius * (0.35f + falloff * 0.65f)
                canvas.drawCircle(x, y, radius, dotPaint)
            }
        }
    }

    private fun applyFineNoise(bitmap: Bitmap, strength: Float, rng: Random) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val amp = (strength * 44f).toInt().coerceAtLeast(1)
        val span = amp * 2 + 1
        for (i in pixels.indices) {
            val p = pixels[i]
            val delta = rng.nextInt(span) - amp
            val r = (((p shr 16) and 0xFF) + delta).coerceIn(0, 255)
            val g = (((p shr 8) and 0xFF) + delta).coerceIn(0, 255)
            val b = ((p and 0xFF) + delta).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        (alpha.coerceIn(0, 255) shl 24) or (argb and 0x00FFFFFF)

    private fun darken(argb: Int, factor: Float): Int {
        val r = (((argb shr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendColors(c1: Int, c2: Int, t: Float): Int {
        val clamped = t.coerceIn(0f, 1f)
        val r = (((c1 shr 16) and 0xFF) * (1f - clamped) + ((c2 shr 16) and 0xFF) * clamped).toInt()
        val g = (((c1 shr 8) and 0xFF) * (1f - clamped) + ((c2 shr 8) and 0xFF) * clamped).toInt()
        val b = ((c1 and 0xFF) * (1f - clamped) + (c2 and 0xFF) * clamped).toInt()
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }
}
