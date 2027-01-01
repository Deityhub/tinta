package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AccentPalette(
    val label: String,
    val previewPrimary: Long,
    val previewSecondary: Long,
    val previewTertiary: Long,
) {
    IRIS("Iris", 0xFF5642E6, 0xFFD96448, 0xFF0E7D78),
    CORAL("Coral", 0xFFC84B31, 0xFF7B57C2, 0xFF2E7D6F),
    JADE("Jade", 0xFF0E7A5F, 0xFFD47B3E, 0xFF3E63B8),
    OCEAN("Ocean", 0xFF1A64B8, 0xFFCF5C78, 0xFF0E8080),
    ROSE("Rose", 0xFFB52F63, 0xFF6E56CF, 0xFF007C7A),
    AMBER("Amber", 0xFF9A5B00, 0xFF7A4DB8, 0xFF006D77),
    TEAL("Teal", 0xFF006C67, 0xFFB3542E, 0xFF4E5FBD),
    INDIGO("Indigo", 0xFF3F4CB8, 0xFFB6527F, 0xFF00766C),
    SAGE("Sage", 0xFF4C6B3C, 0xFF8A5A2B, 0xFF3D5FA8),
    CRIMSON("Crimson", 0xFFB3263A, 0xFF6A4FB3, 0xFF006B68),
}

enum class DialogStyle(val label: String) {
    DEFAULT("Default"),
    MATERIAL_YOU("Material You"),
}

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.IRIS,
    val useDynamicColor: Boolean = true,
    val useAmoledBlack: Boolean = false,
    val dialogStyle: DialogStyle = DialogStyle.DEFAULT,
)

enum class PromptMode(val label: String) {
    BUILDER("Build"),
    CUSTOM("Prompt"),
    REMIX("Remix"),
    PROCEDURAL("Design"),
}

enum class NegativePromptPreset(
    val label: String,
    val avoidPhrase: String,
) {
    NO_TEXT("No Text", "text, letters, typography, watermarks, logos, signatures"),
    NO_BLUR("No Blur", "blurry, out of focus, smeared details, compression artifacts"),
    MINIMAL_CLUTTER("No Clutter", "cluttered objects, busy messy background, overcrowded elements"),
    NO_PEOPLE("No People", "people, human faces, portraits, silhouettes"),
    CLEAN_EDGES("No Borders", "frames, borders, split panels, polaroid edges"),
}

enum class RemixPreset(
    val label: String,
    val instruction: String,
) {
    OLED_DARKROOM(
        "OLED Darkroom",
        "Transform this image into a moody OLED wallpaper with deep pure obsidian shadows, dramatic contrast, crisp highlights, and clean upper space for a lock screen clock, zero text.",
    ),
    LIQUID_GLASS(
        "Liquid Glass",
        "Reimagine this image as a translucent sculpted 3D glass refraction artwork with soft iridescent caustic light beams and clean studio polish, zero text.",
    ),
    GOLDEN_HOUR(
        "Golden Hour",
        "Relight this image with warm golden-hour sunset sunlight, amber atmospheric haze, rich long shadows, and fine-art film color grading, zero text.",
    ),
    OIL_PAINTING(
        "Oil Canvas",
        "Transform this image into an expressive gallery oil painting with rich impasto palette-knife brushstrokes, museum lighting, and harmonious color depth, zero text.",
    ),
    FROST_MIST(
        "Frost & Mist",
        "Transform this image into a serene frosted-glass minimalist wallpaper with soft diffused morning mist, muted pastel tones, and dreamy depth, zero text.",
    ),
    CYBER_NEON(
        "Midnight Neon",
        "Reimagine this image in a sleek midnight aesthetic with electric violet and icy cyan rim lighting, deep slate shadows, and crisp reflections, zero text.",
    ),
    MINIMAL_VECTOR(
        "Editorial Flat",
        "Restyle this image as a refined minimalist architectural poster illustration with clean smooth geometric planes, matte textures, and cohesive earth tones, zero text.",
    ),
    MONOCHROME(
        "Silver Film",
        "Convert this image into a timeless high-contrast fine-art black and white Leica silver gelatin photograph with rich tonal gradation and subtle grain, zero text.",
    ),
}

