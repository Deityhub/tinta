package com.example.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppliedWallpaperEntity
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotatePreferencesRepository
import com.example.data.AutoRotateSource
import com.example.data.CuratedCatalog
import com.example.data.PrismWallDatabase
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperStyle
import com.example.data.toDomain
import com.example.data.toParams
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val TAG = "WallpaperRotateWorker"
private const val UNIQUE_WORK_NAME = "kromell_wallpaper_auto_rotate"

class WallpaperRotateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = AutoRotatePreferencesRepository(applicationContext)
        val config = prefsRepo.getConfig()
        if (!config.enabled) {
            return Result.success()
        }

        val outcome = performWallpaperRotation(applicationContext, config, prefsRepo)
        return outcome.fold(
            onSuccess = {
                Log.i(TAG, "Auto-rotated wallpaper to ${it.title}")
                Result.success()
            },
            onFailure = { err ->
                Log.w(TAG, "Auto-rotate failed", err)
                Result.failure()
            },
        )
    }
}

object WallpaperRotationScheduler {
    fun syncSchedule(context: Context, config: AutoRotateConfig) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!config.enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val interval = config.intervalHours.toLong().coerceAtLeast(1L)
        val request = PeriodicWorkRequestBuilder<WallpaperRotateWorker>(
            interval,
            TimeUnit.HOURS,
        ).build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    suspend fun rotateNow(
        context: Context,
        configOverride: AutoRotateConfig? = null,
    ): kotlin.Result<WallpaperItem> {
        val prefsRepo = AutoRotatePreferencesRepository(context.applicationContext)
        val config = configOverride ?: prefsRepo.getConfig()
        return performWallpaperRotation(context.applicationContext, config, prefsRepo)
    }
}

private suspend fun performWallpaperRotation(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
): kotlin.Result<WallpaperItem> {
    val db = PrismWallDatabase.getInstance(context)
    val wallpaperDao = db.wallpaperDao()
    val appliedDao = db.appliedWallpaperDao()
    val collectionDao = db.collectionDao()
    val editConfigDao = db.editConfigDao()
    val deviceHelper = WallpaperDeviceHelper(context)

    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val (activeSource, activeCollectionId) = config.activeSourceForHour(currentHour)

    val pool: List<WallpaperItem> = when (activeSource) {
        AutoRotateSource.FAVORITES -> wallpaperDao.observeFavorites().first().map { it.toDomain() }
        AutoRotateSource.CREATIONS -> wallpaperDao.observeGenerated().first().map { it.toDomain() }
        AutoRotateSource.CURATED -> CuratedCatalog.starterWallpapers
        AutoRotateSource.OLED_DARK -> {
            val savedOled = wallpaperDao.getAllSnapshot()
                .filter { it.style == WallpaperStyle.OLED_DARK.displayName }
                .map { it.toDomain() }
            val curatedOled = CuratedCatalog.starterWallpapers
                .filter { it.style == WallpaperStyle.OLED_DARK.displayName }
            (savedOled + curatedOled).distinctBy { it.id }
        }
        AutoRotateSource.COLLECTION -> {
            if (activeCollectionId.isNullOrBlank()) {
                emptyList()
            } else {
                val ids = collectionDao.getWallpaperIdsInCollection(activeCollectionId)
                val savedById = wallpaperDao.getAllSnapshot().associateBy { it.id }
                val curatedById = CuratedCatalog.starterWallpapers.associateBy { it.id }
                ids.mapNotNull { id -> savedById[id]?.toDomain() ?: curatedById[id] }
            }
        }
    }

    if (pool.isEmpty()) {
        return kotlin.Result.failure(
            IllegalStateException("No wallpapers found in ${activeSource.label} to rotate."),
        )
    }

    val candidates = if (pool.size > 1 && config.lastRotatedWallpaperId != null) {
        pool.filterNot { it.id == config.lastRotatedWallpaperId }.ifEmpty { pool }
    } else {
        pool
    }

    val chosen = candidates.random()
    val savedEditParams = editConfigDao.getById(chosen.id)?.toParams() ?: WallpaperEditParams()
    val applyResult = deviceHelper.setDeviceWallpaper(chosen, config.target, savedEditParams)
    return applyResult.map {
        runCatching {
            appliedDao.insert(
                AppliedWallpaperEntity(
                    wallpaperId = chosen.id,
                    target = config.target.name,
                    appliedAt = System.currentTimeMillis(),
                    title = chosen.title,
                    prompt = chosen.prompt,
                    style = chosen.style,
                    aspectRatio = chosen.aspectRatio,
                    resolution = chosen.resolution,
                    localPath = chosen.localPath,
                    width = chosen.width,
                    height = chosen.height,
                    isUserGenerated = chosen.isUserGenerated,
                ),
            )
            prefsRepo.recordRotation(chosen)
            KromellWidgetProvider.refreshAllWidgets(context)
        }
        chosen
    }
}
