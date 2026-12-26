package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.exploreDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tinta_explore_prefs",
)

data class FeaturedRotationState(
    val wallpaperId: String? = null,
    val elapsedMillis: Long = 0L,
)

class ExplorePreferencesRepository(private val context: Context) {
    private val featuredWallpaperIdKey = stringPreferencesKey("featured_wallpaper_id")
    private val featuredElapsedMillisKey = longPreferencesKey("featured_elapsed_millis")

    val featuredRotationFlow: Flow<FeaturedRotationState> = context.exploreDataStore.data.map { prefs ->
        FeaturedRotationState(
            wallpaperId = prefs[featuredWallpaperIdKey]?.takeIf { it.isNotBlank() },
            elapsedMillis = (prefs[featuredElapsedMillisKey] ?: 0L).coerceAtLeast(0L),
        )
    }

    suspend fun getFeaturedRotation(): FeaturedRotationState = featuredRotationFlow.first()

    suspend fun saveFeaturedRotation(wallpaperId: String, elapsedMillis: Long) {
        context.exploreDataStore.edit { prefs ->
            prefs[featuredWallpaperIdKey] = wallpaperId
            prefs[featuredElapsedMillisKey] = elapsedMillis.coerceAtLeast(0L)
        }
    }
}
