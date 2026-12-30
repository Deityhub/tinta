package com.example.work

import com.example.data.AutoRotateConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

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

    @Test
    fun `duplicate trigger is skipped only when the next rotation is still in the future`() {
        val dueAt = 1_000_000L
        val attemptedAt = dueAt + 1_000L
        val config = AutoRotateConfig(
            enabled = true,
            intervalHours = 1,
            lastRotationAttemptAt = attemptedAt,
        )

        assertTrue(
            shouldSkipScheduledRotation(
                config = config,
                scheduledDueAt = dueAt,
                nowMs = attemptedAt + TimeUnit.MINUTES.toMillis(30L),
            ),
        )
        assertFalse(
            shouldSkipScheduledRotation(
                config = config,
                scheduledDueAt = dueAt,
                nowMs = attemptedAt + TimeUnit.HOURS.toMillis(1L),
            ),
        )
    }

    @Test
    fun `alarm trigger due time is skipped early and uses the missed due time when late`() {
        val attemptedAt = 1_000_000L
        val dueAt = attemptedAt + TimeUnit.HOURS.toMillis(1)
        val config = AutoRotateConfig(
            enabled = true,
            intervalHours = 1,
            lastRotationAttemptAt = attemptedAt,
        )

        assertEquals(
            dueAt,
            scheduledDueAtForAlarmTrigger(config, nowMs = dueAt + TimeUnit.SECONDS.toMillis(10)),
        )
        assertNull(scheduledDueAtForAlarmTrigger(config, nowMs = attemptedAt))
        assertEquals(
            0L,
            scheduledDueAtForAlarmTrigger(
                config.copy(lastRotationAttemptAt = 0L),
                nowMs = attemptedAt,
            ),
        )
    }

    @Test
    fun `scheduled rotation does not skip when due time or previous attempt is missing`() {
        val config = AutoRotateConfig(enabled = true, intervalHours = 1, lastRotationAttemptAt = 500L)

        assertFalse(shouldSkipScheduledRotation(config, scheduledDueAt = 0L, nowMs = 1_000L))
        assertFalse(
            shouldSkipScheduledRotation(
                config = config,
                scheduledDueAt = 1_000L,
                nowMs = 1_000L,
            ),
        )
    }
}
