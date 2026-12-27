package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyFreshPruneTest {
    @Test
    fun `prune keeps latest favorites protected and collection items`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PrismWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.wallpaperDao()
            val collectionDao = db.collectionDao()
            collectionDao.insertCollection(CollectionEntity(id = "col_keep", name = "Keepers", createdAt = 0L))

            fun daily(id: String, age: Long, favorite: Boolean = false): WallpaperEntity = WallpaperEntity(
                id = id,
                title = id,
                prompt = "prompt-$id",
                style = WallpaperStyle.ABSTRACT_3D.displayName,
                aspectRatio = "9:16",
                resolution = "2K",
                isUserGenerated = true,
                isDailyFresh = true,
                isFavorite = favorite,
                createdAt = age,
            )

            val items = listOf(
                daily("new_1", 20),
                daily("new_2", 19),
                daily("new_3", 18),
                daily("favorite_old", 1, favorite = true),
                daily("protected_old", 2),
                daily("collection_old", 3),
                daily("prune_old", 4),
            )
            items.forEach { dao.upsert(it) }
            collectionDao.insertCrossRef(
                WallpaperCollectionCrossRef(
                    collectionId = "col_keep",
                    wallpaperId = "collection_old",
                    addedAt = 0L,
                ),
            )

            val repo = WallpaperRepository(
                dao = dao,
                appliedDao = db.appliedWallpaperDao(),
                collectionDao = collectionDao,
                editConfigDao = db.editConfigDao(),
                promptRecipeDao = db.promptRecipeDao(),
                customEditorLookDao = db.customEditorLookDao(),
                deviceHelper = WallpaperDeviceHelper(context),
            )

            val deleted = repo.pruneDailyFreshWallpapers(
                keepLatest = 3,
                protectedIds = setOf("protected_old"),
            )

            assertEquals(1, deleted)
            assertNotNull(dao.getById("new_1"))
            assertNotNull(dao.getById("new_2"))
            assertNotNull(dao.getById("new_3"))
            assertNotNull(dao.getById("favorite_old"))
            assertNotNull(dao.getById("protected_old"))
            assertNotNull(dao.getById("collection_old"))
            assertNull(dao.getById("prune_old"))
        } finally {
            db.close()
        }
    }
}
