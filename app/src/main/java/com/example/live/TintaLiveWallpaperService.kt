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
import android.graphics.Path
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
import com.example.data.LiveWallpaperMode
import com.example.data.LiveWallpaperPreferencesRepository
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
private const val ANIMATED_FRAME_INTERVAL_MS = 38L // ~26 FPS: silky & cool on battery
private const val PARALLAX_FRAME_INTERVAL_MS = 32L // ~30 FPS only while moving
private const val MAX_PHOTO_DIMENSION = 1600
private const val DEAD_ZONE_EPSILON = 0.0025f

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

        // Sensor calibration baseline so phone held at natural viewing angle centers smoothly
        private var hasSensorBaseline: Boolean = false
        private var baselinePitch: Float = 0f
        private var baselineRoll: Float = 0f
        private val rotationMatrix = FloatArray(9)
        private val orientationAngles = FloatArray(3)
        private var activeSensor: Sensor? = null
        private var sensorRegistered: Boolean = false

        // Pre-allocated drawing primitives (zero per-frame GC churn)
        private val bgPaint = Paint(Paint.DITHER_FLAG)
        private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val wavePath = Path()
        private val drawMatrix = Matrix()

        // Cached photo bitmap (touched strictly on renderThread)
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

            // Observe Live Wallpaper config updates without blocking main or render threads
            serviceScope.launch {
                val repo = LiveWallpaperPreferencesRepository(applicationContext)
                repo.configFlow.collectLatest { newConfig ->
                    activeConfig = newConfig
                    hasSensorBaseline = false
                    updateSensorRegistration()
                    renderHandler?.post {
                        ensurePhotoLoadedOnRenderThread(newConfig)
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
                handler.post {
                    releaseCachedBitmap()
                }
            } else {
                releaseCachedBitmap()
            }
            runCatching { thread?.quitSafely() }
            renderHandler = null
            renderThread = null
            super.onDestroy()
        }

        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null || !isVisibleState || !activeConfig.parallaxEnabled) return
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
                    targetTiltX = ((roll - baselineRoll) / 0.35f).coerceIn(-1f, 1f)
                    targetTiltY = ((pitch - baselinePitch) / 0.35f).coerceIn(-1f, 1f)
                    // Gently recenter baseline over time so holding at a new posture stays natural
                    baselineRoll += (roll - baselineRoll) * 0.008f
                    baselinePitch += (pitch - baselinePitch) * 0.008f
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val gx = event.values.getOrNull(0) ?: return
                    val gy = event.values.getOrNull(1) ?: return
                    targetTiltX = (-gx / 6.5f).coerceIn(-1f, 1f)
                    targetTiltY = ((gy - 5.0f) / 6.5f).coerceIn(-1f, 1f)
                }
            }

            if (activeConfig.mode == LiveWallpaperMode.PARALLAX_PHOTO &&
                !isPausedForBatterySaver() &&
                !drawScheduled &&
                (abs(targetTiltX - smoothTiltX) > DEAD_ZONE_EPSILON || abs(targetTiltY - smoothTiltY) > DEAD_ZONE_EPSILON)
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
                activeConfig.parallaxEnabled &&
                activeConfig.parallaxStrength > 0.01f &&
                !isPausedForBatterySaver()

            if (!shouldListen) {
                unregisterSensor()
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
            if (isDestroyed || !isVisibleState || !isSurfaceReady) return
            if (drawScheduled) return
            drawScheduled = true
            handler.postDelayed(drawRunnable, 16L)
        }

        private fun scheduleNextFrameIfNeeded() {
            val handler = renderHandler ?: return
            if (isDestroyed || !isVisibleState || !isSurfaceReady || drawScheduled) return
            if (isPausedForBatterySaver()) return

            val config = activeConfig
            val needsMoreTilt = config.parallaxEnabled &&
                (abs(targetTiltX - smoothTiltX) > DEAD_ZONE_EPSILON ||
                    abs(targetTiltY - smoothTiltY) > DEAD_ZONE_EPSILON)

            when (config.mode) {
                LiveWallpaperMode.PARALLAX_PHOTO -> {
                    if (needsMoreTilt) {
                        drawScheduled = true
                        handler.postDelayed(drawRunnable, PARALLAX_FRAME_INTERVAL_MS)
                    }
                }
                LiveWallpaperMode.DEPTH_CINEMATIC,
                LiveWallpaperMode.HOLO_PRISM,
                LiveWallpaperMode.GLITCH_WAVE,
                LiveWallpaperMode.AURORA,
                LiveWallpaperMode.MESH_GRADIENT,
                LiveWallpaperMode.SOLAR_HALO,
                -> {
                    drawScheduled = true
                    handler.postDelayed(drawRunnable, ANIMATED_FRAME_INTERVAL_MS)
                }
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

            if (!isPausedForBatterySaver()) {
                val smoothing = 0.16f
                smoothTiltX += (targetTiltX - smoothTiltX) * smoothing
                smoothTiltY += (targetTiltY - smoothTiltY) * smoothing
                if (activeConfig.mode != LiveWallpaperMode.PARALLAX_PHOTO) {
                    phaseSeconds = (phaseSeconds + dt * activeConfig.animationSpeed) % 3600f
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
                    drawFrame(canvas, activeConfig)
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
            val strength = if (config.parallaxEnabled) config.parallaxStrength.coerceIn(0f, 1f) else 0f
            val scrollShift = if (config.subtleOffsetScroll) (homeOffsetX - 0.5f) * 2f else 0f
            val combinedX = (smoothTiltX * strength + scrollShift * 0.25f).coerceIn(-1f, 1f)
            val combinedY = (smoothTiltY * strength).coerceIn(-1f, 1f)

            when (config.mode) {
                LiveWallpaperMode.PARALLAX_PHOTO -> {
                    val bmp = cachedPhotoBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        drawParallaxPhoto(canvas, bmp, w, h, combinedX, combinedY, strength)
                    } else {
                        drawAuroraFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                    }
                }
                LiveWallpaperMode.DEPTH_CINEMATIC -> {
                    val bmp = cachedPhotoBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        drawCinematicDepthPhoto(canvas, bmp, w, h, combinedX, combinedY, strength)
                    } else {
                        drawMeshFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                    }
                }
                LiveWallpaperMode.HOLO_PRISM -> {
                    val bmp = cachedPhotoBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        drawHoloPrismPhoto(canvas, bmp, w, h, combinedX, combinedY, strength)
                    } else {
                        drawHoloPrismFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                    }
                }
                LiveWallpaperMode.GLITCH_WAVE -> {
                    val bmp = cachedPhotoBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        drawGlitchWavePhoto(canvas, bmp, w, h, combinedX, combinedY, strength)
                    } else {
                        drawSolarHaloFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                    }
                }
                LiveWallpaperMode.AURORA -> {
                    drawAuroraFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                }
                LiveWallpaperMode.MESH_GRADIENT -> {
                    drawMeshFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                }
                LiveWallpaperMode.SOLAR_HALO -> {
                    drawSolarHaloFrame(canvas, w, h, config.parsedColors(), combinedX, combinedY)
                }
            }
        }

        private fun drawCinematicDepthPhoto(
            canvas: Canvas,
            bitmap: Bitmap,
            viewW: Float,
            viewH: Float,
            tiltX: Float,
            tiltY: Float,
            strength: Float,
        ) {
            canvas.drawColor(Color.BLACK)
            val bw = bitmap.width.toFloat().coerceAtLeast(1f)
            val bh = bitmap.height.toFloat().coerceAtLeast(1f)

            val pulse = 1.0f + 0.025f * sin(phaseSeconds * 0.8f)
            val overscan = (1.06f + (0.12f * strength)) * pulse
            val baseScale = max(viewW / bw, viewH / bh) * overscan

            val drawnW = bw * baseScale
            val drawnH = bh * baseScale
            val maxShiftX = ((drawnW - viewW) * 0.55f).coerceAtLeast(0f)
            val maxShiftY = ((drawnH - viewH) * 0.55f).coerceAtLeast(0f)

            val left = (viewW - drawnW) * 0.5f + (tiltX * maxShiftX * 1.2f).coerceIn(-maxShiftX, maxShiftX)
            val top = (viewH - drawnH) * 0.5f + (tiltY * maxShiftY * 1.2f).coerceIn(-maxShiftY, maxShiftY)

            drawMatrix.reset()
            drawMatrix.postScale(baseScale, baseScale)
            drawMatrix.postTranslate(left, top)
            canvas.drawBitmap(bitmap, drawMatrix, bitmapPaint)

            val glowColor = withAlpha(0xFF5642E6.toInt(), 50)
            glowPaint.shader = RadialGradient(
                viewW * (0.5f + tiltX * 0.4f),
                viewH * (0.3f + tiltY * 0.4f),
                max(viewW, viewH) * 0.7f,
                intArrayOf(glowColor, Color.TRANSPARENT),
                floatArrayOf(0.2f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, viewW, viewH, glowPaint)
        }

        private fun drawHoloPrismPhoto(
            canvas: Canvas,
            bitmap: Bitmap,
            viewW: Float,
            viewH: Float,
            tiltX: Float,
            tiltY: Float,
            strength: Float,
        ) {
            drawParallaxPhoto(canvas, bitmap, viewW, viewH, tiltX, tiltY, strength)
            val t = phaseSeconds * 1.2f
            val px = tiltX * viewW * 0.2f
            val py = tiltY * viewH * 0.2f
            val irisColor = if ((sin(t) * 0.5f + 0.5f) > 0.5f) 0xFFFF6B81.toInt() else 0xFF12A89D.toInt()

            glowPaint.shader = RadialGradient(
                viewW * 0.5f + px,
                viewH * 0.5f + py,
                max(viewW, viewH) * 0.65f,
                intArrayOf(withAlpha(irisColor, 75), withAlpha(0xFF5642E6.toInt(), 45), Color.TRANSPARENT),
                floatArrayOf(0.15f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, viewW, viewH, glowPaint)
        }

        private fun drawHoloPrismFrame(
            canvas: Canvas,
            w: Float,
            h: Float,
            colors: List<Int>,
            tiltX: Float,
            tiltY: Float,
        ) {
            val c0 = colors.getOrElse(0) { 0xFF080B14.toInt() }
            val c1 = colors.getOrElse(1) { 0xFFFF6B81.toInt() }
            val c2 = colors.getOrElse(2) { 0xFF12A89D.toInt() }

            canvas.drawColor(c0)
            val t = phaseSeconds * 0.9f
            val cx = w * (0.5f + 0.25f * sin(t)) + tiltX * w * 0.1f
            val cy = h * (0.5f + 0.25f * cos(t * 0.8f)) + tiltY * h * 0.1f

            glowPaint.shader = RadialGradient(
                cx, cy, max(w, h) * 0.75f,
                intArrayOf(withAlpha(c1, 130), withAlpha(c2, 100), Color.TRANSPARENT),
                floatArrayOf(0.2f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }

        private fun drawGlitchWavePhoto(
            canvas: Canvas,
            bitmap: Bitmap,
            viewW: Float,
            viewH: Float,
            tiltX: Float,
            tiltY: Float,
            strength: Float,
        ) {
            drawParallaxPhoto(canvas, bitmap, viewW, viewH, tiltX, tiltY, strength)
            val scanY = (phaseSeconds * 140f) % viewH
            bgPaint.shader = null
            bgPaint.color = withAlpha(0xFF12A89D.toInt(), 65)
            canvas.drawRect(0f, scanY, viewW, scanY + 3f, bgPaint)
        }

        private fun drawParallaxPhoto(
            canvas: Canvas,
            bitmap: Bitmap,
            viewW: Float,
            viewH: Float,
            tiltX: Float,
            tiltY: Float,
            strength: Float,
        ) {
            canvas.drawColor(Color.BLACK)
            val bw = bitmap.width.toFloat().coerceAtLeast(1f)
            val bh = bitmap.height.toFloat().coerceAtLeast(1f)

            // Overscan strictly covers max translation so black borders never appear
            val overscan = 1.0f + (0.08f * strength.coerceIn(0.15f, 1f)) + 0.03f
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

        private fun drawAuroraFrame(
            canvas: Canvas,
            w: Float,
            h: Float,
            colors: List<Int>,
            tiltX: Float,
            tiltY: Float,
        ) {
            val c0 = colors.getOrElse(0) { 0xFF070A12.toInt() }
            val c1 = colors.getOrElse(1) { 0xFF5642E6.toInt() }
            val c2 = colors.getOrElse(2) { 0xFF12A89D.toInt() }
            val c3 = colors.getOrElse(3) { 0xFFE06C4F.toInt() }

            bgPaint.shader = LinearGradient(0f, 0f, w * 0.2f, h, c0, darken(c0, 0.35f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bgPaint)

            val t = phaseSeconds * 0.45f
            val px = tiltX * w * 0.08f
            val py = tiltY * h * 0.05f

            val ribColors = intArrayOf(c1, c2, c3)
            for (i in ribColors.indices) {
                val baseY = h * (0.28f + i * 0.17f) + py * (i + 1) * 0.45f
                val amp = h * (0.045f + i * 0.012f)
                val phase = t + i * 1.9f
                val color = ribColors[i]

                // Soft glowing band above the wave
                glowPaint.shader = RadialGradient(
                    w * (0.5f + 0.32f * sin(phase * 0.6f)) + px,
                    baseY,
                    max(w, h) * 0.56f,
                    withAlpha(color, 135),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, glowPaint)

                wavePath.reset()
                wavePath.moveTo(0f, h)
                val steps = 16
                for (s in 0..steps) {
                    val frac = s.toFloat() / steps
                    val x = frac * w
                    val y = baseY +
                        sin(frac * PI.toFloat() * 2f + phase) * amp +
                        cos(frac * PI.toFloat() * 3f - phase * 0.6f) * (amp * 0.35f)
                    wavePath.lineTo(x, y)
                }
                wavePath.lineTo(w, h)
                wavePath.close()

                wavePaint.shader = LinearGradient(
                    0f, baseY - amp, 0f, h,
                    withAlpha(color, 95),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawPath(wavePath, wavePaint)
            }
        }

        private fun drawMeshFrame(
            canvas: Canvas,
            w: Float,
            h: Float,
            colors: List<Int>,
            tiltX: Float,
            tiltY: Float,
        ) {
            val base = colors.firstOrNull() ?: 0xFF0E0D18.toInt()
            canvas.drawColor(base)

            val t = phaseSeconds * 0.38f
            val maxDim = max(w, h)
            val centers = arrayOf(
                floatArrayOf(0.25f + 0.22f * sin(t), 0.28f + 0.16f * cos(t * 0.8f)),
                floatArrayOf(0.78f + 0.18f * cos(t * 0.9f), 0.42f + 0.20f * sin(t * 0.7f)),
                floatArrayOf(0.45f + 0.24f * sin(t * 0.6f + 2.1f), 0.76f + 0.14f * cos(t * 1.1f)),
                floatArrayOf(0.18f + 0.20f * cos(t * 0.7f + 4.0f), 0.72f + 0.15f * sin(t * 0.9f)),
            )

            for (i in centers.indices) {
                val color = colors[i % colors.size]
                val cx = centers[i][0] * w + tiltX * w * (0.05f + i * 0.015f)
                val cy = centers[i][1] * h + tiltY * h * (0.04f + i * 0.01f)
                val radius = maxDim * (0.62f + 0.08f * sin(t + i))
                glowPaint.shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(withAlpha(color, 210), withAlpha(color, 95), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, glowPaint)
            }
        }

        private fun drawSolarHaloFrame(
            canvas: Canvas,
            w: Float,
            h: Float,
            colors: List<Int>,
            tiltX: Float,
            tiltY: Float,
        ) {
            val bg = darken(colors.getOrElse(0) { 0xFF06060A.toInt() }, 0.35f)
            val primary = colors.getOrElse(1) { 0xFF5642E6.toInt() }
            val secondary = colors.getOrElse(2) { 0xFFE06C4F.toInt() }
            val accent = colors.getOrElse(3) { 0xFF12A89D.toInt() }

            canvas.drawColor(bg)

            val t = phaseSeconds * 0.5f
            val orbRadius = minOf(w, h) * 0.30f
            val cx = w * 0.5f + tiltX * w * 0.07f + sin(t * 0.4f) * w * 0.02f
            val cy = h * 0.48f + tiltY * h * 0.05f + cos(t * 0.35f) * h * 0.018f

            // Outer ambient halo
            glowPaint.shader = RadialGradient(
                cx + cos(t) * orbRadius * 0.18f,
                cy + sin(t) * orbRadius * 0.18f,
                orbRadius * 2.4f,
                intArrayOf(withAlpha(primary, 175), withAlpha(secondary, 95), Color.TRANSPARENT),
                floatArrayOf(0.28f, 0.56f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)

            // Secondary drifting sheen
            glowPaint.shader = RadialGradient(
                cx - sin(t * 0.8f) * orbRadius * 0.55f,
                cy + cos(t * 0.8f) * orbRadius * 0.45f,
                orbRadius * 1.45f,
                withAlpha(accent, 145),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(cx, cy, orbRadius * 1.45f, glowPaint)

            // Crisp obsidian eclipse core
            bgPaint.shader = null
            bgPaint.color = Color.rgb(6, 6, 10)
            canvas.drawCircle(cx, cy, orbRadius * 0.90f, bgPaint)
        }

        private fun ensurePhotoLoadedOnRenderThread(config: LiveWallpaperConfig) {
            if (config.mode != LiveWallpaperMode.PARALLAX_PHOTO) {
                if (cachedPhotoBitmap != null) {
                    releaseCachedBitmap()
                }
                return
            }

            val key = "${config.photoLocalPath.orEmpty()}|${config.photoDrawableRes ?: 0}"
            if (key == cachedPhotoKey && cachedPhotoBitmap != null && !cachedPhotoBitmap!!.isRecycled) {
                return
            }

            releaseCachedBitmap()
            cachedPhotoKey = key

            val decoded = try {
                when {
                    !config.photoLocalPath.isNullOrBlank() -> decodeSampledFile(config.photoLocalPath)
                    config.photoDrawableRes != null -> decodeSampledResource(config.photoDrawableRes)
                    else -> {
                        val fallbackRes = CuratedCatalog.starterWallpapers.firstOrNull()?.drawableRes
                        fallbackRes?.let { decodeSampledResource(it) }
                    }
                }
            } catch (oom: OutOfMemoryError) {
                Log.e(TAG, "OOM decoding parallax photo, falling back to Aurora", oom)
                null
            } catch (t: Throwable) {
                Log.w(TAG, "Failed decoding parallax photo, falling back to Aurora", t)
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

        private fun darken(color: Int, factor: Float): Int = Color.rgb(
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255),
        )
    }

    companion object {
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
