package com.example.work

import com.example.data.AutoRotateConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperRotationSchedulerTest {
    @Test
    fun `rotation interval honors selected hours in both library and AI modes`() {
        listOf(1, 6, 12, 24).forEach { hours ->
            assertEquals(
                hours.toLong(),
                rotationIntervalHours(AutoRotateConfig(intervalHours = hours, dailyFreshEnabled = false)),
            )
            assertEquals(
                hours.toLong(),
                rotationIntervalHours(AutoRotateConfig(intervalHours = hours, dailyFreshEnabled = true)),
            )
        }
    }

    @Test
    fun `rotation interval clamps invalid configured hours to at least one`() {
        assertEquals(1L, rotationIntervalHours(AutoRotateConfig(intervalHours = 0)))
        assertEquals(1L, rotationIntervalHours(AutoRotateConfig(intervalHours = -4, dailyFreshEnabled = true)))
    }
}
