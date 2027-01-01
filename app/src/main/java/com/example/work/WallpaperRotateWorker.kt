package com.example.work

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.ai.ImageGenerationResult
import com.example.ai.PromptEnhanceResult
import com.example.ai.WallpaperAiRepository
import com.example.data.AiProviderConfig
import com.example.data.AiProviderPreferencesRepository
import com.example.data.AppliedWallpaperEntity
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotatePreferencesRepository
import com.example.data.AutoRotateSource
import com.example.data.CuratedCatalog
import com.example.data.DAILY_FRESH_KEEP_LATEST
import com.example.data.DailyFreshPlan
import com.example.data.DailyFreshPromptPlanner
import com.example.data.PrismWallDatabase
import com.example.data.ScheduledRotationClaim
import com.example.data.WallpaperAspect
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperRepository
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import com.example.data.resolveAiRotationStyle
import com.example.data.scheduledRotationDueAtMillis
import com.example.data.toDomain
import com.example.data.toParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val TAG = "WallpaperRotateWorker"
private const val LEGACY_PERIODIC_WORK_NAME = "tinta_wallpaper_auto_rotate"
private const val LEGACY_DAY_NIGHT_WORK_NAME = "tinta_wallpaper_day_night_transition"
internal const val UNIQUE_ROTATION_WORK_NAME = "tinta_wallpaper_rotation_trigger"
internal const val KEY_SCHEDULED_DUE_AT = "scheduled_due_at"
private const val UNLOCK_COOLDOWN_MS = 15L * 60L * 1000L
private const val ALARM_EARLY_TOLERANCE_MS = 30_000L

private val rotationRunMutex = Mutex()

class WallpaperRotateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = AutoRotatePreferencesRepository(applicationContext)
        val config = prefsRepo.getConfig()
        if (!config.enabled) {
            WallpaperRotationAlarm.cancel(applicationContext)
            return Result.success()
        }

        val scheduledDueAt = inputData.getLong(KEY_SCHEDULED_DUE_AT, 0L)
            .takeIf { it > 0L }
            ?: 1L
        if (shouldSkipScheduledRotation(config, scheduledDueAt)) {
            WallpaperRotationScheduler.rescheduleAfterRun(applicationContext, prefsRepo)
            return Result.success()
        }

        var latestConfig = config
        val outcome = rotationRunMutex.withLock {
            latestConfig = prefsRepo.getConfig()
            when {
                !latestConfig.enabled -> ScheduledRotationOutcome.Skipped
                isRotationSlotAlreadyAttempted(latestConfig, scheduledDueAt) ->
                    ScheduledRotationOutcome.Skipped
                shouldSkipScheduledRotation(latestConfig, scheduledDueAt) ->
                    ScheduledRotationOutcome.Skipped
                else -> performScheduledWallpaperRotation(
                    context = applicationContext,
                    config = latestConfig,
                    prefsRepo = prefsRepo,
                    scheduledDueAt = scheduledDueAt,
                )
            }
        }

        WallpaperRotationScheduler.rescheduleAfterRun(applicationContext, prefsRepo)

        return when (outcome) {
            is ScheduledRotationOutcome.Rotated -> {
                Log.i(TAG, "Auto-rotated wallpaper to ${outcome.item.title}")
                Result.success()
            }
            ScheduledRotationOutcome.Skipped -> Result.success()
            is ScheduledRotationOutcome.Failed -> {
                Log.w(TAG, "Auto-rotate failed", outcome.error)
                if (latestConfig.dailyFreshEnabled) {
                    RotationNotificationHelper.notifyFailure(applicationContext, outcome.error.message)
                }
                Result.failure()
            }
        }
    }
}

private sealed interface ScheduledRotationOutcome {
    data class Rotated(val item: WallpaperItem) : ScheduledRotationOutcome
    data object Skipped : ScheduledRotationOutcome
    data class Failed(val error: Throwable) : ScheduledRotationOutcome
}

internal fun isRotationSlotAlreadyAttempted(
    config: AutoRotateConfig,
    scheduledDueAt: Long,
): Boolean = scheduledDueAt > 0L && config.lastRotationAttemptAt >= scheduledDueAt

