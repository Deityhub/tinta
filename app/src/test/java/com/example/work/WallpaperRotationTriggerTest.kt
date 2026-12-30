package com.example.work

import android.app.AlarmManager
import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotatePreferencesRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WallpaperRotationTriggerTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager
    private lateinit var prefsRepo: AutoRotatePreferencesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val configuration = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setTaskExecutor(SynchronousExecutor())
            .setMinimumLoggingLevel(Log.DEBUG)
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
        workManager = WorkManager.getInstance(context)
        prefsRepo = AutoRotatePreferencesRepository(context)
    }

    @Test
    fun `alarm trigger enqueues constrained AI rotation work with due time`() = runBlocking {
        val attemptedAt = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(2)
        prefsRepo.saveConfig(
            AutoRotateConfig(
                enabled = true,
                intervalHours = 1,
                dailyFreshEnabled = true,
                aiRotationWifiOnly = true,
                aiRotationRequireCharging = true,
                aiRotationRequireBatteryNotLow = true,
            ),
        )
        prefsRepo.recordRotationAttempt(success = false, message = "failed", attemptedAt = attemptedAt)

        WallpaperRotationScheduler.handleAlarmTrigger(context)

        val workInfo = workManager
            .getWorkInfosForUniqueWork(UNIQUE_ROTATION_WORK_NAME)
            .get()
            .single()
        assertEquals(WorkInfo.State.ENQUEUED, workInfo.state)
        assertEquals(WallpaperRotateWorker::class.java.name, workInfo.workerClassName)
        assertEquals(NetworkType.UNMETERED, workInfo.constraints.requiredNetworkType)
        assertTrue(workInfo.constraints.requiresCharging())
        assertTrue(workInfo.constraints.requiresBatteryNotLow())
    }

    @Test
    fun `alarm trigger reschedules instead of enqueuing work when rotation is not due`() = runBlocking {
        val attemptedAt = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(5)
        prefsRepo.saveConfig(
            AutoRotateConfig(
                enabled = true,
                intervalHours = 1,
            ),
        )
        prefsRepo.recordRotationAttempt(success = true, message = "done", attemptedAt = attemptedAt)

        WallpaperRotationScheduler.handleAlarmTrigger(context)

        val workInfos = workManager
            .getWorkInfosForUniqueWork(UNIQUE_ROTATION_WORK_NAME)
            .get()
        assertTrue(workInfos.isEmpty())
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        assertEquals(
            attemptedAt + TimeUnit.HOURS.toMillis(1),
            shadowOf(alarmManager).peekNextScheduledAlarm()!!.triggerAtMs,
        )
    }

    @Test
    fun `reschedule after success and failure arms the next interval from the latest attempt`() = runBlocking {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intervalMs = TimeUnit.HOURS.toMillis(2)
        prefsRepo.saveConfig(AutoRotateConfig(enabled = true, intervalHours = 2))
        val baseAttemptAt = System.currentTimeMillis()

        listOf(false to 0L, true to 1_000L).forEach { (success, offset) ->
            val attemptedAt = baseAttemptAt + offset
            prefsRepo.recordRotationAttempt(
                success = success,
                message = if (success) "succeeded" else "failed",
                attemptedAt = attemptedAt,
            )

            WallpaperRotationScheduler.rescheduleAfterRun(context, prefsRepo)

            assertEquals(
                attemptedAt + intervalMs,
                shadowOf(alarmManager).peekNextScheduledAlarm()!!.triggerAtMs,
            )
        }
    }
}
