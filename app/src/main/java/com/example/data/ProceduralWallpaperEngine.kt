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
    FROSTED_GLASS("Frost Glass", "Translucent panes & tactile grain"),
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
        // Rich base mesh first
        drawMeshGradient(canvas, w, h, colors, rng, scale, calm = true)

        val wf = w.toFloat()
        val hf = h.toFloat()
        val paneCount = if (calm) 4 else 6
        val paneWidth = wf / paneCount

        for (i in 0 until paneCount) {
            val left = i * paneWidth
            val right = left + paneWidth
            val accent = colors[i % colors.size]
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    left, 0f, right, 0f,
                    intArrayOf(
                        Color.argb(if (calm) 26 else 48, 255, 255, 255),
                        withAlpha(accent, if (calm) 18 else 32),
                        Color.argb(10, 0, 0, 0),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(left, 0f, right, hf, glassPaint)

            val highlightEdge = Paint().apply {
                color = Color.argb(if (calm) 34 else 60, 255, 255, 255)
                strokeWidth = max(2f, wf * 0.002f)
            }
            canvas.drawLine(left, 0f, left, hf, highlightEdge)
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
