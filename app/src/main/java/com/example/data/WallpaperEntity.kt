package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallpapers")
data class WallpaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val prompt: String,
    val style: String,
    val aspectRatio: String,
    val resolution: String,
    val localPath: String? = null,
    val isFavorite: Boolean = false,
    val isUserGenerated: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isDailyFresh: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

fun WallpaperEntity.toDomain(): WallpaperItem = WallpaperItem(
    id = id,
    title = title,
    prompt = prompt,
    style = style,
    aspectRatio = aspectRatio,
    resolution = resolution,
    localPath = localPath,
    drawableRes = if (localPath == null) CuratedCatalog.drawableResForId(id) else null,
    isFavorite = isFavorite,
    isUserGenerated = isUserGenerated,
    isDailyFresh = isDailyFresh,
    width = width,
    height = height,
    createdAt = createdAt,
)

fun WallpaperItem.toEntity(favoriteOverride: Boolean = isFavorite): WallpaperEntity = WallpaperEntity(
    id = id,
    title = title,
    prompt = prompt,
    style = style,
    aspectRatio = aspectRatio,
    resolution = resolution,
    localPath = localPath,
    isFavorite = favoriteOverride,
    isUserGenerated = isUserGenerated,
    isDailyFresh = isDailyFresh,
    width = width,
    height = height,
    createdAt = createdAt,
)
