package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "wallpaper_collection_cross_ref",
    primaryKeys = ["collectionId", "wallpaperId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["wallpaperId"])],
)
data class WallpaperCollectionCrossRef(
    val collectionId: String,
    val wallpaperId: String,
    val addedAt: Long = System.currentTimeMillis(),
)
