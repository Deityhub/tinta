package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

class AutoRotateScheduleTest {
    @Test
    fun `playlist disabled uses the selected single style`() {
        val config = AutoRotateConfig(
            dailyFreshStyle = WallpaperStyle.BOTANICAL,
            aiRotationStylePlaylistEnabled = false,
            aiRotationStylePlaylist = listOf(WallpaperStyle.ARCHITECTURE, WallpaperStyle.COSMIC),
        )

        assertEquals(
            WallpaperStyle.BOTANICAL,
            resolveAiRotationStyle(config, history = emptyList()),
        )
    }

    @Test
    fun `playlist advances to the next style after the last generated style`() {
        val config = AutoRotateConfig(
            aiRotationStylePlaylistEnabled = true,
            aiRotationStylePlaylist = listOf(
                WallpaperStyle.COSMIC,
                WallpaperStyle.ABSTRACT_3D,
                WallpaperStyle.BOTANICAL,
            ),
        )
        val latest = DailyFreshPlan(
            style = WallpaperStyle.ABSTRACT_3D,
            subject = "Subject",
            palette = "Palette",
            lighting = "Lighting",
            composition = "Composition",
            prompt = "Prompt",
        )

        assertEquals(
            WallpaperStyle.BOTANICAL,
            resolveAiRotationStyle(config, history = listOf(latest)),
        )
    }

    @Test
    fun `playlist wraps around and falls back to first style when history is outside it`() {
        val config = AutoRotateConfig(
            aiRotationStylePlaylistEnabled = true,
            aiRotationStylePlaylist = listOf(
                WallpaperStyle.ARCHITECTURE,
                WallpaperStyle.BOTANICAL,
            ),
        )
        val lastInPlaylist = DailyFreshPlan(
            style = WallpaperStyle.BOTANICAL,
            subject = "Subject",
            palette = "Palette",
            lighting = "Lighting",
            composition = "Composition",
            prompt = "Prompt",
        )
        val outsidePlaylist = lastInPlaylist.copy(style = WallpaperStyle.COSMIC)

        assertEquals(
            WallpaperStyle.ARCHITECTURE,
            resolveAiRotationStyle(config, history = listOf(lastInPlaylist)),
        )
        assertEquals(
            WallpaperStyle.ARCHITECTURE,
            resolveAiRotationStyle(config, history = listOf(outsidePlaylist)),
        )
    }

    @Test
    fun `playlist with empty saved list falls back to the single style`() {
        val config = AutoRotateConfig(
            dailyFreshStyle = WallpaperStyle.COSMIC,
            aiRotationStylePlaylistEnabled = true,
            aiRotationStylePlaylist = emptyList(),
        )

        assertEquals(
            WallpaperStyle.COSMIC,
            resolveAiRotationStyle(config, history = emptyList()),
        )
    }

    @Test
    fun `next interval run is based on the last attempt when enabled`() {
        val lastAttempt = 1_000_000L
        val config = AutoRotateConfig(
            enabled = true,
            intervalHours = 6,
            lastRotationAttemptAt = lastAttempt,
        )

        assertEquals(
            lastAttempt + TimeUnit.HOURS.toMillis(6),
            nextAiRotationRunAtMillis(config, nowMs = 100_000L),
        )
        val overdueNow = lastAttempt + TimeUnit.HOURS.toMillis(7)
        assertEquals(
            overdueNow,
            nextAiRotationRunAtMillis(config, nowMs = overdueNow),
        )
        assertNull(nextAiRotationRunAtMillis(config.copy(enabled = false), nowMs = 100_000L))
        assertEquals(
            100_000L + TimeUnit.HOURS.toMillis(6),
            nextAiRotationRunAtMillis(config.copy(lastRotationAttemptAt = 0L), nowMs = 100_000L),
        )
        assertEquals(
            lastAttempt + TimeUnit.HOURS.toMillis(6),
            scheduledRotationDueAtMillis(config, nowMs = overdueNow),
        )
    }

    @Test
    fun `next day night run uses the upcoming day or night transition`() {
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val config = AutoRotateConfig(
            enabled = true,
            dayNightEnabled = true,
            useSolarSchedule = false,
            dayStartHour = 7,
            nightStartHour = 19,
        )

        val next = nextAiRotationRunAtMillis(config, nowMs = now)

        assertEquals(now + TimeUnit.HOURS.toMillis(11), next)
    }
}
