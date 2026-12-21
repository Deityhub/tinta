package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPattern
import com.example.data.ProceduralWallpaperEngine
import com.example.data.WallpaperAspect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `all procedural patterns render valid preview bitmaps`() = runBlocking {
    ProceduralPattern.entries.forEach { pattern ->
      val bmp = ProceduralWallpaperEngine.generatePreview(
        config = ProceduralConfig(pattern = pattern),
        aspect = WallpaperAspect.PORTRAIT_9_16,
      )
      assertTrue("Width invalid for $pattern", bmp.width > 0)
      assertTrue("Height invalid for $pattern", bmp.height > 0)
      bmp.recycle()
    }
  }
}