internal fun shouldSkipScheduledRotation(
    config: AutoRotateConfig,
    scheduledDueAt: Long,
    nowMs: Long = System.currentTimeMillis(),
): Boolean {
    if (scheduledDueAt <= 0L || config.lastRotationAttemptAt < scheduledDueAt) return false
    val nextDueAt = scheduledRotationDueAtMillis(config, nowMs) ?: return false
    return nextDueAt > nowMs
}

internal fun scheduledDueAtForAlarmTrigger(
    config: AutoRotateConfig,
    storedDueAt: Long? = null,
    nowMs: Long = System.currentTimeMillis(),
): Long? {
    if (storedDueAt != null && storedDueAt > 0L) {
        return storedDueAt.takeIf { it <= nowMs + ALARM_EARLY_TOLERANCE_MS }
    }
    if (config.dayNightEnabled || config.lastRotationAttemptAt <= 0L) return null
    val dueAt = scheduledRotationDueAtMillis(config, nowMs) ?: return null
    return dueAt.takeIf { it <= nowMs + ALARM_EARLY_TOLERANCE_MS }
}

object WallpaperRotationScheduler {
    suspend fun reconcileSchedule(context: Context, config: AutoRotateConfig) {
        val appContext = context.applicationContext
        if (!config.enabled) {
            WallpaperRotationAlarm.cancel(appContext)
            return
        }
        if (!WallpaperRotationAlarm.hasStoredDueAt(appContext) && hasActiveRotationWork(appContext)) {
            return
        }
        WallpaperRotationAlarm.scheduleNext(appContext, config, resetStoredDueAt = false)
    }

    suspend fun syncSchedule(context: Context, config: AutoRotateConfig) {
        val appContext = context.applicationContext
        val workManager = WorkManager.getInstance(appContext)
        awaitOperation(workManager.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME))
        awaitOperation(workManager.cancelUniqueWork(LEGACY_DAY_NIGHT_WORK_NAME))
        awaitOperation(workManager.cancelUniqueWork(UNIQUE_ROTATION_WORK_NAME))