enum class BuilderSubject(
    val label: String,
    val promptPhrase: String,
    val suggestedStyle: WallpaperStyle,
) {
    LIQUID_GLASS("Liquid Glass", "sculpted translucent liquid glass waves and refractive curves", WallpaperStyle.ABSTRACT_3D),
    MOUNTAIN_PEAKS("Alpine Peaks", "jagged snow-dusted mountain ridges rising above serene valley mist", WallpaperStyle.EDITORIAL_PHOTO),
    COSMIC_NEBULA("Cosmic Nebula", "swirling deep-space interstellar nebula clouds and crisp starfield", WallpaperStyle.COSMIC),
    MINIMAL_ARCHES("Minimal Arches", "geometric travertine and limewash architectural arches", WallpaperStyle.ARCHITECTURE),
    BOTANICAL_GLASS("Frosted Leaves", "delicate frosted botanical monstera leaves with fine water droplets", WallpaperStyle.BOTANICAL),
    DESERT_DUNES("Sand Dunes", "sweeping wind-sculpted desert dunes with crisp curved ridges", WallpaperStyle.EDITORIAL_PHOTO),
    LIQUID_CHROME("Liquid Chrome", "rippling mirror-metal mercury sculpture floating in negative space", WallpaperStyle.ABSTRACT_3D),
    AURORA_SHORE("Aurora Shore", "luminous aurora borealis ribbons mirrored over dark volcanic sand", WallpaperStyle.OLED_DARK),
    PLEATED_SILK("Pleated Silk", "flowing architectural pleated silk drapery in graceful folds", WallpaperStyle.ABSTRACT_3D),
    CEDAR_FOREST("Misty Forest", "tall tranquil cedar forest trunks fading into layered dawn fog", WallpaperStyle.BOTANICAL),
    SOLAR_ECLIPSE("Solar Eclipse", "minimalist glowing solar corona emerging behind an obsidian sphere", WallpaperStyle.COSMIC),
    WATER_POOL("Calm Pool", "mirror-still infinity reflection pool beside clean modernist stone", WallpaperStyle.ARCHITECTURE),
}

enum class BuilderPalette(
    val label: String,
    val promptPhrase: String,
    val swatchPrimary: Long,
    val swatchSecondary: Long,
) {
    OBSIDIAN_VIOLET("Obsidian", "deep obsidian black with electric violet and icy cyan accents", 0xFF14131E, 0xFF8C7DFF),
    WARM_SUNSET("Sunset", "warm terracotta amber fading into soft coral and dusty rose", 0xFFD96443, 0xFFF5B77A),
    ARCTIC_ICE("Arctic", "crisp glacier blue, pearl white, and deep polar slate", 0xFF2F5E8C, 0xFFB8E1F5),
    EMERALD_MIST("Emerald", "muted jade emerald, sage green, and soft misty pearl", 0xFF1D6B58, 0xFFA4D4BF),
    CHAMPAGNE_INDIGO("Champagne", "midnight indigo paired with warm champagne gold highlights", 0xFF1A214A, 0xFFE6CFA8),
    AURORA_TEAL("Aurora", "pitch midnight sky with luminous emerald and turquoise glow", 0xFF0A2429, 0xFF39E5B6),
    ROSE_QUARTZ("Rose", "velvety plum, dusty blush rose, and soft warm bronze", 0xFF5D3754, 0xFFE8A7B8),
    MONOCHROME("Mono", "sculpted graphite charcoal, matte onyx, and crisp silver", 0xFF1A1A1D, 0xFFC5C7CE),
}

enum class BuilderLighting(
    val label: String,
    val promptPhrase: String,
) {
    GOLDEN_HOUR("Golden Hour", "warm golden hour diagonal sunlight and crisp long shadows"),
    STUDIO_RIM("Studio Rim", "dramatic studio rim lighting highlighting edges and textures"),
    SOFT_MIST("Soft Mist", "diffused atmospheric morning fog and gentle pearlescent glow"),
    MIDNIGHT_OLED("OLED Glow", "high-contrast deep pure shadows with luminous accent glow"),
    BLUE_HOUR("Twilight", "serene blue hour twilight atmosphere with delicate horizon light"),
    CAUSTIC_RAYS("Caustic Rays", "crisp refracted caustic light beams and specular highlights"),
}

enum class BuilderComposition(
    val label: String,
    val promptPhrase: String,
) {
    CLEAN_SPACE("Clock Friendly", "generous clean calm negative space in the upper half for lock screen clock readability"),
    CENTERED("Centered", "balanced centered sculptural focal point with airy dark-to-soft borders"),
    MACRO("Macro Detail", "intimate ultra-detailed macro close-up with shallow cinematic depth of field"),
    WIDE_HORIZON("Wide Horizon", "expansive layered wide-angle horizon with strong depth and scale"),
    GEOMETRIC("Geometric", "razor-sharp symmetrical minimalist framing and crisp diagonal lines"),
}

