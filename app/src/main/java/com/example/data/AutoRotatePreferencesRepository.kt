package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private val Context.autoRotateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tinta_autorotate_prefs",
)

enum class AutoRotateSource(val label: String) {
    FAVORITES("Favorites"),
    CREATIONS("Creations"),
    CURATED("Curated"),
    COLLECTION("Collection"),
    OLED_DARK("OLED Dark"),
}

data class AutoRotateConfig(
    val enabled: Boolean = false,
    val intervalHours: Int = 6,
    val source: AutoRotateSource = AutoRotateSource.CURATED,
    val collectionId: String? = null,
    val target: WallpaperTarget = WallpaperTarget.BOTH,
    val dayNightEnabled: Boolean = false,
    val useSolarSchedule: Boolean = false,
    val solarBand: SolarLatitudeBand = SolarLatitudeBand.TEMPERATE_NORTH,
    val dayStartHour: Int = 7,
    val nightStartHour: Int = 19,
    val daySource: AutoRotateSource = AutoRotateSource.CURATED,
    val dayCollectionId: String? = null,
    val nightSource: AutoRotateSource = AutoRotateSource.OLED_DARK,
    val nightCollectionId: String? = null,
    val separateScreenTargets: Boolean = false,
    val homeSource: AutoRotateSource = AutoRotateSource.CURATED,
    val homeCollectionId: String? = null,
    val lockSource: AutoRotateSource = AutoRotateSource.OLED_DARK,
    val lockCollectionId: String? = null,
    val rotateOnUnlock: Boolean = false,
    val skippedWallpaperIds: Set<String> = emptySet(),
    val dailyFreshEnabled: Boolean = false,
    val dailyFreshStyle: WallpaperStyle = WallpaperStyle.ABSTRACT_3D,
    val dailyFreshAutoCleanEnabled: Boolean = true,
    val dailyFreshLastGeneratedAt: Long = 0L,
    val aiRotationWifiOnly: Boolean = true,
    val aiRotationRequireCharging: Boolean = true,
    val aiRotationRequireBatteryNotLow: Boolean = true,
    val aiRotationStylePlaylistEnabled: Boolean = false,
    val aiRotationStylePlaylist: List<WallpaperStyle> = listOf(WallpaperStyle.ABSTRACT_3D),
    val lastRotationAttemptAt: Long = 0L,
    val lastRotationSucceeded: Boolean? = null,
    val lastRotationMessage: String? = null,
    val lastRotatedAt: Long = 0L,
    val lastRotatedTitle: String? = null,
    val lastRotatedWallpaperId: String? = null,
) {
    fun effectiveDayNightMinutes(
        dayOfYear: Int = Calendar.getInstance().get(Calendar.DAY_OF_YEAR),
    ): Pair<Int, Int> {
        return if (useSolarSchedule) {
            val solar = SolarScheduleHelper.computeSolarTimes(solarBand, dayOfYear)
            solar.sunriseTotalMinutes to solar.sunsetTotalMinutes
        } else {
            (dayStartHour.coerceIn(0, 23) * 60) to (nightStartHour.coerceIn(0, 23) * 60)
        }
    }

    fun isDaytime(hourOfDay: Int, minuteOfHour: Int = 0): Boolean {
        val (dayStartMins, nightStartMins) = effectiveDayNightMinutes()
        val nowMins = hourOfDay * 60 + minuteOfHour
        return if (dayStartMins < nightStartMins) {
            nowMins in dayStartMins until nightStartMins
        } else {
            nowMins >= dayStartMins || nowMins < nightStartMins
        }
    }

    fun activeSourceForHour(hourOfDay: Int, minuteOfHour: Int = 0): Pair<AutoRotateSource, String?> =
        if (!dayNightEnabled) {
            source to collectionId
        } else if (isDaytime(hourOfDay, minuteOfHour)) {
            daySource to dayCollectionId
        } else {
            nightSource to nightCollectionId
        }
}

sealed interface ScheduledRotationClaim {
    data object Claimed : ScheduledRotationClaim
    data class Resume(val wallpaperId: String) : ScheduledRotationClaim
    data object AlreadyAttempted : ScheduledRotationClaim
    data object AlreadyClaimed : ScheduledRotationClaim
}

