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
}

data class AutoRotateConfig(
    val enabled: Boolean = false,
    val intervalHours: Int = 6,
    val source: AutoRotateSource = AutoRotateSource.CURATED,
    val collectionId: String? = null,
    val target: WallpaperTarget = WallpaperTarget.BOTH,
    val lastRotatedAt: Long = 0L,
    val lastRotatedTitle: String? = null,
    val lastRotatedWallpaperId: String? = null,
)

class AutoRotatePreferencesRepository(private val context: Context) {
    private val enabledKey = booleanPreferencesKey("enabled")
    private val intervalHoursKey = intPreferencesKey("interval_hours")
    private val sourceKey = stringPreferencesKey("source")
    private val collectionIdKey = stringPreferencesKey("collection_id")
    private val targetKey = stringPreferencesKey("target")
    private val lastRotatedAtKey = longPreferencesKey("last_rotated_at")
    private val lastRotatedTitleKey = stringPreferencesKey("last_rotated_title")
    private val lastRotatedWallpaperIdKey = stringPreferencesKey("last_rotated_wallpaper_id")

    val configFlow: Flow<AutoRotateConfig> = context.autoRotateDataStore.data.map { prefs ->
        val source = runCatching {
            AutoRotateSource.valueOf(prefs[sourceKey] ?: AutoRotateSource.CURATED.name)
        }.getOrDefault(AutoRotateSource.CURATED)
        val target = runCatching {
            WallpaperTarget.valueOf(prefs[targetKey] ?: WallpaperTarget.BOTH.name)
        }.getOrDefault(WallpaperTarget.BOTH)
        AutoRotateConfig(
            enabled = prefs[enabledKey] ?: false,
            intervalHours = (prefs[intervalHoursKey] ?: 6).coerceIn(1, 24),
            source = source,
            collectionId = prefs[collectionIdKey]?.takeIf { it.isNotBlank() },
            target = target,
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
            if (config.collectionId.isNullOrBlank()) {
                prefs.remove(collectionIdKey)
            } else {
                prefs[collectionIdKey] = config.collectionId
            }
            prefs[targetKey] = config.target.name
        }
    }

    suspend fun recordRotation(wallpaper: WallpaperItem) {
        context.autoRotateDataStore.edit { prefs ->
            prefs[lastRotatedAtKey] = System.currentTimeMillis()
            prefs[lastRotatedTitleKey] = wallpaper.title
            prefs[lastRotatedWallpaperIdKey] = wallpaper.id
        }
    }
}
