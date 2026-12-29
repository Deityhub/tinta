package com.example.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CollectionPackManagerTest {
    @Test
    fun `collection pack round trip restores wallpapers images edits and members`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deviceHelper = WallpaperDeviceHelper(context)
        val sourceDb = Room.inMemoryDatabaseBuilder(context, PrismWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val targetDb = Room.inMemoryDatabaseBuilder(context, PrismWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val packFile = File(context.cacheDir, "roundtrip_${System.nanoTime()}.tinta-pack.zip")
        val imageFile = File(deviceHelper.wallpapersDir, "pack_wallpaper.png")
        try {
            val bitmap = Bitmap.createBitmap(32, 64, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(0xFF336699.toInt())
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()

            sourceDb.collectionDao().insertCollection(
                CollectionEntity(id = "col_source", name = "Neon Calm", createdAt = 100L),
            )
            sourceDb.wallpaperDao().upsert(
                WallpaperEntity(
                    id = "pack_wallpaper",
                    title = "Blue Hour",
                    prompt = "prompt",
                    style = WallpaperStyle.ABSTRACT_3D.displayName,
                    aspectRatio = "9:16",
                    resolution = "HD",
                    localPath = imageFile.absolutePath,
                    isUserGenerated = true,
                    width = 32,
                    height = 64,
                    createdAt = 10L,
                ),
            )
            val curatedId = CuratedCatalog.starterWallpapers.first().id
            sourceDb.wallpaperDao().upsert(
                WallpaperEntity(
                    id = curatedId,
                    title = "Curated Pick",
                    prompt = "prompt",
                    style = WallpaperStyle.ABSTRACT_3D.displayName,
                    aspectRatio = "9:16",
                    resolution = "2K",
                    isUserGenerated = false,
                    createdAt = 20L,
                ),
            )
            sourceDb.collectionDao().insertCrossRef(
                WallpaperCollectionCrossRef("col_source", "pack_wallpaper", 30L),
            )
            sourceDb.collectionDao().insertCrossRef(
                WallpaperCollectionCrossRef("col_source", curatedId, 40L),
            )
            sourceDb.editConfigDao().upsert(
                WallpaperEditConfigEntity(
                    wallpaperId = "pack_wallpaper",
                    scale = 1.25f,
                    brightness = 0.1f,
                    presetName = WallpaperFilterPreset.MOODY.name,
                ),
            )

            val export = CollectionPackManager.exportCollectionPackToFile(
                destFile = packFile,
                collectionId = "col_source",
                db = sourceDb,
                deviceHelper = deviceHelper,
            ).getOrThrow()

            assertEquals("Neon Calm", export.collectionName)
            assertEquals(2, export.wallpaperCount)
            assertEquals(1, export.imageCount)
            assertTrue(packFile.exists() && packFile.length() > 0L)

            imageFile.delete()
            assertFalse(imageFile.exists())

            val imported = CollectionPackManager.importCollectionPackFromFile(
                context = context,
                sourceFile = packFile,
                db = targetDb,
                deviceHelper = deviceHelper,
            ).getOrThrow()

            assertEquals("Neon Calm", imported.collectionName)
            assertEquals(2, imported.wallpapersAdded)
            assertEquals(0, imported.wallpapersReused)
            assertEquals(1, imported.imagesRestored)
            assertEquals(1, imported.editConfigsRestored)
            assertTrue(imageFile.exists())
            assertEquals(2, targetDb.collectionDao().getWallpaperIdsInCollection(imported.collectionId).size)
            val restored = targetDb.wallpaperDao().getById("pack_wallpaper")
            assertNotNull(restored)
            assertEquals(imageFile.absolutePath, restored?.localPath)
            assertEquals(32, restored?.width)
            assertEquals(64, restored?.height)
            assertEquals("Neon Calm", targetDb.collectionDao().getAllCollectionsSnapshot().single().name)

            val edited = targetDb.editConfigDao().getById("pack_wallpaper")
            assertNotNull(edited)
            assertEquals(1.25f, edited?.scale ?: 0f, 0.0001f)
            assertEquals(WallpaperFilterPreset.MOODY.name, edited?.presetName)

            val reimported = CollectionPackManager.importCollectionPackFromFile(
                context = context,
                sourceFile = packFile,
                db = targetDb,
                deviceHelper = deviceHelper,
            ).getOrThrow()

            assertEquals("Neon Calm (Imported)", reimported.collectionName)
            assertEquals(0, reimported.wallpapersAdded)
            assertEquals(2, reimported.wallpapersReused)
            assertEquals(2, targetDb.collectionDao().getAllCollectionsSnapshot().size)
        } finally {
            sourceDb.close()
            targetDb.close()
            packFile.delete()
            imageFile.delete()
        }
    }

    @Test
    fun `import rejects non-pack files`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PrismWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val badFile = File(context.cacheDir, "not_a_pack_${System.nanoTime()}.zip").apply {
            writeText("not a zip archive")
        }
        try {
            val result = CollectionPackManager.importCollectionPackFromFile(
                context = context,
                sourceFile = badFile,
                db = db,
                deviceHelper = WallpaperDeviceHelper(context),
            )
            assertTrue(result.isFailure)
        } finally {
            db.close()
            badFile.delete()
        }
    }
}