data class BuilderState(
    val subject: BuilderSubject = BuilderSubject.LIQUID_GLASS,
    val palette: BuilderPalette = BuilderPalette.OBSIDIAN_VIOLET,
    val lighting: BuilderLighting = BuilderLighting.STUDIO_RIM,
    val composition: BuilderComposition = BuilderComposition.CLEAN_SPACE,
    val customDetail: String = "",
) {
    fun buildPrompt(): String = buildString {
        append(subject.promptPhrase.replaceFirstChar { it.uppercase() })
        append(", color palette of ")
        append(palette.promptPhrase)
        append(", ")
        append(lighting.promptPhrase)
        append(", ")
        append(composition.promptPhrase)
        val extra = customDetail.trim()
        if (extra.isNotEmpty()) {
            append(", ")
            append(extra)
        }
    }

    fun deriveTitle(): String = "${palette.label} ${subject.label.split(" ").last()}"
}

enum class WallpaperStyle(
    val displayName: String,
    val promptSuffix: String,
) {
    ALL("All", ""),
    ABSTRACT_3D(
        "Abstract 3D",
        "minimalist sculpted 3D abstract render, translucent glass and matte ceramic textures, dramatic studio rim lighting, clean composition, zero text",
    ),
    EDITORIAL_PHOTO(
        "Photography",
        "fine-art medium format photography, crisp optical detail, natural atmospheric light, balanced minimalist framing, zero text",
    ),
    ARCHITECTURE(
        "Architecture",
        "minimalist brutalist and modernist architecture, sculpted concrete and travertine shadows, serene geometric lines, golden hour light, zero text",
    ),
    BOTANICAL(
        "Botanical",
        "serene architectural botanical macro, soft frosted depth of field, delicate natural texture, calm editorial light, zero text",
    ),
    OLED_DARK(
        "OLED Dark",
        "deep pure obsidian shadows, high-contrast luminous accent glow, rich midnight tones designed for OLED displays, zero text",
    ),
    COSMIC(
        "Cosmic",
        "celestial nebula and planetary minimalism, fine astrophotography textures, luminous atmospheric horizon, zero text",
    ),
}

enum class WallpaperAspect(
    val label: String,
    val apiRatio: String,
    val previewRatio: Float,
) {
    PORTRAIT_9_16("9:16", "9:16", 9f / 16f),
    PORTRAIT_3_4("3:4", "3:4", 3f / 4f),
    SQUARE_1_1("1:1", "1:1", 1f),
    LANDSCAPE_16_9("16:9", "16:9", 16f / 9f),
}

enum class WallpaperResolution(
    val label: String,
    val detail: String,
) {
    RES_1K("1K", "Fast"),
    RES_2K("2K", "HD+"),
    RES_4K("4K", "Ultra"),
}

enum class WallpaperTarget(val label: String, val subtitle: String) {
    HOME("Home Screen", "Apply behind your app icons"),
    LOCK("Lock Screen", "Apply behind your clock and widgets"),
    BOTH("Home & Lock", "Set as your unified background"),
    PAIRED("Paired Mode", "Crisp on Lock Screen, softly blurred on Home"),
}

