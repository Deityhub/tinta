package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Reusable saved editor look containing tone, screen, and enhancement parameters
 * without per-wallpaper crop/zoom/rotation so a look transfers cleanly across wallpapers.
 */
data class CustomEditorLook(
    val id: String,
    val name: String,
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
    val createdAt: Long = System.currentTimeMillis(),
) {
    val presetKey: String get() = "LOOK:$id"

    fun summaryTags(): List<String> = buildList {
        if (oledBlackBoost > 0.02f) add("OLED")
        if (blurRadius > 0) add("Blur")
        if (dimAlpha > 0.02f) add("Dim")
        if (topScrimAlpha > 0.02f || bottomScrimAlpha > 0.02f) add("Scrim")
        if (vignette > 0.02f) add("Vignette")
        if (grain > 0.02f) add("Grain")
        if (sharpness > 0.02f) add("Sharp")
        if (deband > 0.02f) add("Deband")
        if (isEmpty()) add("Tone")
    }
}

@Entity(tableName = "custom_editor_looks")
data class CustomEditorLookEntity(
    @PrimaryKey val id: String,
    val name: String,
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
    val createdAt: Long = System.currentTimeMillis(),
)

fun CustomEditorLookEntity.toDomain(): CustomEditorLook = CustomEditorLook(
    id = id,
    name = name,
    dimAlpha = dimAlpha,
    blurRadius = blurRadius,
    brightness = brightness,
    contrast = contrast,
    saturation = saturation,
    warmth = warmth,
    vignette = vignette,
    grain = grain,
    topScrimAlpha = topScrimAlpha,
    bottomScrimAlpha = bottomScrimAlpha,
    oledBlackBoost = oledBlackBoost,
    sharpness = sharpness,
    deband = deband,
    createdAt = createdAt,
)

fun CustomEditorLook.toEntity(): CustomEditorLookEntity = CustomEditorLookEntity(
    id = id,
    name = name,
    dimAlpha = dimAlpha,
    blurRadius = blurRadius,
    brightness = brightness,
    contrast = contrast,
    saturation = saturation,
    warmth = warmth,
    vignette = vignette,
    grain = grain,
    topScrimAlpha = topScrimAlpha,
    bottomScrimAlpha = bottomScrimAlpha,
    oledBlackBoost = oledBlackBoost,
    sharpness = sharpness,
    deband = deband,
    createdAt = createdAt,
)

fun WallpaperEditParams.toCustomEditorLook(id: String, name: String): CustomEditorLook =
    CustomEditorLook(
        id = id,
        name = name.trim().ifBlank { "Custom Look" },
        dimAlpha = dimAlpha,
        blurRadius = blurRadius,
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        warmth = warmth,
        vignette = vignette,
        grain = grain,
        topScrimAlpha = topScrimAlpha,
        bottomScrimAlpha = bottomScrimAlpha,
        oledBlackBoost = oledBlackBoost,
        sharpness = sharpness,
        deband = deband,
        createdAt = System.currentTimeMillis(),
    )