        if (!config.enabled) {
            WallpaperRotationAlarm.cancel(appContext)
            return
        }
        WallpaperRotationAlarm.scheduleNext(appContext, config)
    }

    suspend fun rescheduleAfterRun(
        context: Context,
        prefsRepo: AutoRotatePreferencesRepository,
    ) {
        val config = prefsRepo.getConfig()
        if (!config.enabled) {
            WallpaperRotationAlarm.cancel(context.applicationContext)
            return
        }
        WallpaperRotationAlarm.scheduleNext(context.applicationContext, config)
    }

    suspend fun handleAlarmTrigger(context: Context) {
        val appContext = context.applicationContext
        val prefsRepo = AutoRotatePreferencesRepository(appContext)
        val config = prefsRepo.getConfig()
        if (!config.enabled) {
            WallpaperRotationAlarm.cancel(appContext)
            return
        }

        val storedDueAt = WallpaperRotationAlarm.consumeStoredDueAt(appContext)
        val scheduledDueAt = scheduledDueAtForAlarmTrigger(config, storedDueAt)
        if (scheduledDueAt == null) {
            WallpaperRotationAlarm.scheduleNext(appContext, config)
            return
        }

        val requestBuilder = OneTimeWorkRequestBuilder<WallpaperRotateWorker>()
            .setInputData(workDataOf(KEY_SCHEDULED_DUE_AT to scheduledDueAt))
        if (config.dailyFreshEnabled) {
            requestBuilder.setConstraints(aiRotationConstraints(config))
        }
        val operation = WorkManager.getInstance(appContext).enqueueUniqueWork(
            UNIQUE_ROTATION_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            requestBuilder.build(),
        )
        awaitOperation(operation)
    }

    private suspend fun awaitOperation(operation: Operation) {
        withContext(Dispatchers.IO) { operation.result.get() }
    }

    private suspend fun hasActiveRotationWork(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWork(UNIQUE_ROTATION_WORK_NAME)
                .get()
                .any { !it.state.isFinished }
        }.getOrDefault(false)
    }

    private fun aiRotationConstraints(config: AutoRotateConfig): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(
                if (config.aiRotationWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED,
            )
            .setRequiresCharging(config.aiRotationRequireCharging)
            .setRequiresBatteryNotLow(config.aiRotationRequireBatteryNotLow)
            .build()

    suspend fun rotateNow(
        context: Context,
        configOverride: AutoRotateConfig? = null,
    ): kotlin.Result<WallpaperItem> {
        val appContext = context.applicationContext
        val prefsRepo = AutoRotatePreferencesRepository(appContext)
        val config = configOverride ?: prefsRepo.getConfig()
        val result = rotationRunMutex.withLock {
            performWallpaperRotation(
                context = appContext,
                config = config,
                prefsRepo = prefsRepo,
            )
        }
        rescheduleAfterRun(appContext, prefsRepo)
        return result
    }

    suspend fun skipAndRotateNow(context: Context): kotlin.Result<WallpaperItem> {
        val appContext = context.applicationContext
        val prefsRepo = AutoRotatePreferencesRepository(appContext)
        val currentConfig = prefsRepo.getConfig()
        if (!currentConfig.dailyFreshEnabled) {
            val currentId = currentConfig.lastRotatedWallpaperId
            if (!currentId.isNullOrBlank()) {
                prefsRepo.addSkippedWallpaper(currentId)
            }
        }
        val updatedConfig = prefsRepo.getConfig()
        val result = rotationRunMutex.withLock {
            performWallpaperRotation(
                context = appContext,
                config = updatedConfig,
                prefsRepo = prefsRepo,
            )
        }
        rescheduleAfterRun(appContext, prefsRepo)
        return result
    }

    suspend fun rotateOnUnlockIfDue(context: Context) {
        val appContext = context.applicationContext
        val prefsRepo = AutoRotatePreferencesRepository(appContext)
        val initialConfig = prefsRepo.getConfig()
        if (!initialConfig.enabled || !initialConfig.rotateOnUnlock) return
        val rotated = rotationRunMutex.withLock {
            val config = prefsRepo.getConfig()
            if (!config.enabled || !config.rotateOnUnlock) return@withLock false
            val elapsed = System.currentTimeMillis() - config.lastRotatedAt
            if (elapsed < UNLOCK_COOLDOWN_MS) return@withLock false
            performWallpaperRotation(
                context = appContext,
                config = config,
                prefsRepo = prefsRepo,
            )
            true
        }
        if (rotated) {
            rescheduleAfterRun(appContext, prefsRepo)
        }
    }
}

internal fun rotationIntervalHours(config: AutoRotateConfig): Long =
    config.intervalHours.toLong().coerceAtLeast(1L)

private suspend fun refineDailyFreshPrompt(
    aiRepo: WallpaperAiRepository,
    aiConfig: AiProviderConfig,
    plan: DailyFreshPlan,
): String {
    val fallback = plan.prompt
    if (!aiConfig.hasKeyFor(aiConfig.resolvedPromptProvider)) return fallback
    return runCatching {
        when (val result = aiRepo.enhancePrompt(aiConfig, draft = plan.prompt, style = plan.style)) {
            is PromptEnhanceResult.Success -> result.enhancedPrompt
                .trim()
                .takeIf { it.isNotEmpty() && it.length <= 700 }
                ?: fallback
            is PromptEnhanceResult.Error -> fallback
        }
    }.getOrDefault(fallback)
}

private fun activeWallpaperIds(
    entries: List<AppliedWallpaperEntity>,
    config: AutoRotateConfig,
    freshId: String,
): Set<String> {
    val homeTargets = setOf(
        WallpaperTarget.HOME.name,
        WallpaperTarget.BOTH.name,
        WallpaperTarget.PAIRED.name,
    )
    val lockTargets = setOf(
        WallpaperTarget.LOCK.name,
        WallpaperTarget.BOTH.name,
        WallpaperTarget.PAIRED.name,
    )
    return buildSet {
        add(freshId)
        config.lastRotatedWallpaperId?.takeIf { it.isNotBlank() }?.let(::add)
        entries.firstOrNull { it.target in homeTargets }?.wallpaperId?.let(::add)
        entries.firstOrNull { it.target in lockTargets }?.wallpaperId?.let(::add)
    }
}

