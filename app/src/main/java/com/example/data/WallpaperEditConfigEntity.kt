package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallpaper_edit_configs")
data class WallpaperEditConfigEntity(
    @PrimaryKey val wallpaperId: String,
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val cropAlignment: String = CropAlignment.CENTER.name,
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
    val updatedAt: Long = System.currentTimeMillis(),
)

fun WallpaperEditConfigEntity.toParams(): WallpaperEditParams = WallpaperEditParams(
    scale = scale,
    offsetXFraction = offsetXFraction,
    offsetYFraction = offsetYFraction,
    cropAlignment = runCatching { CropAlignment.valueOf(cropAlignment) }
        .getOrDefault(CropAlignment.CENTER),
    rotationDegrees = rotationDegrees,
    flipHorizontal = flipHorizontal,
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
    presetName = presetName,
)

fun WallpaperEditParams.toEntity(wallpaperId: String): WallpaperEditConfigEntity =
    WallpaperEditConfigEntity(
        wallpaperId = wallpaperId,
        scale = scale,
        offsetXFraction = offsetXFraction,
        offsetYFraction = offsetYFraction,
        cropAlignment = cropAlignment.name,
        rotationDegrees = rotationDegrees,
        flipHorizontal = flipHorizontal,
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
        presetName = presetName,
        updatedAt = System.currentTimeMillis(),
    )
