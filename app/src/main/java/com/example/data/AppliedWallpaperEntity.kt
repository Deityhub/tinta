package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "applied_history")
data class AppliedWallpaperEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val wallpaperId: String,
    val target: String,
    val appliedAt: Long = System.currentTimeMillis(),
    val title: String,
    val prompt: String,
    val style: String,
    val aspectRatio: String,
    val resolution: String,
    val localPath: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val isUserGenerated: Boolean = false,
)

fun AppliedWallpaperEntity.toHistoryItem(): AppliedHistoryItem {
    val parsedTarget = runCatching { WallpaperTarget.valueOf(target) }
        .getOrDefault(WallpaperTarget.BOTH)
    val item = WallpaperItem(
        id = wallpaperId,
        title = title,
        prompt = prompt,
        style = style,
        aspectRatio = aspectRatio,
        resolution = resolution,
        localPath = localPath,
        drawableRes = if (localPath == null) CuratedCatalog.drawableResForId(wallpaperId) else null,
        isUserGenerated = isUserGenerated,
        width = width,
        height = height,
        createdAt = appliedAt,
    )
    return AppliedHistoryItem(
        id = id,
        wallpaper = item,
        target = parsedTarget,
        appliedAt = appliedAt,
    )
}
