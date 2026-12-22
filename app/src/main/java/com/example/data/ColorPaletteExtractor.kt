package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ColorFamily(val label: String, val swatchHex: Long) {
    ALL("All Colors", 0xFF8C7DFF),
    OLED("Dark / OLED", 0xFF141418),
    COOL("Cool Blue", 0xFF2E6DA4),
    VIOLET("Violet", 0xFF7B57C2),
    WARM("Warm", 0xFFD96443),
    EMERALD("Green / Teal", 0xFF1F7A65),
    NEUTRAL("Neutral", 0xFF8E9099),
}

enum class WallpaperMood(val label: String) {
    ALL("All Moods"),
    OLED_DARK("OLED Dark"),
    CALM_MINIMAL("Calm"),
    VIBRANT_BOLD("Vibrant"),
    WARM_COZY("Warm"),
    COOL_AIRY("Cool"),
}

data class ExtractedPalette(
    val dominantColors: List<Int> = emptyList(),
    val primaryFamily: ColorFamily = ColorFamily.NEUTRAL,
    val averageLuminance: Float = 0.5f,
    val averageSaturation: Float = 0.3f,
    val darkRatio: Float = 0f,
    val mood: WallpaperMood = WallpaperMood.CALM_MINIMAL,
)

object ColorPaletteExtractor {
    suspend fun extractFromBitmap(bitmap: Bitmap): ExtractedPalette = withContext(Dispatchers.Default) {
        val sample = bitmap.scale(48, 48)
        val pixels = IntArray(48 * 48)
        sample.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        if (sample !== bitmap) sample.recycle()

        // Bucket colors into coarse 24-step RGB bins to identify dominant hues reliably
        val bucketCounts = HashMap<Int, Int>()
        val bucketR = HashMap<Int, Long>()
        val bucketG = HashMap<Int, Long>()
        val bucketB = HashMap<Int, Long>()

        var darkPixels = 0
        var lumSum = 0.0
        var satSum = 0.0
        val hsv = FloatArray(3)
        var sumCool = 0
        var sumViolet = 0
        var sumWarm = 0
        var sumEmerald = 0

        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF

            val key = ((r / 24) shl 16) or ((g / 24) shl 8) or (b / 24)
            bucketCounts[key] = (bucketCounts[key] ?: 0) + 1
            bucketR[key] = (bucketR[key] ?: 0L) + r
            bucketG[key] = (bucketG[key] ?: 0L) + g
            bucketB[key] = (bucketB[key] ?: 0L) + b

            lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
            Color.RGBToHSV(r, g, b, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]
            satSum += sat
            if (value < 0.22f) {
                darkPixels++
            } else if (sat > 0.18f) {
                when {
                    hue in 18f..68f || hue >= 330f || hue < 18f -> sumWarm++
                    hue in 68f..178f -> sumEmerald++
                    hue in 178f..255f -> sumCool++
                    hue in 255f..330f -> sumViolet++
                }
            }
        }

        val sortedBuckets = bucketCounts.entries.sortedByDescending { it.value }
        val swatches = ArrayList<Int>(5)
        for (entry in sortedBuckets) {
            val key = entry.key
            val count = entry.value.coerceAtLeast(1)
            val avgColor = Color.rgb(
                ((bucketR[key] ?: 0L) / count).toInt().coerceIn(0, 255),
                ((bucketG[key] ?: 0L) / count).toInt().coerceIn(0, 255),
                ((bucketB[key] ?: 0L) / count).toInt().coerceIn(0, 255),
            )
            // Keep swatches visually distinct
            if (swatches.none { colorDistance(it, avgColor) < 55 }) {
                swatches.add(avgColor)
            }
            if (swatches.size >= 5) break
        }

        val total = pixels.size.toFloat().coerceAtLeast(1f)
        val darkRatio = (darkPixels / total).coerceIn(0f, 1f)
        val avgLum = (lumSum / total).toFloat().coerceIn(0f, 1f)
        val avgSat = (satSum / total).toFloat().coerceIn(0f, 1f)

        val family = when {
            darkRatio > 0.56f -> ColorFamily.OLED
            maxOf(sumWarm, sumEmerald, sumCool, sumViolet) < (total * 0.08f).toInt() -> ColorFamily.NEUTRAL
            sumViolet >= maxOf(sumWarm, sumEmerald, sumCool) -> ColorFamily.VIOLET
            sumWarm >= maxOf(sumEmerald, sumCool) -> ColorFamily.WARM
            sumEmerald >= sumCool -> ColorFamily.EMERALD
            else -> ColorFamily.COOL
        }

        val mood = classifyMood(
            darkRatio = darkRatio,
            averageLuminance = avgLum,
            averageSaturation = avgSat,
            primaryFamily = family,
        )

