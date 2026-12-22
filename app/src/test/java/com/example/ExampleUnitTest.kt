package com.example

import com.example.data.DialogStyle
import com.example.data.ProceduralPattern
import com.example.data.ThemeSettings
import com.example.ui.components.resolveDialogStyle
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun dialogStyle_defaultsToDefaultOneUiBehavior() {
    assertEquals(DialogStyle.DEFAULT, ThemeSettings().dialogStyle)
    assertEquals(DialogStyle.DEFAULT, resolveDialogStyle(DialogStyle.DEFAULT))
    assertEquals(DialogStyle.MATERIAL_YOU, resolveDialogStyle(DialogStyle.MATERIAL_YOU))
  }

  @Test
  fun proceduralPatterns_includeExpandedPresets() {
    assertTrue(ProceduralPattern.entries.size >= 8)
    assertTrue(ProceduralPattern.FROSTED_GLASS in ProceduralPattern.entries)
    assertTrue(ProceduralPattern.LIQUID_SILK in ProceduralPattern.entries)
    assertTrue(ProceduralPattern.SOLAR_HALO in ProceduralPattern.entries)
    assertTrue(ProceduralPattern.PRISM_RIBBON in ProceduralPattern.entries)
    assertTrue(ProceduralPattern.TOPO_CONTOUR in ProceduralPattern.entries)
  }

  @Test
  fun liveParallax_modelsAndLegacyMigrationWork() {
    assertEquals(
      com.example.data.ParallaxEffect.GYRO_DEPTH,
      com.example.data.ParallaxEffect.fromStored("PARALLAX_PHOTO"),
    )
    assertEquals(
      com.example.data.ParallaxEffect.CINEMATIC_3D,
      com.example.data.ParallaxEffect.fromStored("DEPTH_CINEMATIC"),
    )
    assertEquals(
      com.example.data.ParallaxEffect.CHROMATIC_WAVE,
      com.example.data.ParallaxEffect.fromStored("GLITCH_WAVE"),
    )
    assertEquals(
      com.example.data.MotionAxis.HORIZONTAL,
      com.example.data.MotionAxis.fromStored("HORIZONTAL"),
    )
    assertEquals(
      com.example.data.MotionAxis.BOTH,
      com.example.data.MotionAxis.fromStored("UNKNOWN"),
    )

    val cfgA = com.example.data.LiveWallpaperConfig(
      photoWallpaperId = "w1",
      photoLocalPath = "/tmp/a.png",
      photoVersion = 1L,
    )
    val cfgB = cfgA.copy(photoVersion = 2L)
    assertNotEquals(cfgA.photoCacheKey, cfgB.photoCacheKey)
    assertTrue(cfgA.hasPhotoSource)
    assertFalse(com.example.data.LiveWallpaperConfig().hasPhotoSource)
  }
}