class AutoRotatePreferencesRepository(private val context: Context) {
    private val enabledKey = booleanPreferencesKey("enabled")
    private val intervalHoursKey = intPreferencesKey("interval_hours")
    private val sourceKey = stringPreferencesKey("source")
    private val collectionIdKey = stringPreferencesKey("collection_id")
    private val targetKey = stringPreferencesKey("target")
    private val dayNightEnabledKey = booleanPreferencesKey("day_night_enabled")
    private val useSolarScheduleKey = booleanPreferencesKey("use_solar_schedule")
    private val solarBandKey = stringPreferencesKey("solar_band")
    private val dayStartHourKey = intPreferencesKey("day_start_hour")
    private val nightStartHourKey = intPreferencesKey("night_start_hour")
    private val daySourceKey = stringPreferencesKey("day_source")
    private val dayCollectionIdKey = stringPreferencesKey("day_collection_id")
    private val nightSourceKey = stringPreferencesKey("night_source")
    private val nightCollectionIdKey = stringPreferencesKey("night_collection_id")
    private val separateScreenTargetsKey = booleanPreferencesKey("separate_screen_targets")
    private val homeSourceKey = stringPreferencesKey("home_source")
    private val homeCollectionIdKey = stringPreferencesKey("home_collection_id")
    private val lockSourceKey = stringPreferencesKey("lock_source")
    private val lockCollectionIdKey = stringPreferencesKey("lock_collection_id")
    private val rotateOnUnlockKey = booleanPreferencesKey("rotate_on_unlock")
    private val skippedIdsKey = stringSetPreferencesKey("skipped_wallpaper_ids")
    private val dailyFreshEnabledKey = booleanPreferencesKey("daily_fresh_enabled")
    private val legacyDailyFreshPromptKey = stringPreferencesKey("daily_fresh_prompt")
    private val dailyFreshStyleKey = stringPreferencesKey("daily_fresh_style")
    private val dailyFreshWifiChargingKey = booleanPreferencesKey("daily_fresh_wifi_charging")
    private val dailyFreshAutoCleanKey = booleanPreferencesKey("daily_fresh_auto_clean")
    private val dailyFreshLastGenAtKey = longPreferencesKey("daily_fresh_last_gen_at")
    private val dailyFreshHistoryKey = stringPreferencesKey("daily_fresh_history")
    private val aiRotationWifiOnlyKey = booleanPreferencesKey("ai_rotation_wifi_only")
    private val aiRotationRequireChargingKey = booleanPreferencesKey("ai_rotation_require_charging")
    private val aiRotationRequireBatteryNotLowKey = booleanPreferencesKey("ai_rotation_require_battery_not_low")
    private val aiRotationStylePlaylistEnabledKey = booleanPreferencesKey("ai_rotation_style_playlist_enabled")
    private val aiRotationStylePlaylistKey = stringPreferencesKey("ai_rotation_style_playlist")
    private val lastRotationAttemptAtKey = longPreferencesKey("last_rotation_attempt_at")
    private val rotationClaimedDueAtKey = longPreferencesKey("rotation_claimed_due_at")
    private val rotationGeneratedWallpaperIdKey = stringPreferencesKey("rotation_generated_wallpaper_id")
    private val lastRotationSucceededKey = booleanPreferencesKey("last_rotation_succeeded")
    private val lastRotationMessageKey = stringPreferencesKey("last_rotation_message")
    private val lastRotatedAtKey = longPreferencesKey("last_rotated_at")
    private val lastRotatedTitleKey = stringPreferencesKey("last_rotated_title")
    private val lastRotatedWallpaperIdKey = stringPreferencesKey("last_rotated_wallpaper_id")