private suspend fun resolvePool(
    source: AutoRotateSource,
    collectionId: String?,
    skippedIds: Set<String>,
    wallpaperDao: com.example.data.WallpaperDao,
    collectionDao: com.example.data.CollectionDao,
): List<WallpaperItem> {
    val rawPool: List<WallpaperItem> = when (source) {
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
            if (collectionId.isNullOrBlank()) {
                emptyList()
            } else {
                val ids = collectionDao.getWallpaperIdsInCollection(collectionId)
                val savedById = wallpaperDao.getAllSnapshot().associateBy { it.id }
                val curatedById = CuratedCatalog.starterWallpapers.associateBy { it.id }
                ids.mapNotNull { id -> savedById[id]?.toDomain() ?: curatedById[id] }
            }
        }
    }
    if (rawPool.isEmpty() || skippedIds.isEmpty()) return rawPool
    return rawPool.filterNot { it.id in skippedIds }.ifEmpty { rawPool }
}

private suspend fun performWallpaperRotation(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
): kotlin.Result<WallpaperItem> = executeWallpaperRotation(
    context = context,
    config = config,
    prefsRepo = prefsRepo,
)

private suspend fun performScheduledWallpaperRotation(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
    scheduledDueAt: Long,
): ScheduledRotationOutcome {
    return when (val claim = prefsRepo.claimScheduledRotation(scheduledDueAt)) {
        ScheduledRotationClaim.Claimed -> executeWallpaperRotation(
            context = context,
            config = config,
            prefsRepo = prefsRepo,
            onGeneratedSaved = { item ->
                prefsRepo.recordScheduledRotationGeneration(scheduledDueAt, item.id)
            },
        ).toScheduledOutcome()
        is ScheduledRotationClaim.Resume -> {
            val db = PrismWallDatabase.getInstance(context)
            val deviceHelper = WallpaperDeviceHelper(context)
            val saved = db.wallpaperDao().getById(claim.wallpaperId)?.toDomain()
            val result = if (saved == null) {
                kotlin.Result.failure(
                    IllegalStateException("Couldn't find the saved AI wallpaper for this rotation."),
                )
            } else {
                applyGeneratedAiRotationWallpaper(
                    context = context,
                    config = config,
                    prefsRepo = prefsRepo,
                    db = db,
                    deviceHelper = deviceHelper,
                    wallpaperRepo = wallpaperRepositoryFor(db, deviceHelper),
                    savedFresh = saved,
                )
            }
            recordRotationResult(prefsRepo, result)
            result.toScheduledOutcome()
        }
        ScheduledRotationClaim.AlreadyAttempted -> ScheduledRotationOutcome.Skipped
        ScheduledRotationClaim.AlreadyClaimed -> {
            val result = kotlin.Result.failure<WallpaperItem>(
                IllegalStateException("The previous rotation attempt was interrupted before it saved a wallpaper."),
            )
            recordRotationResult(prefsRepo, result)
            result.toScheduledOutcome()
        }
    }
}

private fun kotlin.Result<WallpaperItem>.toScheduledOutcome(): ScheduledRotationOutcome =
    fold(
        onSuccess = { ScheduledRotationOutcome.Rotated(it) },
        onFailure = { ScheduledRotationOutcome.Failed(it) },
    )

private suspend fun executeWallpaperRotation(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
    onGeneratedSaved: (suspend (WallpaperItem) -> Unit)? = null,
): kotlin.Result<WallpaperItem> {
    val result = performWallpaperRotationInternal(
        context = context,
        config = config,
        prefsRepo = prefsRepo,
        onGeneratedSaved = onGeneratedSaved,
    )
    recordRotationResult(prefsRepo, result)
    return result
}

private suspend fun recordRotationResult(
    prefsRepo: AutoRotatePreferencesRepository,
    result: kotlin.Result<WallpaperItem>,
) {
    runCatching {
        prefsRepo.recordRotationAttempt(
            success = result.isSuccess,
            message = result.fold(
                onSuccess = { it.title },
                onFailure = { it.message ?: "Rotation failed" },
            ),
        )
    }
}

