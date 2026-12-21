package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.liveWallpaperDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tinta_live_wallpaper_prefs",
)

enum class LiveWallpaperMode(
    val label: String,
    val subtitle: String,
) {
    PARALLAX_PHOTO("Photo Parallax", "Gentle gyroscope depth on your chosen wallpaper"),
    DEPTH_CINEMATIC("Cinematic Depth", "3D multi-plane parallax depth simulation"),
    HOLO_PRISM("Holo Prism", "Iridescent prismatic light refraction"),
    GLITCH_WAVE("Glitch Wave", "Cyberpunk chromatic displacement wave"),
    AURORA("Live Aurora", "Slowly drifting northern lights over OLED dark"),
    MESH_GRADIENT("Breathing Mesh", "Silky morphing color pools"),
    SOLAR_HALO("Solar Halo", "Orbiting luminous eclipse glow"),
}

data class LiveWallpaperConfig(
    val mode: LiveWallpaperMode = LiveWallpaperMode.AURORA,
    val photoWallpaperId: String? = null,
    val photoLocalPath: String? = null,
    val photoDrawableRes: Int? = null,
    val photoTitle: String? = null,
    val parallaxEnabled: Boolean = true,
    val parallaxStrength: Float = 0.55f,
    val animationSpeed: Float = 0.65f,
    val hexStops: List<String> = ProceduralPresets.palettes.first().hexColors,
    val pauseOnBatterySaver: Boolean = true,
    val subtleOffsetScroll: Boolean = true,
) {
    fun parsedColors(): List<Int> {
        val valid = hexStops.mapNotNull { ProceduralConfig.parseHexOrNull(it) }
        return when {
            valid.size >= 2 -> valid
            valid.size == 1 -> listOf(valid.first(), 0xFF0A0B12.toInt())
            else -> listOf(0xFF0B0D18.toInt(), 0xFF5642E6.toInt(), 0xFF12A89D.toInt(), 0xFFE06C4F.toInt())
        }
    }
}

class LiveWallpaperPreferencesRepository(private val context: Context) {
    private val modeKey = stringPreferencesKey("mode")
    private val photoIdKey = stringPreferencesKey("photo_id")
    private val photoPathKey = stringPreferencesKey("photo_path")
    private val photoResKey = intPreferencesKey("photo_res")
    private val photoTitleKey = stringPreferencesKey("photo_title")
    private val parallaxEnabledKey = booleanPreferencesKey("parallax_enabled")
    private val parallaxStrengthKey = floatPreferencesKey("parallax_strength")
    private val animationSpeedKey = floatPreferencesKey("animation_speed")
    private val hexStopsKey = stringPreferencesKey("hex_stops_csv")
    private val pauseOnBatterySaverKey = booleanPreferencesKey("pause_on_battery_saver")
    private val subtleOffsetScrollKey = booleanPreferencesKey("subtle_offset_scroll")

    val configFlow: Flow<LiveWallpaperConfig> = context.liveWallpaperDataStore.data.map { prefs ->
        val mode = runCatching {
            LiveWallpaperMode.valueOf(prefs[modeKey] ?: LiveWallpaperMode.AURORA.name)
        }.getOrDefault(LiveWallpaperMode.AURORA)

        val stops = prefs[hexStopsKey]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { ProceduralConfig.parseHexOrNull(it) != null }
            ?.take(4)
            ?.takeIf { it.size >= 2 }
            ?: ProceduralPresets.palettes.first().hexColors

        val rawRes = prefs[photoResKey] ?: 0
        LiveWallpaperConfig(
            mode = mode,
            photoWallpaperId = prefs[photoIdKey]?.takeIf { it.isNotBlank() },
            photoLocalPath = prefs[photoPathKey]?.takeIf { it.isNotBlank() },
            photoDrawableRes = rawRes.takeIf { it != 0 },
            photoTitle = prefs[photoTitleKey]?.takeIf { it.isNotBlank() },
            parallaxEnabled = prefs[parallaxEnabledKey] ?: true,
            parallaxStrength = (prefs[parallaxStrengthKey] ?: 0.55f).coerceIn(0f, 1f),
            animationSpeed = (prefs[animationSpeedKey] ?: 0.65f).coerceIn(0.2f, 1.6f),
            hexStops = stops,
            pauseOnBatterySaver = prefs[pauseOnBatterySaverKey] ?: true,
            subtleOffsetScroll = prefs[subtleOffsetScrollKey] ?: true,
        )
    }

    suspend fun getConfig(): LiveWallpaperConfig = configFlow.first()

    suspend fun saveConfig(config: LiveWallpaperConfig) {
        context.liveWallpaperDataStore.edit { prefs ->
            prefs[modeKey] = config.mode.name
            if (config.photoWallpaperId.isNullOrBlank()) prefs.remove(photoIdKey) else prefs[photoIdKey] = config.photoWallpaperId
            if (config.photoLocalPath.isNullOrBlank()) prefs.remove(photoPathKey) else prefs[photoPathKey] = config.photoLocalPath
            if (config.photoDrawableRes == null || config.photoDrawableRes == 0) prefs.remove(photoResKey) else prefs[photoResKey] = config.photoDrawableRes
            if (config.photoTitle.isNullOrBlank()) prefs.remove(photoTitleKey) else prefs[photoTitleKey] = config.photoTitle
            prefs[parallaxEnabledKey] = config.parallaxEnabled
            prefs[parallaxStrengthKey] = config.parallaxStrength.coerceIn(0f, 1f)
            prefs[animationSpeedKey] = config.animationSpeed.coerceIn(0.2f, 1.6f)
            prefs[hexStopsKey] = config.hexStops.take(4).joinToString(",")
            prefs[pauseOnBatterySaverKey] = config.pauseOnBatterySaver
            prefs[subtleOffsetScrollKey] = config.subtleOffsetScroll
        }
    }
}