data class WallpaperItem(
    val id: String,
    val title: String,
    val prompt: String,
    val style: String,
    val aspectRatio: String,
    val resolution: String,
    val localPath: String? = null,
    @DrawableRes val drawableRes: Int? = null,
    val isFavorite: Boolean = false,
    val isUserGenerated: Boolean = false,
    val isDailyFresh: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class AppliedHistoryItem(
    val id: Long,
    val wallpaper: WallpaperItem,
    val target: WallpaperTarget,
    val appliedAt: Long,
)

data class ActiveWallpapersState(
    val homeWallpaperId: String? = null,
    val lockWallpaperId: String? = null,
    val homeTitle: String? = null,
    val lockTitle: String? = null,
) {
    fun badgeFor(wallpaperId: String): String? = when {
        homeWallpaperId == wallpaperId && lockWallpaperId == wallpaperId -> "Active"
        homeWallpaperId == wallpaperId -> "Home"
        lockWallpaperId == wallpaperId -> "Lock"
        else -> null
    }
}

enum class CropAlignment(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom"),
}

enum class WallpaperFilterPreset(
    val label: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val oledBlackBoost: Float = 0f,
    val topScrimAlpha: Float = 0f,
) {
    ORIGINAL("Original"),
    MOODY("Moody", brightness = -0.06f, contrast = 1.18f, saturation = 0.86f, vignette = 0.35f, topScrimAlpha = 0.22f),
    WARM_FILM("Warm Film", brightness = 0.02f, contrast = 1.06f, saturation = 1.08f, warmth = 0.18f, grain = 0.12f, vignette = 0.18f),
    FROST("Frost", brightness = 0.06f, contrast = 0.94f, saturation = 0.72f, warmth = -0.18f),
    MONO("Mono", contrast = 1.24f, saturation = 0f, grain = 0.10f, vignette = 0.22f),
    VIBRANT("Vibrant", brightness = 0.02f, contrast = 1.12f, saturation = 1.38f),
    OLED_BOOST("OLED Boost", brightness = -0.04f, contrast = 1.12f, saturation = 1.06f, oledBlackBoost = 0.20f, vignette = 0.24f),
}

data class WallpaperEditParams(
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val cropAlignment: CropAlignment = CropAlignment.CENTER,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val dimAlpha: Float = 0f,
    val blurRadius: Int = 0,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val topScrimAlpha: Float = 0f,
    val bottomScrimAlpha: Float = 0f,
    val oledBlackBoost: Float = 0f,
    val sharpness: Float = 0f,
    val deband: Float = 0f,
    val presetName: String = WallpaperFilterPreset.ORIGINAL.name,
) {
    val hasLookEdits: Boolean
        get() = dimAlpha > 0.005f ||
            blurRadius > 0 ||
            kotlin.math.abs(brightness) > 0.005f ||
            kotlin.math.abs(contrast - 1f) > 0.01f ||
            kotlin.math.abs(saturation - 1f) > 0.01f ||
            kotlin.math.abs(warmth) > 0.005f ||
            vignette > 0.005f ||
            grain > 0.005f ||
            topScrimAlpha > 0.005f ||
            bottomScrimAlpha > 0.005f ||
            oledBlackBoost > 0.005f ||
            sharpness > 0.005f ||
            deband > 0.005f

    val isModified: Boolean
        get() = scale > 1.01f ||
            kotlin.math.abs(offsetXFraction) > 0.005f ||
            kotlin.math.abs(offsetYFraction) > 0.005f ||
            cropAlignment != CropAlignment.CENTER ||
            (rotationDegrees % 360) != 0 ||
            flipHorizontal ||
            hasLookEdits

    fun withPreset(preset: WallpaperFilterPreset): WallpaperEditParams = copy(
        brightness = preset.brightness,
        contrast = preset.contrast,
        saturation = preset.saturation,
        warmth = preset.warmth,
        vignette = preset.vignette,
        grain = preset.grain,
        oledBlackBoost = preset.oledBlackBoost,
        topScrimAlpha = preset.topScrimAlpha,
        presetName = preset.name,
    )

    fun withCustomLook(look: CustomEditorLook): WallpaperEditParams = copy(
        dimAlpha = look.dimAlpha,
        blurRadius = look.blurRadius,
        brightness = look.brightness,
        contrast = look.contrast,
        saturation = look.saturation,
        warmth = look.warmth,
        vignette = look.vignette,
        grain = look.grain,
        topScrimAlpha = look.topScrimAlpha,
        bottomScrimAlpha = look.bottomScrimAlpha,
        oledBlackBoost = look.oledBlackBoost,
        sharpness = look.sharpness,
        deband = look.deband,
        presetName = look.presetKey,
    )

    fun toColorMatrixArray(): FloatArray {
        // Base saturation matrix
        val s = saturation.coerceIn(0f, 2f)
        val invSat = 1f - s
        val rLum = 0.2126f * invSat
        val gLum = 0.7152f * invSat
        val bLum = 0.0722f * invSat

        val c = contrast.coerceIn(0.5f, 1.8f)
        val b = brightness.coerceIn(-0.5f, 0.5f) * 255f
        val t = (1f - c) * 127.5f + b

        val w = warmth.coerceIn(-0.5f, 0.5f) * 60f
        val rBias = w
        val bBias = -w

        return floatArrayOf(
            (rLum + s) * c, gLum * c, bLum * c, 0f, t + rBias,
            rLum * c, (gLum + s) * c, bLum * c, 0f, t,
            rLum * c, gLum * c, (bLum + s) * c, 0f, t + bBias,
            0f, 0f, 0f, 1f, 0f,
        )
    }
}

enum class WallpaperSortOrder(val label: String) {
    NEWEST("Newest"),
    TITLE_AZ("Title A–Z"),
    RESOLUTION("Resolution"),
}

enum class CollectionSortOrder(val label: String) {
    NEWEST("Newest"),
    NAME_AZ("Name A–Z"),
    MOST_WALLPAPERS("Most wallpapers"),
}

data class CollectionSummary(
    val id: String,
    val name: String,
    val createdAt: Long,
    val wallpaperIds: Set<String>,
    val coverItem: WallpaperItem?,
) {
    val itemCount: Int get() = wallpaperIds.size
}

fun filterAndSortCollections(
    collections: List<CollectionSummary>,
    query: String,
    sortOrder: CollectionSortOrder,
): List<CollectionSummary> {
    val needle = query.trim()
    val filtered = if (needle.isEmpty()) {
        collections
    } else {
        collections.filter { it.name.contains(needle, ignoreCase = true) }
    }
    return when (sortOrder) {
        CollectionSortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
        CollectionSortOrder.NAME_AZ -> filtered.sortedBy { it.name.lowercase() }
        CollectionSortOrder.MOST_WALLPAPERS -> filtered.sortedWith(
            compareByDescending<CollectionSummary> { it.itemCount }
                .thenByDescending { it.createdAt },
        )
    }
}

object CuratedCatalog {
    val starterWallpapers: List<WallpaperItem> = listOf(
        WallpaperItem(
            id = "curated_dune",
            title = "Twilight Crescent",
            prompt = "Sweeping golden-amber desert sand dunes at blue hour twilight beneath a crisp sliver crescent moon and velvety indigo sky.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_dune_1797787690449,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_liquid",
            title = "Chromatic Mercury",
            prompt = "Minimalist 3D liquid chrome waves catching iridescent peach, electric indigo, and cyan studio rim reflections over matte charcoal.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "4K",
            drawableRes = R.drawable.img_wall_liquid_1797788971270,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_nebula",
            title = "Velvet Nebula",
            prompt = "Swirling violet and dusty rose interstellar nebula clouds fading into rich obsidian starfield with delicate amber dust pillars.",
            style = WallpaperStyle.COSMIC.displayName,
            aspectRatio = "9:16",
            resolution = "4K",
            drawableRes = R.drawable.img_wall_nebula_1797788971219,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_botanical",
            title = "Frosted Monstera",
            prompt = "Translucent frosted glass monstera leaves glowing softly with diffused jade and pearl sunlight against misty pale sage.",
            style = WallpaperStyle.BOTANICAL.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_botanical_1797787690612,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_arch",
            title = "Travertine Arch",
            prompt = "Curved travertine and dark slate brutalist archway framing a clear azure sky with razor sharp golden hour diagonal shadows.",
            style = WallpaperStyle.ARCHITECTURE.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_arch_1797787704748,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_aurora",
            title = "Arctic Mirror",
            prompt = "Glowing emerald and turquoise aurora borealis ribbons sweeping across a starry midnight sky reflected over black volcanic sand.",
            style = WallpaperStyle.OLED_DARK.displayName,
            aspectRatio = "9:16",
            resolution = "4K",
            drawableRes = R.drawable.img_wall_aurora_1797788971969,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_peaks",
            title = "Alpenglow Ridge",
            prompt = "Jagged snow-dusted dolomite peaks emerging above soft pearl valley fog with warm coral sunrise alpenglow.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_peaks_1797788973247,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_silk",
            title = "Pleated Indigo",
            prompt = "Sculptural pleated silk drapery in deep midnight indigo transitioning smoothly to warm champagne gold specular highlights.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_silk_1797788971482,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_courtyard",
            title = "Azure Courtyard",
            prompt = "Stark ivory limewash geometric arches casting cobalt diagonal shadows beside a tranquil turquoise reflection pool.",
            style = WallpaperStyle.ARCHITECTURE.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_courtyard_1797788972486,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_cedar",
            title = "Kyoto Dawn",
            prompt = "Tall misty Kyoto cedar forest trunks fading into silver dawn fog above delicate moss-covered stones and subtle sunbeams.",
            style = WallpaperStyle.BOTANICAL.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_cedar_1797788988005,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_eclipse",
            title = "Golden Eclipse",
            prompt = "Minimalist golden-amber diamond ring solar corona emerging behind a matte obsidian sphere in a velvety pitch-black starfield.",
            style = WallpaperStyle.COSMIC.displayName,
            aspectRatio = "9:16",
            resolution = "4K",
            drawableRes = R.drawable.img_wall_eclipse_1797788985221,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_midnight_ink",
            title = "Midnight Ink Bloom",
            prompt = "Deep OLED obsidian-black background with luminous midnight ink clouds blooming in electric indigo and deep cyan, soft volumetric wisps drifting upward, calm dark space in the upper third for a lock screen clock.",
            style = WallpaperStyle.OLED_DARK.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_midnightink_1798300000001,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_obsidian_tides",
            title = "Obsidian Tides",
            prompt = "Layered liquid obsidian waves with fine champagne and silver rim highlights over deep black, flowing horizontal dark silk tides with soft warm glow.",
            style = WallpaperStyle.OLED_DARK.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_obsidiantides_1798300000002,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_noir_glass",
            title = "Noir Glass",
            prompt = "Translucent midnight blue glass ribbons twisting vertically over pure black, crisp silver-blue edge highlights and subtle refraction bands, sleek OLED darkroom mood.",
            style = WallpaperStyle.OLED_DARK.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_noirglass_1798300000003,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_ember_veil",
            title = "Ember Veil",
            prompt = "Dark volcanic obsidian monolith fractured by glowing molten amber cracks, drifting ember sparks and warm smoky haze against pure black night.",
            style = WallpaperStyle.OLED_DARK.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_emberveil_1798300000004,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_iridescent_fold",
            title = "Iridescent Fold",
            prompt = "Sculptural iridescent satin folds flowing vertically across deep violet air, shifting through magenta, coral, periwinkle and cyan with soft luminous ridges.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_iridescentfold_1798300000005,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_porcelain_drift",
            title = "Porcelain Drift",
            prompt = "Layered matte porcelain ceramic waves in ivory and deep cobalt blue, soft studio light, gentle cast shadows and glazed edges, minimalist sculptural 3D artwork.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_porcelain_1798300000006,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_jade_cascade",
            title = "Jade Cascade",
            prompt = "Liquid jade green and champagne gold 3D waves cascading diagonally over deep forest-black, glossy satin highlights and gold dust bokeh.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_jadecascade_1798300000007,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_violet_terrain",
            title = "Violet Terrain",
            prompt = "Glowing violet and cyan neon contour ridgelines rising like luminous topographic mountains beneath a starry indigo sky, abstract 3D terrain.",
            style = WallpaperStyle.ABSTRACT_3D.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_violetterrain_1798300000008,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_cloud_sea",
            title = "Cloud Sea",
            prompt = "Dawn alpine peaks piercing through a vast billowing sea of clouds, warm peach sunrise glow on the horizon, soft layered sky and painterly atmospheric depth.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_cloudsea_1798300000009,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_basalt_coast",
            title = "Basalt Coast",
            prompt = "Moody blue-hour long exposure of black basalt sea stacks rising from a mirror-calm sea beside wet reflective volcanic sand, silver overcast sky.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_basaltcoast_1798300000010,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_dune_silence",
            title = "Dune Silence",
            prompt = "Minimalist warm desert sand dunes at golden hour, sweeping sunlit crests and deep umber slip-face shadows, soft hazy apricot sky.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_dunesilence_1798300000011,
            width = 1080,
            height = 1920,
        ),
        WallpaperItem(
            id = "curated_frost_fjord",
            title = "Frost Fjord",
            prompt = "Blue-hour fjord reflecting jagged snow-covered mountain walls in mirror-still dark water, pale twilight sky and soft arctic mist.",
            style = WallpaperStyle.EDITORIAL_PHOTO.displayName,
            aspectRatio = "9:16",
            resolution = "2K",
            drawableRes = R.drawable.img_wall_frostfjord_1798300000012,
            width = 1080,
            height = 1920,
        ),
    )

    val inspirationPrompts: List<String> = listOf(
        "Liquid chrome waves floating over matte obsidian with subtle peach rim light",
        "Misty Kyoto cedar forest bathed in quiet silver dawn sunlight",
        "Minimalist coral ceramic spheres casting long geometric sunset shadows",
        "Bioluminescent arctic aurora ribbons over mirror-still black volcanic sand",
        "Abstract pleated silk drapery in deep midnight indigo and warm champagne",
        "Serene sunlit courtyard pool reflecting stark ivory minimalist arches",
    )

    fun drawableResForId(id: String): Int? =
        starterWallpapers.firstOrNull { it.id == id }?.drawableRes
}