private suspend fun performWallpaperRotationInternal(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
    onGeneratedSaved: (suspend (WallpaperItem) -> Unit)? = null,
): kotlin.Result<WallpaperItem> {
    val db = PrismWallDatabase.getInstance(context)
    val wallpaperDao = db.wallpaperDao()
    val appliedDao = db.appliedWallpaperDao()
    val collectionDao = db.collectionDao()
    val editConfigDao = db.editConfigDao()
    val deviceHelper = WallpaperDeviceHelper(context)

    if (config.dailyFreshEnabled) {
        return generateAiRotationWallpaper(
            context = context,
            config = config,
            prefsRepo = prefsRepo,
            db = db,
            deviceHelper = deviceHelper,
            onGeneratedSaved = onGeneratedSaved,
        )
    }

    // Separate Home & Lock screen pool rotation path
    if (config.separateScreenTargets && !config.dayNightEnabled) {
        val homePool = resolvePool(config.homeSource, config.homeCollectionId, config.skippedWallpaperIds, wallpaperDao, collectionDao)
        val lockPool = resolvePool(config.lockSource, config.lockCollectionId, config.skippedWallpaperIds, wallpaperDao, collectionDao)
        if (homePool.isEmpty() || lockPool.isEmpty()) {
            return kotlin.Result.failure(
                IllegalStateException("Add wallpapers to both your Home and Lock pools before rotating."),
            )
        }
        val homeChoice = homePool.filterNot { it.id == config.lastRotatedWallpaperId }.ifEmpty { homePool }.random()
        val lockChoice = lockPool.filterNot { it.id == homeChoice.id }.ifEmpty { lockPool }.random()
        val applyPair = deviceHelper.setPairedWallpapers(lockItem = lockChoice, homeItem = homeChoice)
        return applyPair.map {
            runCatching {
                val now = System.currentTimeMillis()
                appliedDao.insert(
                    AppliedWallpaperEntity(
                        wallpaperId = homeChoice.id,
                        target = com.example.data.WallpaperTarget.HOME.name,
                        appliedAt = now,
                        title = homeChoice.title,
                        prompt = homeChoice.prompt,
                        style = homeChoice.style,
                        aspectRatio = homeChoice.aspectRatio,
                        resolution = homeChoice.resolution,
                        localPath = homeChoice.localPath,
                        width = homeChoice.width,
                        height = homeChoice.height,
                        isUserGenerated = homeChoice.isUserGenerated,
                    ),
                )
                appliedDao.insert(
                    AppliedWallpaperEntity(
                        wallpaperId = lockChoice.id,
                        target = com.example.data.WallpaperTarget.LOCK.name,
                        appliedAt = now + 1,
                        title = lockChoice.title,
                        prompt = lockChoice.prompt,
                        style = lockChoice.style,
                        aspectRatio = lockChoice.aspectRatio,
                        resolution = lockChoice.resolution,
                        localPath = lockChoice.localPath,
                        width = lockChoice.width,
                        height = lockChoice.height,
                        isUserGenerated = lockChoice.isUserGenerated,
                    ),
                )
                prefsRepo.recordRotation(lockChoice)
                TintaWidgetProvider.refreshAllWidgets(context)
            }
            lockChoice
        }
    }

    val nowCal = Calendar.getInstance()
    val currentHour = nowCal.get(Calendar.HOUR_OF_DAY)
    val currentMin = nowCal.get(Calendar.MINUTE)
    val (activeSource, activeCollectionId) = config.activeSourceForHour(currentHour, currentMin)

    val pool = resolvePool(activeSource, activeCollectionId, config.skippedWallpaperIds, wallpaperDao, collectionDao)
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
            TintaWidgetProvider.refreshAllWidgets(context)
        }
        chosen
    }
}

private fun wallpaperRepositoryFor(
    db: PrismWallDatabase,
    deviceHelper: WallpaperDeviceHelper,
): WallpaperRepository = WallpaperRepository(
    dao = db.wallpaperDao(),
    appliedDao = db.appliedWallpaperDao(),
    collectionDao = db.collectionDao(),
    editConfigDao = db.editConfigDao(),
    promptRecipeDao = db.promptRecipeDao(),
    customEditorLookDao = db.customEditorLookDao(),
    deviceHelper = deviceHelper,
)