    val configFlow: Flow<AutoRotateConfig> = context.autoRotateDataStore.data.map { prefs ->
        fun parseSource(key: Preferences.Key<String>, default: AutoRotateSource): AutoRotateSource =
            runCatching { AutoRotateSource.valueOf(prefs[key] ?: default.name) }.getOrDefault(default)

        val target = runCatching {
            WallpaperTarget.valueOf(prefs[targetKey] ?: WallpaperTarget.BOTH.name)
        }.getOrDefault(WallpaperTarget.BOTH)

        val dailyStyle = runCatching {
            WallpaperStyle.valueOf(prefs[dailyFreshStyleKey] ?: WallpaperStyle.ABSTRACT_3D.name)
        }.getOrDefault(WallpaperStyle.ABSTRACT_3D)

        val solarBand = runCatching {
            SolarLatitudeBand.valueOf(prefs[solarBandKey] ?: SolarLatitudeBand.TEMPERATE_NORTH.name)
        }.getOrDefault(SolarLatitudeBand.TEMPERATE_NORTH)

        val legacyWifiCharging = prefs[dailyFreshWifiChargingKey]
        val aiStylePlaylist = parseAiStylePlaylist(prefs[aiRotationStylePlaylistKey])
            .ifEmpty { listOf(dailyStyle) }

        AutoRotateConfig(
            enabled = prefs[enabledKey] ?: false,
            intervalHours = (prefs[intervalHoursKey] ?: 6).coerceIn(1, 24),
            source = parseSource(sourceKey, AutoRotateSource.CURATED),
            collectionId = prefs[collectionIdKey]?.takeIf { it.isNotBlank() },
            target = target,
            dayNightEnabled = prefs[dayNightEnabledKey] ?: false,
            useSolarSchedule = prefs[useSolarScheduleKey] ?: false,
            solarBand = solarBand,
            dayStartHour = (prefs[dayStartHourKey] ?: 7).coerceIn(0, 23),
            nightStartHour = (prefs[nightStartHourKey] ?: 19).coerceIn(0, 23),
            daySource = parseSource(daySourceKey, AutoRotateSource.CURATED),
            dayCollectionId = prefs[dayCollectionIdKey]?.takeIf { it.isNotBlank() },
            nightSource = parseSource(nightSourceKey, AutoRotateSource.OLED_DARK),
            nightCollectionId = prefs[nightCollectionIdKey]?.takeIf { it.isNotBlank() },
            separateScreenTargets = prefs[separateScreenTargetsKey] ?: false,
            homeSource = parseSource(homeSourceKey, AutoRotateSource.CURATED),
            homeCollectionId = prefs[homeCollectionIdKey]?.takeIf { it.isNotBlank() },
            lockSource = parseSource(lockSourceKey, AutoRotateSource.OLED_DARK),
            lockCollectionId = prefs[lockCollectionIdKey]?.takeIf { it.isNotBlank() },
            rotateOnUnlock = prefs[rotateOnUnlockKey] ?: false,
            skippedWallpaperIds = prefs[skippedIdsKey].orEmpty(),
            dailyFreshEnabled = prefs[dailyFreshEnabledKey] ?: false,
            dailyFreshStyle = dailyStyle,
            dailyFreshAutoCleanEnabled = prefs[dailyFreshAutoCleanKey] ?: true,
            dailyFreshLastGeneratedAt = prefs[dailyFreshLastGenAtKey] ?: 0L,
            aiRotationWifiOnly = prefs[aiRotationWifiOnlyKey] ?: legacyWifiCharging ?: true,
            aiRotationRequireCharging = prefs[aiRotationRequireChargingKey] ?: legacyWifiCharging ?: true,
            aiRotationRequireBatteryNotLow = prefs[aiRotationRequireBatteryNotLowKey] ?: true,
            aiRotationStylePlaylistEnabled = prefs[aiRotationStylePlaylistEnabledKey] ?: false,
            aiRotationStylePlaylist = aiStylePlaylist,
            lastRotationAttemptAt = prefs[lastRotationAttemptAtKey] ?: 0L,
            lastRotationSucceeded = prefs[lastRotationSucceededKey],
            lastRotationMessage = prefs[lastRotationMessageKey]?.takeIf { it.isNotBlank() },
            lastRotatedAt = prefs[lastRotatedAtKey] ?: 0L,
            lastRotatedTitle = prefs[lastRotatedTitleKey]?.takeIf { it.isNotBlank() },
            lastRotatedWallpaperId = prefs[lastRotatedWallpaperIdKey]?.takeIf { it.isNotBlank() },
        )
    }

    suspend fun getConfig(): AutoRotateConfig = configFlow.first()

