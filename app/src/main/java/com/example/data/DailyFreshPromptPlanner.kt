package com.example.data

import kotlin.random.Random

const val DAILY_FRESH_KEEP_LATEST = 14
const val DAILY_FRESH_HISTORY_LIMIT = 30
private const val DAILY_FRESH_SUBJECT_COOLDOWN = 7

data class DailyFreshPlan(
    val style: WallpaperStyle,
    val subject: String,
    val palette: String,
    val lighting: String,
    val composition: String,
    val prompt: String,
    val generatedAt: Long = 0L,
) {
    val fingerprint: String
        get() = listOf(style.name, subject, palette, lighting, composition)
            .joinToString("|") { it.normalizedKey() }
}

private fun String.normalizedKey(): String =
    trim().lowercase().replace(Regex("\\s+"), " ")

/**
 * Builds a style-specific AI Rotation concept before any prompt or image is generated.
 * The concept is recorded after a successful generation so future runs can avoid repeating it.
 */
object DailyFreshPromptPlanner {
    private data class StylePromptPool(
        val subjects: List<String>,
        val palettes: List<String>,
    )

    private val sharedLighting = listOf(
        "soft cinematic rim lighting with deep dimensionality",
        "diffused dawn light and gentle atmospheric glow",
        "dramatic golden-hour side light with long shadows",
        "cool moonlit backlight with quiet luminous edges",
        "subtle studio lighting with crisp specular highlights",
        "low-key chiaroscuro lighting and restrained shadows",
        "airy overcast light with soft natural falloff",
        "warm low-angle light with delicate atmospheric haze",
    )

    private val sharedCompositions = listOf(
        "clean asymmetrical composition with generous negative space near the top",
        "centered hero subject with calm, uncluttered edges",
        "diagonal visual flow that leaves the lock-screen clock area quiet",
        "balanced editorial framing with layered depth",
        "minimal off-center placement and a broad, low-contrast backdrop",
        "simple graphic silhouette with breathing room around the top third",
        "quiet horizon-led composition with a calm upper field",
    )

    private val pools: Map<WallpaperStyle, StylePromptPool> = mapOf(
        WallpaperStyle.ABSTRACT_3D to StylePromptPool(
            subjects = listOf(
                "Sculpted liquid chrome ribbons curling over matte obsidian",
                "Translucent frosted glass loops balanced on a peach ceramic plinth",
                "Fluted aquamarine resin columns rising through soft fog",
                "Polished cobalt spheres suspended in a field of black sand",
                "Twisted silk-like metal waves catching violet rim light",
                "Stacked translucent amber slabs with glowing inner seams",
                "A hovering torus of brushed brass above dark reflective water",
                "Soft inflated pearl forms with matte and glossy contrast",
                "Interlocking cobalt and blush acrylic arches",
                "A cascading ribbon of liquid mercury against charcoal stone",
            ),
            palettes = listOf(
                "a restrained palette of obsidian black, electric cobalt, and warm pearl",
                "deep midnight navy with champagne highlights and a touch of coral",
                "smoky charcoal, translucent aqua, and brushed silver",
                "soft blush, warm ivory, and saturated ruby accents",
                "ink black, verdant jade, and pale gold",
                "violet dusk, arctic blue, and frost white",
            ),
        ),
        WallpaperStyle.EDITORIAL_PHOTO to StylePromptPool(
            subjects = listOf(
                "A lone windswept pine on a quiet basalt coastline",
                "Layered alpine ridges rising above a sea of dawn mist",
                "A still fjord reflecting snow-covered mountain walls",
                "A minimalist whitewashed courtyard after summer rain",
                "Wind-carved sand dunes under a vast open sky",
                "A field of wild grasses bending in coastal evening wind",
                "A misty evergreen forest with soft shafts of morning light",
                "A solitary lighthouse on a calm frosted headland",
            ),
            palettes = listOf(
                "muted slate blue, warm sand, and pale ivory",
                "deep evergreen, silver mist, and soft amber",
                "charcoal rock, sea foam, and faded coral",
                "golden wheat, dusty lilac, and dusk blue",
                "cool teal water, weathered stone, and blush sky",
                "monochrome graphite with a single warm lantern glow",
            ),
        ),
        WallpaperStyle.ARCHITECTURE to StylePromptPool(
            subjects = listOf(
                "Brutalist concrete volumes framing a narrow slice of sky",
                "A quiet colonnade of travertine arches beside still water",
                "A sculptural staircase spiraling through a sunlit atrium",
                "Minimalist desert pavilions with deep geometric shadows",
                "A modern glass facade reflecting a soft twilight gradient",
                "Weathered limestone steps leading toward a calm horizon",
                "Interlocking white plaster walls and a single turquoise pool",
                "A serene courtyard with repeating timber fins and filtered light",
            ),
            palettes = listOf(
                "warm travertine, pale sky blue, and soft terracotta",
                "cool concrete grey, ink shadow, and muted olive",
                "white plaster, turquoise water, and sun-bleached sand",
                "charcoal steel, amber glass, and blush twilight",
                "limestone cream, deep bronze, and quiet sage",
                "slate walls, warm oak, and a muted coral accent",
            ),
        ),
        WallpaperStyle.BOTANICAL to StylePromptPool(
            subjects = listOf(
                "Frosted eucalyptus leaves overlapping in delicate layers",
                "A single dew-covered fern frond curling in soft light",
                "Monstera leaves casting crisp shadows across a plaster wall",
                "A sculptural branch of white magnolia against dark water",
                "Macro view of veined sage leaves in quiet morning light",
                "A trailing vine framing a calm pale backdrop",
                "Wild grasses and seed heads caught in gold backlight",
                "Layered tropical leaves with deep glossy shadows",
            ),
            palettes = listOf(
                "sage green, warm ivory, and soft moss",
                "deep forest green, mist grey, and gentle gold",
                "eucalyptus blue-green, pale cream, and dusty rose",
                "olive leaf, charcoal shadow, and soft amber",
                "emerald foliage, translucent dew, and black-green depth",
                "muted fern, sandy beige, and quiet terracotta",
            ),
        ),
        WallpaperStyle.OLED_DARK to StylePromptPool(
            subjects = listOf(
                "Luminous glass ribbons drifting over a pure black void",
                "A minimalist neon arc glowing against obsidian darkness",
                "A single liquid metal wave catching electric violet light",
                "Soft smoke tendrils illuminated by a thin cyan edge",
                "A floating geometric prism with glowing amber seams",
                "Deep black silk folds traced by subtle crimson highlights",
                "A quiet ring of light suspended above dark still water",
                "Faint aurora filaments curling through deep midnight space",
            ),
            palettes = listOf(
                "pure black with electric violet and icy cyan accents",
                "obsidian black with molten amber and warm gold edges",
                "deep navy-black with neon magenta and soft lilac glow",
                "carbon black with emerald light and pale mint highlights",
                "midnight black with crimson glow and muted rose reflections",
                "blue-black with sapphire light and frost-white speculars",
            ),
        ),
        WallpaperStyle.COSMIC to StylePromptPool(
            subjects = listOf(
                "A luminous spiral galaxy drifting through deep indigo space",
                "A ringed planet rising above a dark atmospheric horizon",
                "A nebula blooming with violet and teal dust clouds",
                "A quiet field of stars above layered mountain silhouettes",
                "A comet trail arcing through a velvet night sky",
                "An eclipse with a thin halo of molten light",
                "Distant moons suspended above a dark glass-like sea",
                "A luminous constellation veiled in soft cosmic mist",
            ),
            palettes = listOf(
                "deep space indigo, nebula violet, and starlight white",
                "midnight blue, turquoise dust, and pale gold stars",
                "black velvet, magenta nebula, and soft cyan glow",
                "cosmic plum, warm amber starfields, and deep navy",
                "ink blue, silver stardust, and muted rose nebula",
                "dark teal space, lavender clouds, and crisp white points",
            ),
        ),
    )

