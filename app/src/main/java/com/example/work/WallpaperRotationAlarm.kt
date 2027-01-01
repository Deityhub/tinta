package com.example.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import com.example.data.AutoRotateConfig
import com.example.data.scheduledRotationDueAtMillis

object WallpaperRotationAlarm {
    const val ACTION_ROTATE_WALLPAPER = "com.example.action.ROTATE_WALLPAPER_ALARM"
    private const val REQUEST_CODE = 4202
    private const val PREFS_NAME = "tinta_rotation_alarm"
    private const val KEY_SCHEDULED_DUE_AT = "scheduled_due_at"

    fun scheduleNext(
        context: Context,
        config: AutoRotateConfig,
        resetStoredDueAt: Boolean = true,
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent(appContext)
        alarmManager.cancel(pendingIntent)
        if (!config.enabled) {
            clearStoredDueAt(appContext)
            return
        }

        val nowMs = System.currentTimeMillis()
        val storedDueAt = if (resetStoredDueAt) null else readStoredDueAt(appContext)
        val dueAtMs = storedDueAt
            ?: scheduledRotationDueAtMillis(config, nowMs)
            ?: return
        storeDueAt(appContext, dueAtMs)
        val triggerAtMs = dueAtMs.coerceAtLeast(nowMs)
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        if (canScheduleExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent,
                )
                return
            } catch (_: SecurityException) {
                // Fall through to an inexact alarm when exact-alarm access is revoked mid-flight.
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            pendingIntent,
        )
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(appContext))
        clearStoredDueAt(appContext)
    }

    internal fun hasStoredDueAt(context: Context): Boolean = readStoredDueAt(context) != null

    internal fun consumeStoredDueAt(context: Context): Long? {
        val appContext = context.applicationContext
        val dueAt = readStoredDueAt(appContext) ?: return null
        clearStoredDueAt(appContext)
        return dueAt
    }

    private fun readStoredDueAt(context: Context): Long? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_SCHEDULED_DUE_AT, 0L)
            .takeIf { it > 0L }

    private fun storeDueAt(context: Context, dueAtMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putLong(KEY_SCHEDULED_DUE_AT, dueAtMs)
        }
    }

    private fun clearStoredDueAt(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            remove(KEY_SCHEDULED_DUE_AT)
        }
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            alarmIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmIntent(context: Context): Intent =
        Intent(context, WallpaperRotationAlarmReceiver::class.java).apply {
            action = ACTION_ROTATE_WALLPAPER
        }
}