    suspend fun saveConfig(config: AutoRotateConfig) {
        context.autoRotateDataStore.edit { prefs ->
            prefs[enabledKey] = config.enabled
            prefs[intervalHoursKey] = config.intervalHours.coerceIn(1, 24)
            prefs[sourceKey] = config.source.name
            if (config.collectionId.isNullOrBlank()) prefs.remove(collectionIdKey) else prefs[collectionIdKey] = config.collectionId
            prefs[targetKey] = config.target.name
            prefs[dayNightEnabledKey] = config.dayNightEnabled
            prefs[useSolarScheduleKey] = config.useSolarSchedule
            prefs[solarBandKey] = config.solarBand.name
            prefs[dayStartHourKey] = config.dayStartHour.coerceIn(0, 23)
            prefs[nightStartHourKey] = config.nightStartHour.coerceIn(0, 23)
            prefs[daySourceKey] = config.daySource.name
            if (config.dayCollectionId.isNullOrBlank()) prefs.remove(dayCollectionIdKey) else prefs[dayCollectionIdKey] = config.dayCollectionId
            prefs[nightSourceKey] = config.nightSource.name
            if (config.nightCollectionId.isNullOrBlank()) prefs.remove(nightCollectionIdKey) else prefs[nightCollectionIdKey] = config.nightCollectionId
            prefs[separateScreenTargetsKey] = config.separateScreenTargets
            prefs[homeSourceKey] = config.homeSource.name
            if (config.homeCollectionId.isNullOrBlank()) prefs.remove(homeCollectionIdKey) else prefs[homeCollectionIdKey] = config.homeCollectionId
            prefs[lockSourceKey] = config.lockSource.name
            if (config.lockCollectionId.isNullOrBlank()) prefs.remove(lockCollectionIdKey) else prefs[lockCollectionIdKey] = config.lockCollectionId
            prefs[rotateOnUnlockKey] = config.rotateOnUnlock
            prefs[skippedIdsKey] = config.skippedWallpaperIds
            prefs[dailyFreshEnabledKey] = config.dailyFreshEnabled
            prefs.remove(legacyDailyFreshPromptKey)
            prefs[dailyFreshStyleKey] = config.dailyFreshStyle.name
            prefs.remove(dailyFreshWifiChargingKey)
            prefs[aiRotationWifiOnlyKey] = config.aiRotationWifiOnly
            prefs[aiRotationRequireChargingKey] = config.aiRotationRequireCharging
            prefs[aiRotationRequireBatteryNotLowKey] = config.aiRotationRequireBatteryNotLow
            prefs[aiRotationStylePlaylistEnabledKey] = config.aiRotationStylePlaylistEnabled
            prefs[aiRotationStylePlaylistKey] = config.aiRotationStylePlaylist
                .filter { it != WallpaperStyle.ALL }
                .distinct()
                .sortedBy { it.ordinal }
                .joinToString(",") { it.name }
            prefs[dailyFreshAutoCleanKey] = config.dailyFreshAutoCleanEnabled
        }
    }

