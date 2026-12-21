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
}
