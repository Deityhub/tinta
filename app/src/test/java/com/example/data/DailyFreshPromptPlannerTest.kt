package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DailyFreshPromptPlannerTest {
    @Test
    fun `plan uses the selected style and includes style-specific prompt details`() {
        val styles = listOf(
            WallpaperStyle.ABSTRACT_3D,
            WallpaperStyle.EDITORIAL_PHOTO,
            WallpaperStyle.ARCHITECTURE,
            WallpaperStyle.BOTANICAL,
            WallpaperStyle.OLED_DARK,
            WallpaperStyle.COSMIC,
        )
        styles.forEach { style ->
            val plan = DailyFreshPromptPlanner.plan(style, emptyList(), Random(7))
            assertEquals(style, plan.style)
            assertTrue(plan.subject.isNotBlank())
            assertTrue(plan.palette.isNotBlank())
            assertTrue(plan.lighting.isNotBlank())
            assertTrue(plan.composition.isNotBlank())
            assertTrue(plan.prompt.contains(plan.subject))
            assertTrue(plan.prompt.contains(plan.palette))
        }
    }

    @Test
    fun `plan avoids repeating recent subjects within the cooldown window`() {
        var history = emptyList<DailyFreshPlan>()
        val seenSubjects = mutableListOf<String>()
        repeat(7) {
            val plan = DailyFreshPromptPlanner.plan(WallpaperStyle.ARCHITECTURE, history, Random(100 + it))
            assertFalse(plan.subject in seenSubjects)
            seenSubjects += plan.subject
            history = listOf(plan) + history
        }
    }

    @Test
    fun `plan avoids repeating a recorded concept fingerprint`() {
        var history = emptyList<DailyFreshPlan>()
        val seenFingerprints = mutableSetOf<String>()
        repeat(10) { index ->
            val plan = DailyFreshPromptPlanner.plan(WallpaperStyle.OLED_DARK, history, Random(index + 41))
            assertFalse(plan.fingerprint in seenFingerprints)
            seenFingerprints += plan.fingerprint
            history = listOf(plan) + history
        }
        val first = DailyFreshPromptPlanner.plan(WallpaperStyle.COSMIC, emptyList(), Random(9))
        val second = DailyFreshPromptPlanner.plan(WallpaperStyle.COSMIC, listOf(first), Random(9))
        assertNotEquals(first.fingerprint, second.fingerprint)
    }
}