    private fun parseAiStylePlaylist(raw: String?): List<WallpaperStyle> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',')
            .mapNotNull { token ->
                runCatching { WallpaperStyle.valueOf(token.trim()) }.getOrNull()
            }
            .filter { it != WallpaperStyle.ALL }
            .distinct()
            .sortedBy { it.ordinal }
    }

    suspend fun addSkippedWallpaper(wallpaperId: String) {
        if (wallpaperId.isBlank()) return
        context.autoRotateDataStore.edit { prefs ->
            val current = prefs[skippedIdsKey].orEmpty()
            prefs[skippedIdsKey] = (current + wallpaperId).take(200).toSet()
        }
    }

    suspend fun clearSkippedWallpapers() {
        context.autoRotateDataStore.edit { prefs ->
            prefs.remove(skippedIdsKey)
        }
    }

    suspend fun getDailyFreshHistory(): List<DailyFreshPlan> {
        val prefs = context.autoRotateDataStore.data.first()
        return parseDailyFreshHistory(prefs[dailyFreshHistoryKey])
    }

    suspend fun recordDailyFreshPlan(plan: DailyFreshPlan, generatedAt: Long = System.currentTimeMillis()) {
        context.autoRotateDataStore.edit { prefs ->
            val current = parseDailyFreshHistory(prefs[dailyFreshHistoryKey])
            val recorded = plan.copy(generatedAt = generatedAt)
            val updated = (listOf(recorded) + current)
                .distinctBy { it.fingerprint }
                .take(DAILY_FRESH_HISTORY_LIMIT)
            prefs[dailyFreshHistoryKey] = serializeDailyFreshHistory(updated)
        }
    }

    private fun parseDailyFreshHistory(raw: String?): List<DailyFreshPlan> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val style = runCatching {
                        WallpaperStyle.valueOf(obj.optString("style"))
                    }.getOrNull() ?: continue
                    val subject = obj.optString("subject").takeIf { it.isNotBlank() } ?: continue
                    val palette = obj.optString("palette").takeIf { it.isNotBlank() } ?: continue
                    val lighting = obj.optString("lighting").takeIf { it.isNotBlank() } ?: continue
                    val composition = obj.optString("composition").takeIf { it.isNotBlank() } ?: continue
                    val prompt = obj.optString("prompt").takeIf { it.isNotBlank() } ?: continue
                    add(
                        DailyFreshPlan(
                            style = style,
                            subject = subject,
                            palette = palette,
                            lighting = lighting,
                            composition = composition,
                            prompt = prompt,
                            generatedAt = obj.optLong("generatedAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeDailyFreshHistory(history: List<DailyFreshPlan>): String {
        val array = JSONArray()
        history.forEach { plan ->
            array.put(
                JSONObject()
                    .put("style", plan.style.name)
                    .put("subject", plan.subject)
                    .put("palette", plan.palette)
                    .put("lighting", plan.lighting)
                    .put("composition", plan.composition)
                    .put("prompt", plan.prompt)
                    .put("generatedAt", plan.generatedAt),
            )
        }
        return array.toString()
    }

    suspend fun claimScheduledRotation(dueAt: Long): ScheduledRotationClaim {
        var claim: ScheduledRotationClaim = ScheduledRotationClaim.AlreadyClaimed
        context.autoRotateDataStore.edit { prefs ->
            val claimedDueAt = prefs[rotationClaimedDueAtKey] ?: 0L
            val generatedId = prefs[rotationGeneratedWallpaperIdKey]
                ?.takeIf { it.isNotBlank() }
            val lastAttemptAt = prefs[lastRotationAttemptAtKey] ?: 0L
            claim = when {
                claimedDueAt != dueAt -> {
                    prefs[rotationClaimedDueAtKey] = dueAt
                    prefs.remove(rotationGeneratedWallpaperIdKey)
                    ScheduledRotationClaim.Claimed
                }
                lastAttemptAt >= dueAt -> ScheduledRotationClaim.AlreadyAttempted
                generatedId != null -> ScheduledRotationClaim.Resume(generatedId)
                else -> ScheduledRotationClaim.AlreadyClaimed
            }
        }
        return claim
    }

    suspend fun recordScheduledRotationGeneration(dueAt: Long, wallpaperId: String) {
        if (wallpaperId.isBlank()) return
        context.autoRotateDataStore.edit { prefs ->
            if ((prefs[rotationClaimedDueAtKey] ?: 0L) == dueAt) {
                prefs[rotationGeneratedWallpaperIdKey] = wallpaperId
            }
        }
    }

    suspend fun recordRotationAttempt(
        success: Boolean,
        message: String,
        attemptedAt: Long = System.currentTimeMillis(),
    ) {
        context.autoRotateDataStore.edit { prefs ->
            prefs[lastRotationAttemptAtKey] = attemptedAt
            prefs[lastRotationSucceededKey] = success
            prefs[lastRotationMessageKey] = message.trim().take(240)
        }
    }

    suspend fun recordRotation(wallpaper: WallpaperItem, generatedDailyFresh: Boolean = false) {
        val now = System.currentTimeMillis()
        context.autoRotateDataStore.edit { prefs ->
            prefs[lastRotatedAtKey] = now
            prefs[lastRotatedTitleKey] = wallpaper.title
            prefs[lastRotatedWallpaperIdKey] = wallpaper.id
            if (generatedDailyFresh) {
                prefs[dailyFreshLastGenAtKey] = now
            }
        }
    }
}