        ExtractedPalette(
            dominantColors = swatches,
            primaryFamily = family,
            averageLuminance = avgLum,
            averageSaturation = avgSat,
            darkRatio = darkRatio,
            mood = mood,
        )
    }

    fun classifyMood(
        darkRatio: Float,
        averageLuminance: Float,
        averageSaturation: Float,
        primaryFamily: ColorFamily,
    ): WallpaperMood = when {
        darkRatio >= 0.52f || averageLuminance <= 0.24f || primaryFamily == ColorFamily.OLED -> WallpaperMood.OLED_DARK
        averageSaturation >= 0.48f -> WallpaperMood.VIBRANT_BOLD
        primaryFamily == ColorFamily.WARM -> WallpaperMood.WARM_COZY
        primaryFamily == ColorFamily.COOL || primaryFamily == ColorFamily.EMERALD -> WallpaperMood.COOL_AIRY
        else -> WallpaperMood.CALM_MINIMAL
    }

    fun colorToHex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

    fun guessFamilyForCatalogItem(item: WallpaperItem): ColorFamily {
        val text = "${item.title} ${item.prompt} ${item.style}".lowercase()
        return when {
            text.contains("oled") || text.contains("obsidian") || text.contains("eclipse") || text.contains("pitch-black") || text.contains("midnight") -> ColorFamily.OLED
            text.contains("violet") || text.contains("nebula") || text.contains("indigo") || text.contains("plum") || text.contains("lavender") -> ColorFamily.VIOLET
            text.contains("amber") || text.contains("sunset") || text.contains("coral") || text.contains("gold") || text.contains("alpenglow") || text.contains("dune") || text.contains("peach") || text.contains("terracotta") -> ColorFamily.WARM
            text.contains("emerald") || text.contains("aurora") || text.contains("monstera") || text.contains("jade") || text.contains("cedar") || text.contains("botanical") || text.contains("sage") -> ColorFamily.EMERALD
            text.contains("azure") || text.contains("cobalt") || text.contains("turquoise") || text.contains("cyan") || text.contains("glacier") || text.contains("arctic") || text.contains("ocean") -> ColorFamily.COOL
            else -> ColorFamily.NEUTRAL
        }
    }

    fun guessMoodForCatalogItem(item: WallpaperItem): WallpaperMood {
        val text = "${item.title} ${item.prompt} ${item.style}".lowercase()
        return when {
            text.contains("oled") || text.contains("obsidian") || text.contains("eclipse") || text.contains("starfield") || text.contains("midnight") || text.contains("night") -> WallpaperMood.OLED_DARK
            text.contains("electric") || text.contains("vibrant") || text.contains("iridescent") || text.contains("neon") || text.contains("chromatic") || text.contains("aurora") -> WallpaperMood.VIBRANT_BOLD
            text.contains("amber") || text.contains("golden") || text.contains("sunset") || text.contains("sunrise") || text.contains("alpenglow") || text.contains("dune") || text.contains("warm") || text.contains("coral") -> WallpaperMood.WARM_COZY
            text.contains("mist") || text.contains("minimal") || text.contains("travertine") || text.contains("frosted") || text.contains("pearl") || text.contains("silk") || text.contains("serene") || text.contains("calm") -> WallpaperMood.CALM_MINIMAL
            text.contains("azure") || text.contains("arctic") || text.contains("glacier") || text.contains("emerald") || text.contains("cyan") || text.contains("jade") -> WallpaperMood.COOL_AIRY
            else -> WallpaperMood.CALM_MINIMAL
        }
    }

    fun matchesColor(
        item: WallpaperItem,
        colorFilter: ColorFamily,
        cachedPalette: ExtractedPalette?,
    ): Boolean {
        if (colorFilter == ColorFamily.ALL) return true
        val family = cachedPalette?.primaryFamily ?: guessFamilyForCatalogItem(item)
        return family == colorFilter
    }

    fun matchesMood(
        item: WallpaperItem,
        moodFilter: WallpaperMood,
        cachedPalette: ExtractedPalette?,
    ): Boolean {
        if (moodFilter == WallpaperMood.ALL) return true
        if (cachedPalette != null) {
            return when (moodFilter) {
                WallpaperMood.OLED_DARK -> cachedPalette.darkRatio >= 0.45f || cachedPalette.averageLuminance <= 0.28f || cachedPalette.primaryFamily == ColorFamily.OLED
                WallpaperMood.CALM_MINIMAL -> cachedPalette.averageSaturation <= 0.36f && cachedPalette.darkRatio < 0.7f
                WallpaperMood.VIBRANT_BOLD -> cachedPalette.averageSaturation >= 0.42f
                WallpaperMood.WARM_COZY -> cachedPalette.primaryFamily == ColorFamily.WARM
                WallpaperMood.COOL_AIRY -> cachedPalette.primaryFamily == ColorFamily.COOL || cachedPalette.primaryFamily == ColorFamily.EMERALD
                WallpaperMood.ALL -> true
            }
        }
        return guessMoodForCatalogItem(item) == moodFilter
    }

    private fun colorDistance(c1: Int, c2: Int): Int {
        val dr = ((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF)
        val dg = ((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF)
        val db = (c1 and 0xFF) - (c2 and 0xFF)
        return kotlin.math.sqrt((dr * dr + dg * dg + db * db).toDouble()).toInt()
    }

    fun deriveSystemColors(
        palette: ExtractedPalette,
        isDark: Boolean,
    ): SimulatedSystemColors {
        val hsv = FloatArray(3)
        var bestHue = 252f
        var bestSat = 0.55f
        var foundChromatic = false

        for (argb in palette.dominantColors) {
            Color.colorToHSV(argb, hsv)
            if (hsv[1] > 0.16f && hsv[2] in 0.15f..0.95f) {
                bestHue = hsv[0]
                bestSat = hsv[1].coerceIn(0.32f, 0.80f)
                foundChromatic = true
                break
            }
        }
        if (!foundChromatic && palette.dominantColors.isNotEmpty()) {
            Color.colorToHSV(palette.dominantColors.first(), hsv)
            bestHue = hsv[0]
            bestSat = 0.25f
        }

        val secondaryHue = (bestHue + 34f) % 360f
        val tertiaryHue = (bestHue + 115f) % 360f

        return if (isDark) {
            SimulatedSystemColors(
                isDark = true,
                seedColor = Color.HSVToColor(floatArrayOf(bestHue, bestSat, 0.72f)),
                primary = Color.HSVToColor(floatArrayOf(bestHue, (bestSat * 0.58f).coerceIn(0.22f, 0.58f), 0.96f)),
                onPrimary = Color.HSVToColor(floatArrayOf(bestHue, (bestSat * 0.85f).coerceIn(0.30f, 0.85f), 0.26f)),
                primaryContainer = Color.HSVToColor(floatArrayOf(bestHue, (bestSat * 0.75f).coerceIn(0.25f, 0.72f), 0.42f)),
                onPrimaryContainer = Color.HSVToColor(floatArrayOf(bestHue, 0.24f, 0.97f)),
                secondaryContainer = Color.HSVToColor(floatArrayOf(secondaryHue, 0.36f, 0.34f)),
                onSecondaryContainer = Color.HSVToColor(floatArrayOf(secondaryHue, 0.22f, 0.94f)),
                tertiaryContainer = Color.HSVToColor(floatArrayOf(tertiaryHue, 0.42f, 0.34f)),
                onTertiaryContainer = Color.HSVToColor(floatArrayOf(tertiaryHue, 0.22f, 0.94f)),
                surface = Color.HSVToColor(floatArrayOf(bestHue, 0.14f, 0.11f)),
                surfaceContainerHigh = Color.HSVToColor(floatArrayOf(bestHue, 0.16f, 0.20f)),
                onSurface = Color.HSVToColor(floatArrayOf(bestHue, 0.08f, 0.94f)),
                onSurfaceVariant = Color.HSVToColor(floatArrayOf(bestHue, 0.12f, 0.74f)),
            )
        } else {
            SimulatedSystemColors(
                isDark = false,
                seedColor = Color.HSVToColor(floatArrayOf(bestHue, bestSat, 0.65f)),
                primary = Color.HSVToColor(floatArrayOf(bestHue, (bestSat * 0.85f).coerceIn(0.35f, 0.80f), 0.56f)),
                onPrimary = Color.WHITE,
                primaryContainer = Color.HSVToColor(floatArrayOf(bestHue, 0.24f, 0.95f)),
                onPrimaryContainer = Color.HSVToColor(floatArrayOf(bestHue, 0.75f, 0.24f)),
                secondaryContainer = Color.HSVToColor(floatArrayOf(secondaryHue, 0.20f, 0.92f)),
                onSecondaryContainer = Color.HSVToColor(floatArrayOf(secondaryHue, 0.60f, 0.22f)),
                tertiaryContainer = Color.HSVToColor(floatArrayOf(tertiaryHue, 0.24f, 0.92f)),
                onTertiaryContainer = Color.HSVToColor(floatArrayOf(tertiaryHue, 0.62f, 0.22f)),
                surface = Color.HSVToColor(floatArrayOf(bestHue, 0.06f, 0.98f)),
                surfaceContainerHigh = Color.HSVToColor(floatArrayOf(bestHue, 0.10f, 0.91f)),
                onSurface = Color.HSVToColor(floatArrayOf(bestHue, 0.14f, 0.14f)),
                onSurfaceVariant = Color.HSVToColor(floatArrayOf(bestHue, 0.12f, 0.38f)),
            )
        }
    }
}

data class SimulatedSystemColors(
    val isDark: Boolean,
    val seedColor: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val surface: Int,
    val surfaceContainerHigh: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
)
