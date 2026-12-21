package com.example.work

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.PrismWallDatabase
import com.example.data.WallpaperDeviceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class KromellWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { widgetId ->
                    updateWidget(context, appWidgetManager, widgetId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_SHUFFLE_WALLPAPER -> {
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        WallpaperRotationScheduler.rotateNow(context)
                        refreshAllWidgets(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_SKIP_WALLPAPER -> {
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        WallpaperRotationScheduler.skipAndRotateNow(context)
                        refreshAllWidgets(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_SHUFFLE_WALLPAPER = "com.example.action.WIDGET_SHUFFLE_WALLPAPER"
        const val ACTION_SKIP_WALLPAPER = "com.example.action.WIDGET_SKIP_WALLPAPER"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, KromellWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                ids.forEach { widgetId ->
                    updateWidget(context, manager, widgetId)
                }
            }
        }

        private suspend fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_kromell)

            // Open app intent on card tap
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            // Shuffle broadcast intent on Next button tap
            val shuffleIntent = Intent(context, KromellWidgetProvider::class.java).apply {
                action = ACTION_SHUFFLE_WALLPAPER
            }
            val shufflePending = PendingIntent.getBroadcast(
                context,
                1,
                shuffleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_shuffle_button, shufflePending)

            // Skip broadcast intent on Skip button tap
            val skipIntent = Intent(context, KromellWidgetProvider::class.java).apply {
                action = ACTION_SKIP_WALLPAPER
            }
            val skipPending = PendingIntent.getBroadcast(
                context,
                2,
                skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_skip_button, skipPending)

            // Load latest applied title and thumbnail
            val db = PrismWallDatabase.getInstance(context)
            val latest = runCatching { db.appliedWallpaperDao().observeHistory().first().firstOrNull() }.getOrNull()
            views.setTextViewText(R.id.widget_title, latest?.title ?: "Tap Next to shuffle")

            val helper = WallpaperDeviceHelper(context)
            val previewFile = helper.widgetPreviewFile
            if (previewFile.exists()) {
                val bmp = runCatching { BitmapFactory.decodeFile(previewFile.absolutePath) }.getOrNull()
                if (bmp != null) {
                    views.setImageViewBitmap(R.id.widget_image, bmp)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
