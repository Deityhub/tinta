package com.example.work

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoRotateConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WallpaperRotationAlarmTest {
    @Test
    fun `enabled rotation schedules an allow-while-idle alarm for the next due time`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val nowMs = System.currentTimeMillis()
        val lastAttemptMs = nowMs - TimeUnit.HOURS.toMillis(5L)
        val config = AutoRotateConfig(
            enabled = true,
            intervalHours = 6,
            lastRotationAttemptAt = lastAttemptMs,
        )

        WallpaperRotationAlarm.scheduleNext(context, config)

        val scheduled = shadowOf(alarmManager).scheduledAlarms.single()
        assertEquals(lastAttemptMs + TimeUnit.HOURS.toMillis(6L), scheduled.triggerAtMs)
        assertTrue(scheduled.isAllowWhileIdle)
    }

    @Test
    fun `reconcile preserves the stored first-run due time`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val config = AutoRotateConfig(
            enabled = true,
            intervalHours = 1,
            lastRotationAttemptAt = 0L,
        )

        WallpaperRotationAlarm.scheduleNext(context, config)
        val firstRunTrigger = shadowOf(alarmManager).peekNextScheduledAlarm()!!.triggerAtMs
        Thread.sleep(25L)
        WallpaperRotationAlarm.scheduleNext(context, config, resetStoredDueAt = false)

        val reconciledTrigger = shadowOf(alarmManager).peekNextScheduledAlarm()!!.triggerAtMs
        assertEquals(firstRunTrigger, reconciledTrigger)
    }

    @Test
    fun `disabled rotation cancels the pending alarm`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val nowMs = System.currentTimeMillis()
        val enabled = AutoRotateConfig(
            enabled = true,
            intervalHours = 1,
            lastRotationAttemptAt = nowMs,
        )
        WallpaperRotationAlarm.scheduleNext(context, enabled)

        WallpaperRotationAlarm.scheduleNext(context, enabled.copy(enabled = false))

        assertNull(shadowOf(alarmManager).peekNextScheduledAlarm())
    }
}
