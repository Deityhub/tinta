package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.autoRotateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kromell_autorotate_prefs",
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
    val dayStartHour: Int = 7,
    val nightStartHour: Int = 19,
    val daySource: AutoRotateSource = AutoRotateSource.CURATED,
    val dayCollectionId: String? = null,
    val nightSource: AutoRotateSource = AutoRotateSource.OLED_DARK,
    val nightCollectionId: String? = null,
    val dailyFreshEnabled: Boolean = false,
    val dailyFreshPrompt: String = "",
    val dailyFreshStyle: WallpaperStyle = WallpaperStyle.ABSTRACT_3D,
    val dailyFreshRequireWifiCharging: Boolean = true,
    val dailyFreshLastGeneratedAt: Long = 0L,
    val lastRotatedAt: Long = 0L,
    val lastRotatedTitle: String? = null,
    val lastRotatedWallpaperId: String? = null,
) {
    fun isDaytime(hourOfDay: Int): Boolean {
        return if (dayStartHour < nightStartHour) {
            hourOfDay in dayStartHour until nightStartHour
        } else {
            hourOfDay >= dayStartHour || hourOfDay < nightStartHour
        }
    }

    fun activeSourceForHour(hourOfDay: Int): Pair<AutoRotateSource, String?> =
        if (!dayNightEnabled) {
            source to collectionId
        } else if (isDaytime(hourOfDay)) {
            daySource to dayCollectionId
        } else {
            nightSource to nightCollectionId
        }
}

class AutoRotatePreferencesRepository(private val context: Context) {
    private val enabledKey = booleanPreferencesKey("enabled")
    private val intervalHoursKey = intPreferencesKey("interval_hours")
    private val sourceKey = stringPreferencesKey("source")
    private val collectionIdKey = stringPreferencesKey("collection_id")
    private val targetKey = stringPreferencesKey("target")
    private val dayNightEnabledKey = booleanPreferencesKey("day_night_enabled")
    private val dayStartHourKey = intPreferencesKey("day_start_hour")
    private val nightStartHourKey = intPreferencesKey("night_start_hour")
    private val daySourceKey = stringPreferencesKey("day_source")
    private val dayCollectionIdKey = stringPreferencesKey("day_collection_id")
    private val nightSourceKey = stringPreferencesKey("night_source")
    private val nightCollectionIdKey = stringPreferencesKey("night_collection_id")
    private val dailyFreshEnabledKey = booleanPreferencesKey("daily_fresh_enabled")
    private val dailyFreshPromptKey = stringPreferencesKey("daily_fresh_prompt")
    private val dailyFreshStyleKey = stringPreferencesKey("daily_fresh_style")
    private val dailyFreshWifiChargingKey = booleanPreferencesKey("daily_fresh_wifi_charging")
    private val dailyFreshLastGenAtKey = longPreferencesKey("daily_fresh_last_gen_at")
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

        AutoRotateConfig(
            enabled = prefs[enabledKey] ?: false,
            intervalHours = (prefs[intervalHoursKey] ?: 6).coerceIn(1, 24),
            source = parseSource(sourceKey, AutoRotateSource.CURATED),
            collectionId = prefs[collectionIdKey]?.takeIf { it.isNotBlank() },
            target = target,
            dayNightEnabled = prefs[dayNightEnabledKey] ?: false,
            dayStartHour = (prefs[dayStartHourKey] ?: 7).coerceIn(0, 23),
            nightStartHour = (prefs[nightStartHourKey] ?: 19).coerceIn(0, 23),
            daySource = parseSource(daySourceKey, AutoRotateSource.CURATED),
            dayCollectionId = prefs[dayCollectionIdKey]?.takeIf { it.isNotBlank() },
            nightSource = parseSource(nightSourceKey, AutoRotateSource.OLED_DARK),
            nightCollectionId = prefs[nightCollectionIdKey]?.takeIf { it.isNotBlank() },
            dailyFreshEnabled = prefs[dailyFreshEnabledKey] ?: false,
            dailyFreshPrompt = prefs[dailyFreshPromptKey].orEmpty(),
            dailyFreshStyle = dailyStyle,
            dailyFreshRequireWifiCharging = prefs[dailyFreshWifiChargingKey] ?: true,
            dailyFreshLastGeneratedAt = prefs[dailyFreshLastGenAtKey] ?: 0L,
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
            prefs[dayStartHourKey] = config.dayStartHour.coerceIn(0, 23)
            prefs[nightStartHourKey] = config.nightStartHour.coerceIn(0, 23)
            prefs[daySourceKey] = config.daySource.name
            if (config.dayCollectionId.isNullOrBlank()) prefs.remove(dayCollectionIdKey) else prefs[dayCollectionIdKey] = config.dayCollectionId
            prefs[nightSourceKey] = config.nightSource.name
            if (config.nightCollectionId.isNullOrBlank()) prefs.remove(nightCollectionIdKey) else prefs[nightCollectionIdKey] = config.nightCollectionId
            prefs[dailyFreshEnabledKey] = config.dailyFreshEnabled
            prefs[dailyFreshPromptKey] = config.dailyFreshPrompt.trim()
            prefs[dailyFreshStyleKey] = config.dailyFreshStyle.name
            prefs[dailyFreshWifiChargingKey] = config.dailyFreshRequireWifiCharging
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