    fun plan(
        style: WallpaperStyle,
        history: List<DailyFreshPlan>,
        random: Random = Random.Default,
    ): DailyFreshPlan {
        val effectiveStyle = style.takeIf { it != WallpaperStyle.ALL } ?: WallpaperStyle.ABSTRACT_3D
        val pool = pools.getValue(effectiveStyle)
        val recentForStyle = history.filter { it.style == effectiveStyle }
        val subjectCooldown = recentForStyle
            .take(DAILY_FRESH_SUBJECT_COOLDOWN)
            .map { it.subject.normalizedKey() }
            .toSet()
        val subjectPool = pool.subjects
            .filterNot { it.normalizedKey() in subjectCooldown }
            .ifEmpty { pool.subjects }

        val recentPalettes = recentForStyle.take(2).map { it.palette.normalizedKey() }.toSet()
        val palettePool = pool.palettes
            .filterNot { it.normalizedKey() in recentPalettes }
            .ifEmpty { pool.palettes }

        val recentLighting = recentForStyle.take(2).map { it.lighting.normalizedKey() }.toSet()
        val lightingPool = sharedLighting
            .filterNot { it.normalizedKey() in recentLighting }
            .ifEmpty { sharedLighting }

        val recentCompositions = recentForStyle.take(2).map { it.composition.normalizedKey() }.toSet()
        val compositionPool = sharedCompositions
            .filterNot { it.normalizedKey() in recentCompositions }
            .ifEmpty { sharedCompositions }

        val usedFingerprints = history.map { it.fingerprint }.toSet()
        var fallback: DailyFreshPlan? = null

        repeat(64) {
            val candidate = buildPlan(
                style = effectiveStyle,
                subject = subjectPool.random(random),
                palette = palettePool.random(random),
                lighting = lightingPool.random(random),
                composition = compositionPool.random(random),
            )
            fallback = candidate
            if (candidate.fingerprint !in usedFingerprints) return candidate
        }

        for (subject in subjectPool) {
            for (palette in palettePool) {
                for (lighting in lightingPool) {
                    for (composition in compositionPool) {
                        val candidate = buildPlan(
                            style = effectiveStyle,
                            subject = subject,
                            palette = palette,
                            lighting = lighting,
                            composition = composition,
                        )
                        if (candidate.fingerprint !in usedFingerprints) return candidate
                    }
                }
            }
        }

        return fallback ?: buildPlan(
            style = effectiveStyle,
            subject = pool.subjects.first(),
            palette = pool.palettes.first(),
            lighting = sharedLighting.first(),
            composition = sharedCompositions.first(),
        )
    }

    private fun buildPlan(
        style: WallpaperStyle,
        subject: String,
        palette: String,
        lighting: String,
        composition: String,
    ): DailyFreshPlan = DailyFreshPlan(
        style = style,
        subject = subject,
        palette = palette,
        lighting = lighting,
        composition = composition,
        prompt = "$subject, $palette, $lighting, $composition",
    )
}
