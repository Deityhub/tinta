package com.example.live

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import androidx.core.content.ContextCompat
import com.example.data.CuratedCatalog
import com.example.data.LiveWallpaperConfig
import com.example.data.LiveWallpaperPreferencesRepository
import com.example.data.MotionAxis
import com.example.data.ParallaxEffect
import com.example.work.WallpaperRotationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val TAG = "TintaLiveWallpaper"
private const val ANIMATED_FRAME_INTERVAL_MS = 33L // ~30 FPS cap for smooth, cool rendering
private const val PARALLAX_FRAME_INTERVAL_MS = 28L // ~35 FPS only while actively tilting
private const val MAX_PHOTO_DIMENSION = 1600
private const val DEAD_ZONE_EPSILON = 0.002f

class TintaLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = TintaEngine()

    private inner class TintaEngine : Engine(), SensorEventListener {

        private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val powerManager by lazy { getSystemService(PowerManager::class.java) }
        private val sensorManager by lazy { getSystemService(SensorManager::class.java) }

        private var renderThread: HandlerThread? = null
        private var renderHandler: Handler? = null

        @Volatile
        private var activeConfig: LiveWallpaperConfig = LiveWallpaperConfig()

        @Volatile
        private var isVisibleState: Boolean = false

        @Volatile
        private var isSurfaceReady: Boolean = false

        @Volatile
        private var isPowerSaveActive: Boolean = false

        @Volatile
        private var surfaceWidth: Int = 0

        @Volatile
        private var surfaceHeight: Int = 0

        // Smoothed tilt state in [-1f, 1f]
        @Volatile
        private var targetTiltX: Float = 0f

        @Volatile
        private var targetTiltY: Float = 0f

        private var smoothTiltX: Float = 0f
        private var smoothTiltY: Float = 0f
        private var homeOffsetX: Float = 0.5f

        // Sensor calibration baseline so phone held at natural angle centers smoothly
        private var hasSensorBaseline: Boolean = false
        private var baselinePitch: Float = 0f
        private var baselineRoll: Float = 0f
        private val rotationMatrix = FloatArray(9)
        private val orientationAngles = FloatArray(3)
        private var activeSensor: Sensor? = null
        private var sensorRegistered: Boolean = false

        // Pre-allocated drawing primitives (minimal GC churn on render thread)
        private val bgPaint = Paint(Paint.DITHER_FLAG)
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val drawMatrix = Matrix()

        // Cached wallpaper bitmap (touched strictly on renderThread)
        private var cachedPhotoKey: String? = null
        private var cachedPhotoBitmap: Bitmap? = null

        // Animation clock
        private var phaseSeconds: Float = 0f
        private var lastFrameUptimeMs: Long = 0L

        private var drawScheduled: Boolean = false
        private var isDestroyed: Boolean = false

        @Volatile
        private var useHardwareCanvas: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

        // Dynamic system receivers (strictly unregistered in onDestroy)
        private var powerSaveReceiverRegistered = false
        private val powerSaveReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    isPowerSaveActive = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
                    updateSensorRegistration()
                    renderHandler?.post {
                        if (isDestroyed || !isVisibleState || !isSurfaceReady) return@post
                        drawSingleFrameSafe()
                        scheduleNextFrameIfNeeded()
                    }
                }
            }
        }

        private var unlockReceiverRegistered = false
        private val unlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (isPreview || isDestroyed) return
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    serviceScope.launch {
                        runCatching { WallpaperRotationScheduler.rotateOnUnlockIfDue(applicationContext) }
                    }
                }
            }
        }

        private val drawRunnable = Runnable {
            drawScheduled = false
            if (isDestroyed || !isVisibleState || !isSurfaceReady) return@Runnable
            drawSingleFrameSafe()
            scheduleNextFrameIfNeeded()
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setOffsetNotificationsEnabled(true)

            isPowerSaveActive = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)

            val thread = HandlerThread("TintaLiveWallpaper").apply { start() }
            renderThread = thread
            renderHandler = Handler(thread.looper)

            registerSystemReceivers()

            // Observe config updates continuously so changes apply immediately even when already active
            serviceScope.launch {
                val repo = LiveWallpaperPreferencesRepository(applicationContext)
                repo.configFlow.collectLatest { newConfig ->
                    activeConfig = newConfig
                    hasSensorBaseline = false
                    updateSensorRegistration()
                    renderHandler?.post {
                        if (isDestroyed) return@post
                        ensurePhotoLoadedOnRenderThread(newConfig)
                        lastFrameUptimeMs = SystemClock.uptimeMillis()
                        if (isVisibleState && isSurfaceReady) {
                            drawSingleFrameSafe()
                            scheduleNextFrameIfNeeded()
                        }
                    }
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            isSurfaceReady = true
            lastFrameUptimeMs = SystemClock.uptimeMillis()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width.coerceAtLeast(1)
            surfaceHeight = height.coerceAtLeast(1)
            isSurfaceReady = true
            renderHandler?.post {
                if (isDestroyed) return@post
                ensurePhotoLoadedOnRenderThread(activeConfig)
                if (isVisibleState && isSurfaceReady) {
                    drawSingleFrameSafe()
                    scheduleNextFrameIfNeeded()
                }
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int,
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            if (activeConfig.subtleOffsetScroll) {
                val clamped = xOffset.coerceIn(0f, 1f)
                if (abs(clamped - homeOffsetX) > 0.004f) {
                    homeOffsetX = clamped
                    if (isVisibleState && isSurfaceReady) {
                        scheduleNextFrameNow()
                    }
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisibleState = visible
            if (visible) {
                isPowerSaveActive = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
                lastFrameUptimeMs = SystemClock.uptimeMillis()
                hasSensorBaseline = false
                updateSensorRegistration()
                renderHandler?.post {
                    if (isDestroyed || !isVisibleState || !isSurfaceReady) return@post
                    ensurePhotoLoadedOnRenderThread(activeConfig)
                    drawSingleFrameSafe()
                    scheduleNextFrameIfNeeded()
                }
            } else {
                cancelPendingDraw()
                unregisterSensor()
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            isSurfaceReady = false
            cancelPendingDraw()
            unregisterSensor()
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isDestroyed = true
            isVisibleState = false
            isSurfaceReady = false
            cancelPendingDraw()
            unregisterSensor()
            unregisterSystemReceivers()
            serviceScope.cancel()

            val handler = renderHandler
            val thread = renderThread
            if (handler != null) {
                handler.removeCallbacksAndMessages(null)
                handler.post { releaseCachedBitmap() }
            } else {
                releaseCachedBitmap()
            }
            runCatching { thread?.quitSafely() }
            renderHandler = null
            renderThread = null
            super.onDestroy()
        }

        override fun onSensorChanged(event: SensorEvent?) {
            val config = activeConfig
            if (event == null || !isVisibleState || !config.motionAxis.usesSensors) return

            var rawX = targetTiltX
            var rawY = targetTiltY

            when (event.sensor.type) {
                Sensor.TYPE_GAME_ROTATION_VECTOR,
                Sensor.TYPE_ROTATION_VECTOR,
                -> {
                    val ok = runCatching {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        true
                    }.getOrDefault(false)
                    if (!ok) return

                    val pitch = orientationAngles[1]
                    val roll = orientationAngles[2]
                    if (!hasSensorBaseline) {
                        baselinePitch = pitch
                        baselineRoll = roll
                        hasSensorBaseline = true
                        return
                    }
                    // Map ~0.35 rad (~20 deg) gentle tilt to full [-1, 1] parallax range
                    rawX = ((roll - baselineRoll) / 0.35f).coerceIn(-1f, 1f)
                    rawY = ((pitch - baselinePitch) / 0.35f).coerceIn(-1f, 1f)
                    // Gently recenter baseline over time so holding at a new posture stays natural
                    baselineRoll += (roll - baselineRoll) * 0.008f
                    baselinePitch += (pitch - baselinePitch) * 0.008f
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val gx = event.values.getOrNull(0) ?: return
                    val gy = event.values.getOrNull(1) ?: return
                    rawX = (-gx / 6.5f).coerceIn(-1f, 1f)
                    rawY = ((gy - 5.0f) / 6.5f).coerceIn(-1f, 1f)
                }
            }

            targetTiltX = when (config.motionAxis) {
                MotionAxis.BOTH, MotionAxis.HORIZONTAL -> rawX
                MotionAxis.VERTICAL, MotionAxis.AUTO_ONLY -> 0f
            }
            targetTiltY = when (config.motionAxis) {
                MotionAxis.BOTH, MotionAxis.VERTICAL -> rawY
                MotionAxis.HORIZONTAL, MotionAxis.AUTO_ONLY -> 0f
            }

            if (!config.effect.isContinuouslyAnimated &&
                !isPausedForBatterySaver() &&
                !drawScheduled &&
                (abs(targetTiltX - smoothTiltX) > DEAD_ZONE_EPSILON ||
                    abs(targetTiltY - smoothTiltY) > DEAD_ZONE_EPSILON)
            ) {
                scheduleNextFrameNow()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        private fun isPausedForBatterySaver(): Boolean =
            activeConfig.pauseOnBatterySaver && isPowerSaveActive

        private fun registerSystemReceivers() {
            if (!powerSaveReceiverRegistered) {
                val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                runCatching {
                    ContextCompat.registerReceiver(
                        this@TintaLiveWallpaperService,
                        powerSaveReceiver,
                        filter,
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    powerSaveReceiverRegistered = true
                }.onFailure { Log.w(TAG, "Unable to register power-save receiver", it) }
            }
            if (!unlockReceiverRegistered) {
                val unlockFilter = IntentFilter(Intent.ACTION_USER_PRESENT)
                runCatching {
                    ContextCompat.registerReceiver(
                        this@TintaLiveWallpaperService,
                        unlockReceiver,
                        unlockFilter,
                        ContextCompat.RECEIVER_NOT_EXPORTED,
                    )
                    unlockReceiverRegistered = true
                }.onFailure { Log.w(TAG, "Unable to register unlock receiver", it) }
            }
        }

        private fun unregisterSystemReceivers() {
            if (powerSaveReceiverRegistered) {
                runCatching { unregisterReceiver(powerSaveReceiver) }
                powerSaveReceiverRegistered = false
            }
            if (unlockReceiverRegistered) {
                runCatching { unregisterReceiver(unlockReceiver) }
                unlockReceiverRegistered = false
            }
        }

        private fun updateSensorRegistration() {
            val shouldListen = isVisibleState &&
                !isDestroyed &&
                activeConfig.motionAxis.usesSensors &&
                activeConfig.depthStrength > 0.01f &&
                !isPausedForBatterySaver()

            if (!shouldListen) {
                unregisterSensor()
                if (!activeConfig.motionAxis.usesSensors) {
                    targetTiltX = 0f
                    targetTiltY = 0f
                }
                return
            }
            if (sensorRegistered) return

            val mgr = sensorManager ?: return
            val candidate = mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                ?: return

            val registered = runCatching {
                mgr.registerListener(this, candidate, SensorManager.SENSOR_DELAY_UI, renderHandler)
            }.getOrDefault(false)
            if (registered) {
                activeSensor = candidate
                sensorRegistered = true
            }
        }

        private fun unregisterSensor() {
            if (!sensorRegistered) return
            runCatching { sensorManager?.unregisterListener(this) }
            sensorRegistered = false
            activeSensor = null
        }

        private fun cancelPendingDraw() {
            renderHandler?.removeCallbacks(drawRunnable)
            drawScheduled = false
        }

        private fun scheduleNextFrameNow() {
            val handler = renderHandler ?: return
            if (isDestroyed || !isVisibleState || !isSurfaceReady || drawScheduled) return
            drawScheduled = true
            handler.postDelayed(drawRunnable, 16L)
        }

        private fun scheduleNextFrameIfNeeded() {
            val handler = renderHandler ?: return
            if (isDestroyed || !isVisibleState || !isSurfaceReady || drawScheduled) return
            if (isPausedForBatterySaver()) return

            val config = activeConfig
            val needsMoreTilt = config.motionAxis.usesSensors &&
                (abs(targetTiltX - smoothTiltX) > DEAD_ZONE_EPSILON ||
                    abs(targetTiltY - smoothTiltY) > DEAD_ZONE_EPSILON)

            if (config.effect.isContinuouslyAnimated) {
                drawScheduled = true
                handler.postDelayed(drawRunnable, ANIMATED_FRAME_INTERVAL_MS)
            } else if (needsMoreTilt) {
                drawScheduled = true
                handler.postDelayed(drawRunnable, PARALLAX_FRAME_INTERVAL_MS)
            }
        }

        private fun drawSingleFrameSafe() {
            if (isDestroyed || !isSurfaceReady || surfaceWidth <= 0 || surfaceHeight <= 0) return
            val holder = surfaceHolder ?: return
            val surface = runCatching { holder.surface }.getOrNull() ?: return
            if (!surface.isValid) return

            val nowMs = SystemClock.uptimeMillis()
            val dt = ((nowMs - lastFrameUptimeMs).coerceIn(0L, 120L)) / 1000f
            lastFrameUptimeMs = nowMs

            val config = activeConfig
            if (!isPausedForBatterySaver()) {
                val smoothing = config.resolvedTiltSmoothing()
                smoothTiltX += (targetTiltX - smoothTiltX) * smoothing
                smoothTiltY += (targetTiltY - smoothTiltY) * smoothing
                if (config.effect.isContinuouslyAnimated) {
                    phaseSeconds = (phaseSeconds + dt * config.resolvedSpeedMultiplier()) % 3600f
                }
            }

            var canvas: Canvas? = null
            try {
                canvas = if (useHardwareCanvas && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    try {
                        holder.lockHardwareCanvas()
                    } catch (t: Throwable) {
                        Log.w(TAG, "Hardware canvas unavailable, switching to software canvas", t)
                        useHardwareCanvas = false
                        holder.lockCanvas()
                    }
                } else {
                    holder.lockCanvas()
                }
                if (canvas != null) {
                    drawFrame(canvas, config)
                }
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "OOM during live wallpaper frame; releasing cached bitmap", oom)
                releaseCachedBitmap()
            } catch (t: Throwable) {
                Log.w(TAG, "Skipped live wallpaper frame safely", t)
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        private fun drawFrame(canvas: Canvas, config: LiveWallpaperConfig) {
            val w = canvas.width.toFloat().coerceAtLeast(1f)
            val h = canvas.height.toFloat().coerceAtLeast(1f)
            val strength = config.depthStrength.coerceIn(0.1f, 1f)
            val sign = if (config.invertTilt) -1f else 1f
            val scrollShift = if (config.subtleOffsetScroll) (homeOffsetX - 0.5f) * 2f else 0f

            val sensorX = when (config.motionAxis) {
                MotionAxis.BOTH, MotionAxis.HORIZONTAL -> smoothTiltX * sign
                MotionAxis.VERTICAL, MotionAxis.AUTO_ONLY -> 0f
            }
            val sensorY = when (config.motionAxis) {
                MotionAxis.BOTH, MotionAxis.VERTICAL -> smoothTiltY * sign
                MotionAxis.HORIZONTAL, MotionAxis.AUTO_ONLY -> 0f
            }

            val combinedX = (sensorX + scrollShift * 0.30f).coerceIn(-1f, 1f)
            val combinedY = sensorY.coerceIn(-1f, 1f)

            val bmp = cachedPhotoBitmap
            if (bmp == null || bmp.isRecycled) {
                drawFallbackGradient(canvas, w, h, combinedX, combinedY)
                return
            }

            when (config.effect) {
                ParallaxEffect.GYRO_DEPTH -> {
                    drawParallaxPhoto(
                        canvas = canvas,
                        bitmap = bmp,
                        viewW = w,
                        viewH = h,
                        tiltX = combinedX,
                        tiltY = combinedY,
                        overscanExtra = 0.14f * strength,
                        zoomPulse = 1f,
                    )
                }
                ParallaxEffect.CINEMATIC_3D -> {
                    val pulse = 1.0f + (0.045f * strength) * (sin(phaseSeconds * 0.72f) * 0.5f + 0.5f)
                    drawParallaxPhoto(
                        canvas = canvas,
                        bitmap = bmp,
                        viewW = w,
                        viewH = h,
                        tiltX = (combinedX + 0.16f * sin(phaseSeconds * 0.45f)).coerceIn(-1f, 1f),
                        tiltY = (combinedY + 0.12f * cos(phaseSeconds * 0.38f)).coerceIn(-1f, 1f),
                        overscanExtra = 0.18f * strength,
                        zoomPulse = pulse,
                    )
                    drawCinematicOverlay(canvas, w, h, combinedX, combinedY, config.overlayIntensity)
                }
                ParallaxEffect.HOLO_PRISM -> {
                    drawParallaxPhoto(
                        canvas = canvas,
                        bitmap = bmp,
                        viewW = w,
                        viewH = h,
                        tiltX = combinedX,
                        tiltY = combinedY,
                        overscanExtra = 0.15f * strength,
                        zoomPulse = 1f + 0.018f * strength * sin(phaseSeconds * 0.9f),
                    )
                    drawHoloPrismOverlay(canvas, w, h, combinedX, combinedY, config.overlayIntensity)
                }
                ParallaxEffect.SOFT_DRIFT -> {
                    val driftX = sin(phaseSeconds * 0.36f) * 0.65f
                    val driftY = cos(phaseSeconds * 0.27f) * 0.48f
                    val blendedX = (driftX * 0.65f + combinedX * 0.55f).coerceIn(-1f, 1f)
                    val blendedY = (driftY * 0.65f + combinedY * 0.55f).coerceIn(-1f, 1f)
                    val driftZoom = 1.0f + (0.055f * strength) * (sin(phaseSeconds * 0.31f + 1.1f) * 0.5f + 0.5f)
                    drawParallaxPhoto(
                        canvas = canvas,
                        bitmap = bmp,
                        viewW = w,
                        viewH = h,
                        tiltX = blendedX,
                        tiltY = blendedY,
                        overscanExtra = 0.18f * strength,
                        zoomPulse = driftZoom,
                    )
                }
                ParallaxEffect.CHROMATIC_WAVE -> {
                    val waveTiltX = (combinedX + 0.08f * sin(phaseSeconds * 1.4f)).coerceIn(-1f, 1f)
                    drawParallaxPhoto(
                        canvas = canvas,
                        bitmap = bmp,
                        viewW = w,
                        viewH = h,
                        tiltX = waveTiltX,
                        tiltY = combinedY,
                        overscanExtra = 0.15f * strength,
                        zoomPulse = 1f,
                    )
                    drawChromaticWaveOverlay(canvas, w, h, combinedX, combinedY, config.overlayIntensity)
                }
            }
        }

        private fun drawParallaxPhoto(
            canvas: Canvas,
            bitmap: Bitmap,
            viewW: Float,
            viewH: Float,
            tiltX: Float,
            tiltY: Float,
            overscanExtra: Float,
            zoomPulse: Float,
        ) {
            canvas.drawColor(Color.BLACK)
            val bw = bitmap.width.toFloat().coerceAtLeast(1f)
            val bh = bitmap.height.toFloat().coerceAtLeast(1f)

            // Guarantee enough overscan to strictly prevent black edges at full tilt
            val overscan = (1.03f + overscanExtra) * zoomPulse
            val baseScale = max(viewW / bw, viewH / bh) * overscan

            val drawnW = bw * baseScale
            val drawnH = bh * baseScale
            val maxShiftX = ((drawnW - viewW) * 0.48f).coerceAtLeast(0f)
            val maxShiftY = ((drawnH - viewH) * 0.48f).coerceAtLeast(0f)

            val left = (viewW - drawnW) * 0.5f + (tiltX * maxShiftX).coerceIn(-maxShiftX, maxShiftX)
            val top = (viewH - drawnH) * 0.5f + (tiltY * maxShiftY).coerceIn(-maxShiftY, maxShiftY)

            drawMatrix.reset()
            drawMatrix.postScale(baseScale, baseScale)
            drawMatrix.postTranslate(left, top)
            canvas.drawBitmap(bitmap, drawMatrix, bitmapPaint)
        }

        private fun drawCinematicOverlay(
            canvas: Canvas,
            w: Float,
            h: Float,
            tiltX: Float,
            tiltY: Float,
            intensity: Float,
        ) {
            val alpha = intensity.coerceIn(0f, 1f)
            if (alpha < 0.01f) return

            // Soft directional warm/cool atmospheric bloom
            val lightX = w * (0.5f + tiltX * 0.35f + 0.16f * sin(phaseSeconds * 0.55f))
            val lightY = h * (0.28f + tiltY * 0.25f + 0.08f * cos(phaseSeconds * 0.45f))
            glowPaint.shader = RadialGradient(
                lightX,
                lightY,
                max(w, h) * 0.72f,
                intArrayOf(
                    withAlpha(0xFFFFD8A8.toInt(), (72 * alpha).toInt()),
                    withAlpha(0xFF5642E6.toInt(), (44 * alpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)

            // Cinema depth vignette
            glowPaint.shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                max(w, h) * 0.72f,
                intArrayOf(Color.TRANSPARENT, withAlpha(Color.BLACK, (125 * alpha).toInt())),
                floatArrayOf(0.52f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }

        private fun drawHoloPrismOverlay(
            canvas: Canvas,
            w: Float,
            h: Float,
            tiltX: Float,
            tiltY: Float,
            intensity: Float,
        ) {
            val alpha = intensity.coerceIn(0f, 1f)
            if (alpha < 0.01f) return

            val t = phaseSeconds * 0.9f
            val shiftX = tiltX * w * 0.32f + sin(t) * w * 0.18f
            val shiftY = tiltY * h * 0.24f + cos(t * 0.8f) * h * 0.14f

            // Diagonal iridescent prism sweep
            glowPaint.shader = LinearGradient(
                shiftX - w * 0.3f,
                shiftY,
                shiftX + w * 1.1f,
                shiftY + h * 0.85f,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(0xFF5642E6.toInt(), (92 * alpha).toInt()),
                    withAlpha(0xFF12D6C5.toInt(), (98 * alpha).toInt()),
                    withAlpha(0xFFFF7EB3.toInt(), (88 * alpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.28f, 0.52f, 0.74f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)

            // Secondary specular flare tied closely to tilt angle
            glowPaint.shader = RadialGradient(
                w * (0.5f - tiltX * 0.42f),
                h * (0.38f - tiltY * 0.32f),
                max(w, h) * 0.52f,
                intArrayOf(
                    withAlpha(Color.WHITE, (68 * alpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }

        private fun drawChromaticWaveOverlay(
            canvas: Canvas,
            w: Float,
            h: Float,
            tiltX: Float,
            tiltY: Float,
            intensity: Float,
        ) {
            val alpha = intensity.coerceIn(0f, 1f)
            if (alpha < 0.01f) return

            // Smooth traveling light band
            val bandCenterY = ((phaseSeconds * 0.18f) % 1.4f - 0.2f) * h + tiltY * h * 0.08f
            val bandHalfH = h * 0.14f
            bandPaint.shader = LinearGradient(
                0f,
                bandCenterY - bandHalfH,
                0f,
                bandCenterY + bandHalfH,
                intArrayOf(
                    Color.TRANSPARENT,
                    withAlpha(0xFF12D6C5.toInt(), (86 * alpha).toInt()),
                    withAlpha(0xFFFF6B81.toInt(), (72 * alpha).toInt()),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.45f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, (bandCenterY - bandHalfH).coerceAtLeast(0f), w, (bandCenterY + bandHalfH).coerceAtMost(h), bandPaint)

            // Dual subtle chromatic edge tints shifting gently with tilt
            val shift = (tiltX * 0.5f + 0.5f).coerceIn(0f, 1f)
            bandPaint.shader = null
            bandPaint.color = withAlpha(0xFF12D6C5.toInt(), (110 * alpha * (0.4f + 0.6f * shift)).toInt())
            val y1 = (phaseSeconds * 110f) % h
            canvas.drawRect(0f, y1, w, y1 + 3f, bandPaint)

            bandPaint.color = withAlpha(0xFFFF6B81.toInt(), (95 * alpha * (0.4f + 0.6f * (1f - shift))).toInt())
            val y2 = ((phaseSeconds * 78f) + h * 0.48f) % h
            canvas.drawRect(0f, y2, w, y2 + 2f, bandPaint)
        }

        private fun drawFallbackGradient(
            canvas: Canvas,
            w: Float,
            h: Float,
            tiltX: Float,
            tiltY: Float,
        ) {
            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                0xFF0A0B14.toInt(),
                0xFF1D1A38.toInt(),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            glowPaint.shader = RadialGradient(
                w * (0.5f + tiltX * 0.2f),
                h * (0.45f + tiltY * 0.2f),
                max(w, h) * 0.65f,
                withAlpha(0xFF5642E6.toInt(), 120),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }

        private fun ensurePhotoLoadedOnRenderThread(config: LiveWallpaperConfig) {
            val key = config.photoCacheKey
            if (key == cachedPhotoKey && cachedPhotoBitmap != null && !cachedPhotoBitmap!!.isRecycled) {
                return
            }

            releaseCachedBitmap()
            cachedPhotoKey = key

            val decoded = try {
                when {
                    !config.photoLocalPath.isNullOrBlank() -> decodeSampledFile(config.photoLocalPath)
                    config.photoDrawableRes != null && config.photoDrawableRes != 0 ->
                        decodeSampledResource(config.photoDrawableRes)
                    else -> {
                        val fallbackRes = CuratedCatalog.starterWallpapers.firstOrNull()?.drawableRes
                        fallbackRes?.let { decodeSampledResource(it) }
                    }
                }
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "OOM decoding live wallpaper photo", oom)
                null
            } catch (t: Throwable) {
                Log.w(TAG, "Failed decoding live wallpaper photo", t)
                null
            }
            cachedPhotoBitmap = decoded
        }

        private fun decodeSampledFile(path: String): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_DIMENSION)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return BitmapFactory.decodeFile(path, opts)
        }

        private fun decodeSampledResource(resId: Int): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, resId, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_DIMENSION)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return BitmapFactory.decodeResource(resources, resId, opts)
        }

        private fun computeInSampleSize(rawW: Int, rawH: Int, maxDim: Int): Int {
            var sample = 1
            while (rawW / sample > maxDim || rawH / sample > maxDim) {
                sample *= 2
            }
            return sample
        }

        private fun releaseCachedBitmap() {
            val old = cachedPhotoBitmap
            cachedPhotoBitmap = null
            cachedPhotoKey = null
            if (old != null && !old.isRecycled) {
                old.recycle()
            }
        }

        private fun withAlpha(color: Int, alpha: Int): Int =
            Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    companion object {
        fun isAlreadyActive(context: Context): Boolean = runCatching {
            val wm = WallpaperManager.getInstance(context)
            val info = wm.wallpaperInfo ?: return@runCatching false
            info.packageName == context.packageName &&
                info.serviceName == TintaLiveWallpaperService::class.java.name
        }.getOrDefault(false)

        fun launchLiveWallpaperPicker(context: Context): Result<Unit> = runCatching {
            val component = ComponentName(context, TintaLiveWallpaperService::class.java)
            val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooserIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(directIntent)
            } catch (_: Throwable) {
                context.startActivity(chooserIntent)
            }
        }
    }
}
