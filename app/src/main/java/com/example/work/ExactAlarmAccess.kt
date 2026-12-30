package com.example.work

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.example.data.AutoRotateConfig

fun canScheduleExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
}

fun shouldRequestExactAlarmPermission(
    config: AutoRotateConfig,
    canScheduleExactAlarms: Boolean,
): Boolean = config.enabled && !canScheduleExactAlarms

fun openExactAlarmSettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    return try {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = "package:${context.packageName}".toUri()
            },
        )
        true
    } catch (_: Exception) {
        // Some devices do not expose an exact-alarm settings screen.
        false
    }
}
