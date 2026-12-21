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

data class ExtractedPalette(
    val dominantColors: List<Int> = emptyList(),
    val primaryFamily: ColorFamily = ColorFamily.NEUTRAL,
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

            Color.RGBToHSV(r, g, b, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]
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
        val family = when {
            darkPixels / total > 0.56f -> ColorFamily.OLED
            maxOf(sumWarm, sumEmerald, sumCool, sumViolet) < (total * 0.08f).toInt() -> ColorFamily.NEUTRAL
            sumViolet >= maxOf(sumWarm, sumEmerald, sumCool) -> ColorFamily.VIOLET
            sumWarm >= maxOf(sumEmerald, sumCool) -> ColorFamily.WARM
            sumEmerald >= sumCool -> ColorFamily.EMERALD
            else -> ColorFamily.COOL
        }

        ExtractedPalette(dominantColors = swatches, primaryFamily = family)
    }

    fun colorToHex(color: Int): String = String.format("#%06X", 0xFFFFFF and color)

    fun guessFamilyForCatalogItem(item: WallpaperItem): ColorFamily {
        val text = "${item.title} ${item.prompt} ${item.style}".lowercase()
        return when {
            text.contains("oled") || text.contains("obsidian") || text.contains("eclipse") || text.contains("pitch-black") -> ColorFamily.OLED
            text.contains("violet") || text.contains("nebula") || text.contains("indigo") || text.contains("plum") -> ColorFamily.VIOLET
            text.contains("amber") || text.contains("sunset") || text.contains("coral") || text.contains("gold") || text.contains("alpenglow") || text.contains("dune") -> ColorFamily.WARM
            text.contains("emerald") || text.contains("aurora") || text.contains("monstera") || text.contains("jade") || text.contains("cedar") || text.contains("botanical") || text.contains("sage") -> ColorFamily.EMERALD
            text.contains("azure") || text.contains("cobalt") || text.contains("turquoise") || text.contains("cyan") || text.contains("glacier") || text.contains("arctic") -> ColorFamily.COOL
            else -> ColorFamily.NEUTRAL
        }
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
