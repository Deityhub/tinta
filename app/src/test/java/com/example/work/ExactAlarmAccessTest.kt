package com.example.work

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoRotateConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExactAlarmAccessTest {
    @Test
    fun `reports exact alarm access from alarm manager`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(canScheduleExactAlarms(context))

        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        assertTrue(canScheduleExactAlarms(context))
    }

    @Test
    fun `requests exact alarm permission only when rotation is enabled and access is missing`() {
        val enabled = AutoRotateConfig(enabled = true)
        val disabled = AutoRotateConfig(enabled = false)

        assertTrue(shouldRequestExactAlarmPermission(enabled, canScheduleExactAlarms = false))
        assertFalse(shouldRequestExactAlarmPermission(enabled, canScheduleExactAlarms = true))
        assertFalse(shouldRequestExactAlarmPermission(disabled, canScheduleExactAlarms = false))
        assertFalse(shouldRequestExactAlarmPermission(disabled, canScheduleExactAlarms = true))
    }

    @Test
    fun `open exact alarm settings launches package-specific alarm screen`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()

        assertTrue(openExactAlarmSettings(activity))

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, started.action)
        assertEquals("package:${activity.packageName}", started.data.toString())
    }
}
