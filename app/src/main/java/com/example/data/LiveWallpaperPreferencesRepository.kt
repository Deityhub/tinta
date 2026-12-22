package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.liveWallpaperDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tinta_live_wallpaper_prefs",
)

enum class ParallaxEffect(
    val label: String,
    val subtitle: String,
    val supportsOverlayIntensity: Boolean = false,
) {
    GYRO_DEPTH(
        label = "Gyro Depth",
        subtitle = "Crisp 3D tilt depth driven by your phone's gyroscope",
        supportsOverlayIntensity = false,
    ),
    CINEMATIC_3D(
        label = "Cinematic 3D",
        subtitle = "Breathing zoom, deeper parallax & soft ambient light sweep",
        supportsOverlayIntensity = true,
    ),
    HOLO_PRISM(
        label = "Holo Prism",
        subtitle = "Iridescent prismatic sheen that refracts across your image",
        supportsOverlayIntensity = true,
    ),
    SOFT_DRIFT(
        label = "Ambient Drift",
        subtitle = "Slow floating camera pan blended gently with tilt",
        supportsOverlayIntensity = false,
    ),
    CHROMATIC_WAVE(
        label = "Chromatic Wave",
        subtitle = "Subtle traveling light shimmer & horizontal scan glow",
        supportsOverlayIntensity = true,
    );

    val isContinuouslyAnimated: Boolean
        get() = this != GYRO_DEPTH

    companion object {
        fun fromStored(raw: String?): ParallaxEffect = when (raw) {
            GYRO_DEPTH.name, "PARALLAX_PHOTO" -> GYRO_DEPTH
            CINEMATIC_3D.name, "DEPTH_CINEMATIC" -> CINEMATIC_3D
            HOLO_PRISM.name -> HOLO_PRISM
            SOFT_DRIFT.name, "AURORA", "MESH_GRADIENT", "SOLAR_HALO" -> SOFT_DRIFT
            CHROMATIC_WAVE.name, "GLITCH_WAVE" -> CHROMATIC_WAVE
            else -> GYRO_DEPTH
        }
    }
}

enum class MotionAxis(
    val label: String,
    val subtitle: String,
) {
    BOTH("3D Tilt", "Moves horizontally & vertically"),
    HORIZONTAL("Horizontal", "Pan left & right only"),
    VERTICAL("Vertical", "Shift up & down only"),
    AUTO_ONLY("Auto Only", "Pure motion, no sensors");

    val usesSensors: Boolean
        get() = this != AUTO_ONLY

    companion object {
        fun fromStored(raw: String?): MotionAxis =
            entries.firstOrNull { it.name == raw } ?: BOTH
    }
}

data class LiveWallpaperConfig(
    val effect: ParallaxEffect = ParallaxEffect.GYRO_DEPTH,
    val motionAxis: MotionAxis = MotionAxis.BOTH,
    val photoWallpaperId: String? = null,
    val photoLocalPath: String? = null,
    val photoDrawableRes: Int? = null,
    val photoTitle: String? = null,
    val photoVersion: Long = 0L,
    val depthStrength: Float = 0.55f,
    val motionSpeed: Float = 0.85f,
    val overlayIntensity: Float = 0.55f,
    val invertTilt: Boolean = false,
    val pauseOnBatterySaver: Boolean = true,
    val subtleOffsetScroll: Boolean = true,
) {
    val hasPhotoSource: Boolean
        get() = !photoLocalPath.isNullOrBlank() || (photoDrawableRes != null && photoDrawableRes != 0)

    val photoCacheKey: String
        get() = "${photoWallpaperId.orEmpty()}|${photoLocalPath.orEmpty()}|${photoDrawableRes ?: 0}|$photoVersion"

    fun resolvedSpeedMultiplier(): Float = motionSpeed.coerceIn(0.2f, 1.8f)

    fun resolvedTiltSmoothing(): Float = (0.07f + 0.14f * ((motionSpeed.coerceIn(0.2f, 1.8f) - 0.2f) / 1.6f))
        .coerceIn(0.06f, 0.26f)
}