private suspend fun generateAiRotationWallpaper(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
    db: PrismWallDatabase,
    deviceHelper: WallpaperDeviceHelper,
    onGeneratedSaved: (suspend (WallpaperItem) -> Unit)? = null,
): kotlin.Result<WallpaperItem> {
    val wallpaperRepo = wallpaperRepositoryFor(db, deviceHelper)
    val aiRepo = WallpaperAiRepository()
    val aiConfig = AiProviderPreferencesRepository(context).getConfig()
    val plannerHistory = runCatching { prefsRepo.getDailyFreshHistory() }.getOrDefault(emptyList())
    val rotationStyle = resolveAiRotationStyle(config, plannerHistory)
    val plan = DailyFreshPromptPlanner.plan(
        style = rotationStyle,
        history = plannerHistory,
    )
    val promptToUse = refineDailyFreshPrompt(
        aiRepo = aiRepo,
        aiConfig = aiConfig,
        plan = plan,
    )
    val genResult = try {
        aiRepo.generateWallpaper(
            config = aiConfig,
            userPrompt = promptToUse,
            style = rotationStyle,
            aspect = WallpaperAspect.PORTRAIT_9_16,
            resolution = WallpaperResolution.RES_2K,
            negativePrompt = "text, watermarks, blurry details",
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return kotlin.Result.failure(e)
    }
    if (genResult is ImageGenerationResult.Error) {
        return kotlin.Result.failure(IllegalStateException(genResult.message))
    }
    val success = genResult as? ImageGenerationResult.Success
        ?: return kotlin.Result.failure(IllegalStateException("AI wallpaper generation failed."))
    val savedFresh = try {
        wallpaperRepo.saveGeneratedWallpaper(
            bitmap = success.bitmap,
            prompt = promptToUse,
            style = rotationStyle,
            aspect = WallpaperAspect.PORTRAIT_9_16,
            resolution = WallpaperResolution.RES_2K,
            isDailyFresh = true,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return kotlin.Result.failure(e)
    }
    runCatching {
        prefsRepo.recordDailyFreshPlan(plan.copy(prompt = promptToUse))
    }
    runCatching {
        onGeneratedSaved?.invoke(savedFresh)
    }
    return applyGeneratedAiRotationWallpaper(
        context = context,
        config = config,
        prefsRepo = prefsRepo,
        db = db,
        deviceHelper = deviceHelper,
        wallpaperRepo = wallpaperRepo,
        savedFresh = savedFresh,
    )
}

private suspend fun applyGeneratedAiRotationWallpaper(
    context: Context,
    config: AutoRotateConfig,
    prefsRepo: AutoRotatePreferencesRepository,
    db: PrismWallDatabase,
    deviceHelper: WallpaperDeviceHelper,
    wallpaperRepo: WallpaperRepository,
    savedFresh: WallpaperItem,
): kotlin.Result<WallpaperItem> {
    val appliedDao = db.appliedWallpaperDao()
    val applyFresh = deviceHelper.setDeviceWallpaper(savedFresh, config.target, WallpaperEditParams())
    if (applyFresh.isFailure) {
        return kotlin.Result.failure(
            applyFresh.exceptionOrNull() ?: IllegalStateException("Couldn't apply AI wallpaper."),
        )
    }
    runCatching {
        appliedDao.insert(
            AppliedWallpaperEntity(
                wallpaperId = savedFresh.id,
                target = config.target.name,
                appliedAt = System.currentTimeMillis(),
                title = savedFresh.title,
                prompt = savedFresh.prompt,
                style = savedFresh.style,
                aspectRatio = savedFresh.aspectRatio,
                resolution = savedFresh.resolution,
                localPath = savedFresh.localPath,
                width = savedFresh.width,
                height = savedFresh.height,
                isUserGenerated = true,
            ),
        )
        prefsRepo.recordRotation(savedFresh, generatedDailyFresh = true)
        if (config.dailyFreshAutoCleanEnabled) {
            val activeIds = activeWallpaperIds(
                entries = appliedDao.getAllSnapshot(),
                config = config,
                freshId = savedFresh.id,
            )
            wallpaperRepo.pruneDailyFreshWallpapers(
                keepLatest = DAILY_FRESH_KEEP_LATEST,
                protectedIds = activeIds,
            )
        }
        TintaWidgetProvider.refreshAllWidgets(context)
    }
    return kotlin.Result.success(savedFresh)
}
