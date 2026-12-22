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

  @Test
  fun wallpaperEditRenderer_oledCrushAndGrainWorkDeterministically() {
    val darkPixel = (0xFF shl 24) or (20 shl 16) or (20 shl 8) or 20
    val brightPixel = (0xFF shl 24) or (200 shl 16) or (200 shl 8) or 200
    val pixels = intArrayOf(darkPixel, brightPixel)
    com.example.data.WallpaperEditRenderer.applyOledCrushToPixels(pixels, 0.2f)
    assertEquals(0xFF000000.toInt(), pixels[0])
    assertTrue(((pixels[1] shr 16) and 0xFF) < 200)

    val g1 = intArrayOf(0xFF808080.toInt(), 0xFF808080.toInt(), 0xFF808080.toInt())
    val g2 = g1.copyOf()
    com.example.data.WallpaperEditRenderer.applyFilmGrainToPixels(g1, 0.2f)
    com.example.data.WallpaperEditRenderer.applyFilmGrainToPixels(g2, 0.2f)
    assertArrayEquals(g1, g2)
  }

  @Test
  fun wallpaperEditRenderer_cropPanUsesVisibleCropSpanAndAlignment() {
    // Wide 2000x1000 image displayed in a 1000x2000 portrait target -> baseCropW=500, baseCropH=1000
    val centered = com.example.data.WallpaperEditRenderer.computeCropRect(
      srcW = 2000,
      srcH = 1000,
      targetW = 1000,
      targetH = 2000,
      editParams = com.example.data.WallpaperEditParams(scale = 2f, offsetXFraction = 0.25f),
    )
    assertEquals(250, centered.width)
    assertEquals(500, centered.height)
    // Shift right by 0.25 * visibleSpan(250) = 62.5 -> left = (2000-250)/2 - 62.5 = 812.5 -> 813
    assertEquals(813, centered.left)

    // Tall image under TOP alignment and zoom=2 centers within [0, baseCropH]
    val topZoomed = com.example.data.WallpaperEditRenderer.computeCropRect(
      srcW = 1000,
      srcH = 2000,
      targetW = 1000,
      targetH = 1000,
      editParams = com.example.data.WallpaperEditParams(
        scale = 2f,
        cropAlignment = com.example.data.CropAlignment.TOP,
      ),
    )
    assertEquals(500, topZoomed.width)
    assertEquals(500, topZoomed.height)
    assertEquals(250, topZoomed.top)
  }

  @Test
  fun wallpaperEditRenderer_blurAndScreenNormalizationScaleProportionally() {
    val previewBlur = com.example.data.WallpaperEditRenderer.computeBlurParams(12, 405, 720)
    val exportBlur = com.example.data.WallpaperEditRenderer.computeBlurParams(12, 1080, 2400)
    val previewRatio = previewBlur.sigmaPx / 405f
    val exportRatio = exportBlur.sigmaPx / 1080f
    assertEquals(previewRatio, exportRatio, 0.002f)

    // 720x1600 (9:20) scales to 1080x2400 instead of distorting to 1080x1920
    assertEquals(
      1080 to 2400,
      com.example.data.WallpaperEditRenderer.normalizeScreenDimensions(720, 1600),
    )
    // Landscape tablet stays landscape
    assertEquals(
      1920 to 1080,
      com.example.data.WallpaperEditRenderer.normalizeScreenDimensions(1920, 1080),
    )
  }

  @Test
  fun editorHistory_discreteAndGestureUndoRedoWork() {
    val base = com.example.data.WallpaperEditParams()
    val dimmed = base.copy(dimAlpha = 0.3f)
    val blurred = dimmed.copy(blurRadius = 8)

    var history = com.example.data.EditorHistoryState()
    history = history.push(base, dimmed)
    assertTrue(history.canUndo)
    assertFalse(history.canRedo)

    // Gesture drag from dimmed -> blurred commits as a single undo step
    history = history.beginGesture(dimmed)
    history = history.commitGesture(blurred)

    val (afterUndo1, h1) = history.undo(blurred)
    assertEquals(dimmed, afterUndo1)
    assertTrue(h1.canRedo)

    val (afterRedo, h2) = h1.redo(afterUndo1)
    assertEquals(blurred, afterRedo)
    assertTrue(h2.canUndo)

    // New discrete edit clears redo branch
    val (afterUndo2, h3) = h2.undo(blurred)
    val flipped = afterUndo2.copy(flipHorizontal = true)
    val h4 = h3.push(afterUndo2, flipped)
    assertFalse(h4.canRedo)
  }

  @Test
  fun customEditorLook_preservesFramingWhenApplied() {
    val framed = com.example.data.WallpaperEditParams(
      scale = 1.8f,
      offsetXFraction = 0.1f,
      rotationDegrees = 90,
      flipHorizontal = true,
    )
    val look = com.example.data.CustomEditorLook(
      id = "test_look",
      name = "Midnight Crisp",
      oledBlackBoost = 0.25f,
      sharpness = 0.6f,
      deband = 0.4f,
    )
    val applied = framed.withCustomLook(look)
    assertEquals(1.8f, applied.scale, 0.001f)
    assertEquals(90, applied.rotationDegrees)
    assertTrue(applied.flipHorizontal)
    assertEquals(0.25f, applied.oledBlackBoost, 0.001f)
    assertEquals(0.6f, applied.sharpness, 0.001f)
    assertEquals(0.4f, applied.deband, 0.001f)
    assertEquals("LOOK:test_look", applied.presetName)
    assertTrue(look.summaryTags().contains("OLED"))
    assertTrue(look.summaryTags().contains("Sharp"))
    assertTrue(look.summaryTags().contains("Deband"))
  }

  @Test
  fun colorPaletteExtractor_classifiesAndMatchesMoods() {
    assertEquals(
      com.example.data.WallpaperMood.OLED_DARK,
      com.example.data.ColorPaletteExtractor.classifyMood(0.65f, 0.18f, 0.2f, com.example.data.ColorFamily.OLED),
    )
    assertEquals(
      com.example.data.WallpaperMood.VIBRANT_BOLD,
      com.example.data.ColorPaletteExtractor.classifyMood(0.1f, 0.55f, 0.62f, com.example.data.ColorFamily.VIOLET),
    )
    assertEquals(
      com.example.data.WallpaperMood.WARM_COZY,
      com.example.data.ColorPaletteExtractor.classifyMood(0.1f, 0.6f, 0.35f, com.example.data.ColorFamily.WARM),
    )
    assertEquals(
      com.example.data.WallpaperMood.COOL_AIRY,
      com.example.data.ColorPaletteExtractor.classifyMood(0.1f, 0.6f, 0.30f, com.example.data.ColorFamily.COOL),
    )
  }

  @Test
  fun wallpaperEditRenderer_sharpenBoostsEdgeAndDebandIsDeterministic() {
    // 5x5 image with a bright center pixel surrounded by mid-gray
    val gray = (0xFF shl 24) or (120 shl 16) or (120 shl 8) or 120
    val bright = (0xFF shl 24) or (170 shl 16) or (170 shl 8) or 170
    val pixels = IntArray(25) { gray }.also { it[12] = bright }
    com.example.data.WallpaperEditRenderer.applySharpnessToPixels(pixels, 5, 5, 0.8f)
    val sharpenedCenterR = (pixels[12] shr 16) and 0xFF
    assertTrue("Expected sharpened edge > 170, got $sharpenedCenterR", sharpenedCenterR > 170)

    // De-banding should produce identical results for identical input
    val band1 = IntArray(25) { i ->
      val v = 100 + (i % 5) * 2
      (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    val band2 = band1.copyOf()
    com.example.data.WallpaperEditRenderer.applyDebandToPixels(band1, 5, 5, 0.5f)
    com.example.data.WallpaperEditRenderer.applyDebandToPixels(band2, 5, 5, 0.5f)
    assertArrayEquals(band1, band2)
  }
}
