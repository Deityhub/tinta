package com.example.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreviewDraftWallpaperTest {
    private lateinit var context: Context
    private lateinit var db: PrismWallDatabase
    private lateinit var deviceHelper: WallpaperDeviceHelper
    private lateinit var repository: WallpaperRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PrismWallDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        deviceHelper = WallpaperDeviceHelper(context)
        repository = WallpaperRepository(
            dao = db.wallpaperDao(),
            appliedDao = db.appliedWallpaperDao(),
            collectionDao = db.collectionDao(),
            editConfigDao = db.editConfigDao(),
            promptRecipeDao = db.promptRecipeDao(),
            customEditorLookDao = db.customEditorLookDao(),
            deviceHelper = deviceHelper,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `preview drafts are not added to the library until explicitly saved`() = runBlocking {
        val bitmap = Bitmap.createBitmap(64, 128, Bitmap.Config.ARGB_8888)
        val draft = try {
            repository.createPreviewWallpaper(
                bitmap = bitmap,
                prompt = "Preview design",
                style = WallpaperStyle.ABSTRACT_3D,
                aspect = WallpaperAspect.PORTRAIT_9_16,
                resolution = WallpaperResolution.RES_1K,
            )
        } finally {
            bitmap.recycle()
        }

        assertTrue(draft.id.startsWith(PREVIEW_WALLPAPER_ID_PREFIX))
        assertNull(db.wallpaperDao().getById(draft.id))
        assertFalse(repository.isWallpaperSaved(draft.id))
        assertTrue(File(draft.localPath!!).exists())

        val saved = repository.ensureWallpaperSaved(draft)
        assertEquals(draft.id, saved.id)
        assertTrue(repository.isWallpaperSaved(draft.id))
        assertEquals(draft.localPath, db.wallpaperDao().getById(draft.id)?.localPath)

        deviceHelper.deleteInternalFile(draft.localPath)
    }

    @Test
    fun `generated drafts stay out of the library until saved explicitly`() = runBlocking {
        val bitmap = Bitmap.createBitmap(64, 128, Bitmap.Config.ARGB_8888)
        val draft = try {
            repository.createDraftWallpaper(
                bitmap = bitmap,
                prompt = "Quiet alpine glass study",
                style = WallpaperStyle.ABSTRACT_3D,
                aspect = WallpaperAspect.PORTRAIT_9_16,
                resolution = WallpaperResolution.RES_2K,
            )
        } finally {
            bitmap.recycle()
        }

        assertTrue(draft.id.startsWith(DRAFT_WALLPAPER_ID_PREFIX))
        assertNull(db.wallpaperDao().getById(draft.id))
        assertFalse(repository.isWallpaperSaved(draft.id))

        repository.ensureWallpaperSaved(draft)
        assertTrue(repository.isWallpaperSaved(draft.id))
        assertEquals(draft.localPath, db.wallpaperDao().getById(draft.id)?.localPath)

        deviceHelper.deleteInternalFile(draft.localPath)
    }
}
