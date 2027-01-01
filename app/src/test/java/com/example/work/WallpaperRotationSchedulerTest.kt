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
        assertNull(
            scheduledDueAtForAlarmTrigger(
                config.copy(lastRotationAttemptAt = 0L),
                nowMs = attemptedAt,
            ),
        )
    }

    @Test
    fun `alarm trigger uses the stored due time for first run and day-night schedules`() {
        val storedDueAt = 5_000_000L
        val firstRunConfig = AutoRotateConfig(enabled = true, intervalHours = 1)
        val dayNightConfig = AutoRotateConfig(
            enabled = true,
            dayNightEnabled = true,
            lastRotationAttemptAt = 1_000L,
        )

        assertEquals(
            storedDueAt,
            scheduledDueAtForAlarmTrigger(
                firstRunConfig,
                storedDueAt = storedDueAt,
                nowMs = storedDueAt + TimeUnit.SECONDS.toMillis(5),
            ),
        )
        assertEquals(
            storedDueAt,
            scheduledDueAtForAlarmTrigger(
                dayNightConfig,
                storedDueAt = storedDueAt,
                nowMs = storedDueAt - TimeUnit.SECONDS.toMillis(5),
            ),
        )
        assertNull(
            scheduledDueAtForAlarmTrigger(
                firstRunConfig,
                storedDueAt = storedDueAt,
                nowMs = storedDueAt - TimeUnit.MINUTES.toMillis(5),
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

    @Test
    fun `rotation slot counts as attempted once the attempt timestamp reaches its due time`() {
        val config = AutoRotateConfig(enabled = true, intervalHours = 1, lastRotationAttemptAt = 2_000L)

        assertTrue(isRotationSlotAlreadyAttempted(config, scheduledDueAt = 1_000L))
        assertTrue(isRotationSlotAlreadyAttempted(config, scheduledDueAt = 2_000L))
        assertFalse(isRotationSlotAlreadyAttempted(config, scheduledDueAt = 2_001L))
        assertFalse(isRotationSlotAlreadyAttempted(config, scheduledDueAt = 0L))
    }
}
