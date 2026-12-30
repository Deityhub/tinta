package com.example.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WallpaperRotationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WallpaperRotationAlarm.ACTION_ROTATE_WALLPAPER) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                WallpaperRotationScheduler.handleAlarmTrigger(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