class LiveWallpaperPreferencesRepository(private val context: Context) {
    private val effectKey = stringPreferencesKey("parallax_effect")
    private val legacyModeKey = stringPreferencesKey("mode")
    private val motionAxisKey = stringPreferencesKey("motion_axis")
    private val photoIdKey = stringPreferencesKey("photo_id")
    private val photoPathKey = stringPreferencesKey("photo_path")
    private val photoResKey = intPreferencesKey("photo_res")
    private val photoTitleKey = stringPreferencesKey("photo_title")
    private val photoVersionKey = longPreferencesKey("photo_version")
    private val depthStrengthKey = floatPreferencesKey("parallax_strength")
    private val motionSpeedKey = floatPreferencesKey("animation_speed")
    private val overlayIntensityKey = floatPreferencesKey("overlay_intensity")
    private val invertTiltKey = booleanPreferencesKey("invert_tilt")
    private val pauseOnBatterySaverKey = booleanPreferencesKey("pause_on_battery_saver")
    private val subtleOffsetScrollKey = booleanPreferencesKey("subtle_offset_scroll")

    val configFlow: Flow<LiveWallpaperConfig> = context.liveWallpaperDataStore.data.map { prefs ->
        val rawEffect = prefs[effectKey] ?: prefs[legacyModeKey]
        val effect = ParallaxEffect.fromStored(rawEffect)
        val axis = MotionAxis.fromStored(prefs[motionAxisKey])
        val rawRes = prefs[photoResKey] ?: 0
        LiveWallpaperConfig(
            effect = effect,
            motionAxis = axis,
            photoWallpaperId = prefs[photoIdKey]?.takeIf { it.isNotBlank() },
            photoLocalPath = prefs[photoPathKey]?.takeIf { it.isNotBlank() },
            photoDrawableRes = rawRes.takeIf { it != 0 },
            photoTitle = prefs[photoTitleKey]?.takeIf { it.isNotBlank() },
            photoVersion = prefs[photoVersionKey] ?: 0L,
            depthStrength = (prefs[depthStrengthKey] ?: 0.55f).coerceIn(0.1f, 1f),
            motionSpeed = (prefs[motionSpeedKey] ?: 0.85f).coerceIn(0.2f, 1.8f),
            overlayIntensity = (prefs[overlayIntensityKey] ?: 0.55f).coerceIn(0f, 1f),
            invertTilt = prefs[invertTiltKey] ?: false,
            pauseOnBatterySaver = prefs[pauseOnBatterySaverKey] ?: true,
            subtleOffsetScroll = prefs[subtleOffsetScrollKey] ?: true,
        )
    }

    suspend fun getConfig(): LiveWallpaperConfig = configFlow.first()

    suspend fun saveConfig(config: LiveWallpaperConfig) {
        context.liveWallpaperDataStore.edit { prefs ->
            prefs[effectKey] = config.effect.name
            prefs[motionAxisKey] = config.motionAxis.name
            if (config.photoWallpaperId.isNullOrBlank()) prefs.remove(photoIdKey) else prefs[photoIdKey] = config.photoWallpaperId
            if (config.photoLocalPath.isNullOrBlank()) prefs.remove(photoPathKey) else prefs[photoPathKey] = config.photoLocalPath
            if (config.photoDrawableRes == null || config.photoDrawableRes == 0) prefs.remove(photoResKey) else prefs[photoResKey] = config.photoDrawableRes
            if (config.photoTitle.isNullOrBlank()) prefs.remove(photoTitleKey) else prefs[photoTitleKey] = config.photoTitle
            prefs[photoVersionKey] = config.photoVersion
            prefs[depthStrengthKey] = config.depthStrength.coerceIn(0.1f, 1f)
            prefs[motionSpeedKey] = config.motionSpeed.coerceIn(0.2f, 1.8f)
            prefs[overlayIntensityKey] = config.overlayIntensity.coerceIn(0f, 1f)
            prefs[invertTiltKey] = config.invertTilt
            prefs[pauseOnBatterySaverKey] = config.pauseOnBatterySaver
            prefs[subtleOffsetScrollKey] = config.subtleOffsetScroll
        }
    }
}
