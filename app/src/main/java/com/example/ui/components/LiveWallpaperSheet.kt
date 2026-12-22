package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CropAlignment
import com.example.data.LiveWallpaperConfig
import com.example.data.MotionAxis
import com.example.data.ParallaxEffect
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.live.TintaLiveWallpaperService
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveWallpaperSheet(
    wallpaper: WallpaperItem,
    editParams: WallpaperEditParams,
    currentConfig: LiveWallpaperConfig,
    isApplying: Boolean,
    onApply: (LiveWallpaperConfig, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isAlreadyActive = remember(context) { TintaLiveWallpaperService.isAlreadyActive(context) }

    var selectedEffect by remember(wallpaper.id, currentConfig.effect) {
        mutableStateOf(currentConfig.effect)
    }
    var selectedAxis by remember(wallpaper.id, currentConfig.motionAxis) {
        mutableStateOf(currentConfig.motionAxis)
    }
    var depthStrength by remember(wallpaper.id, currentConfig.depthStrength) {
        mutableFloatStateOf(currentConfig.depthStrength.coerceIn(0.1f, 1f))
    }
    var motionSpeed by remember(wallpaper.id, currentConfig.motionSpeed) {
        mutableFloatStateOf(currentConfig.motionSpeed.coerceIn(0.2f, 1.8f))
    }
    var overlayIntensity by remember(wallpaper.id, currentConfig.overlayIntensity) {
        mutableFloatStateOf(currentConfig.overlayIntensity.coerceIn(0f, 1f))
    }
    var invertTilt by remember(wallpaper.id, currentConfig.invertTilt) {
        mutableStateOf(currentConfig.invertTilt)
    }
    var subtleOffsetScroll by remember(wallpaper.id, currentConfig.subtleOffsetScroll) {
        mutableStateOf(currentConfig.subtleOffsetScroll)
    }
    var pauseOnBatterySaver by remember(wallpaper.id, currentConfig.pauseOnBatterySaver) {
        mutableStateOf(currentConfig.pauseOnBatterySaver)
    }

    fun buildConfig(): LiveWallpaperConfig = LiveWallpaperConfig(
        effect = selectedEffect,
        motionAxis = selectedAxis,
        photoWallpaperId = wallpaper.id,
        photoLocalPath = wallpaper.localPath,
        photoDrawableRes = wallpaper.drawableRes,
        photoTitle = wallpaper.title,
        depthStrength = depthStrength,
        motionSpeed = motionSpeed,
        overlayIntensity = overlayIntensity,
        invertTilt = invertTilt,
        pauseOnBatterySaver = pauseOnBatterySaver,
        subtleOffsetScroll = subtleOffsetScroll,
    )

    TintaModalBottomSheet(
        onDismissRequest = { if (!isApplying) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            // Header locked to the opened wallpaper
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.MotionPhotosOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live & Parallax",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val editNote = if (editParams.isModified) " · Edits included" else ""
                    Text(
                        text = "${wallpaper.title}$editNote",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive live preview stage mirroring TintaLiveWallpaperService math
            LiveParallaxInteractivePreview(
                wallpaper = wallpaper,
                editParams = editParams,
                effect = selectedEffect,
                axis = selectedAxis,
                depthStrength = depthStrength,
                motionSpeed = motionSpeed,
                overlayIntensity = overlayIntensity,
                invertTilt = invertTilt,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Effect selection
            Text(
                text = "PARALLAX EFFECT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ParallaxEffect.entries.forEach { effect ->
                    KromellFilterPill(
                        selected = selectedEffect == effect,
                        label = effect.label,
                        onClick = { selectedEffect = effect },
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("live_effect_${effect.name.lowercase()}"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = selectedEffect.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Motion direction / axis
            Text(
                text = "MOTION DIRECTION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            KromellPillSegmentedRow(
                options = MotionAxis.entries,
                selected = selectedAxis,
                label = { it.label },
                tagFor = { "live_axis_${it.name.lowercase()}" },
                onSelect = { selectedAxis = it },
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = selectedAxis.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Tuning sliders card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    LiveTuningSlider(
                        label = "Depth",
                        valueText = "${(depthStrength * 100).roundToInt()}%",
                        value = depthStrength,
                        valueRange = 0.1f..1f,
                        onValueChange = { depthStrength = it },
                        testTag = "live_depth_slider",
                    )

                    LiveTuningSlider(
                        label = "Speed",
                        valueText = String.format(Locale.US, "%.1f×", motionSpeed),
                        value = motionSpeed,
                        valueRange = 0.2f..1.8f,
                        onValueChange = { motionSpeed = it },
                        testTag = "live_speed_slider",
                    )

                    AnimatedVisibility(visible = selectedEffect.supportsOverlayIntensity) {
                        LiveTuningSlider(
                            label = "Glow",
                            valueText = "${(overlayIntensity * 100).roundToInt()}%",
                            value = overlayIntensity,
                            valueRange = 0f..1f,
                            onValueChange = { overlayIntensity = it },
                            testTag = "live_overlay_slider",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Behavior switches
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    AnimatedVisibility(visible = selectedAxis.usesSensors) {
                        LiveToggleRow(
                            icon = Icons.Outlined.SwapHoriz,
                            title = "Invert Tilt Direction",
                            subtitle = "Switches between window depth & floating motion",
                            checked = invertTilt,
                            onCheckedChange = { invertTilt = it },
                            testTag = "live_invert_tilt_switch",
                        )
                    }

                    LiveToggleRow(
                        icon = Icons.Outlined.ViewCarousel,
                        title = "Home Page Scroll",
                        subtitle = "Gently pans when swiping launcher pages",
                        checked = subtleOffsetScroll,
                        onCheckedChange = { subtleOffsetScroll = it },
                        testTag = "live_scroll_parallax_switch",
                    )

                    LiveToggleRow(
                        icon = Icons.Outlined.BatterySaver,
                        title = "Pause on Battery Saver",
                        subtitle = "Stops sensors & motion when low power is on",
                        checked = pauseOnBatterySaver,
                        onCheckedChange = { pauseOnBatterySaver = it },
                        testTag = "live_battery_saver_switch",
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Runs safely on a low-CPU background thread (capped at 30 FPS) and pauses automatically when the screen is off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (isAlreadyActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = { onApply(buildConfig(), true) },
                        enabled = !isApplying,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_open_system_preview_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onApply(buildConfig(), false) },
                        enabled = !isApplying,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("apply_live_wallpaper_button"),
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Updating…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text("Update Live", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            } else {
                Button(
                    onClick = { onApply(buildConfig(), true) },
                    enabled = !isApplying,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apply_live_wallpaper_button"),
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preparing Live Wallpaper…", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MotionPhotosOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply Live Wallpaper", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveParallaxInteractivePreview(
    wallpaper: WallpaperItem,
    editParams: WallpaperEditParams,
    effect: ParallaxEffect,
    axis: MotionAxis,
    depthStrength: Float,
    motionSpeed: Float,
    overlayIntensity: Float,
    invertTilt: Boolean,
    modifier: Modifier = Modifier,
) {
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var manualTiltX by remember { mutableFloatStateOf(0f) }
    var manualTiltY by remember { mutableFloatStateOf(0f) }
    var phaseSeconds by remember { mutableFloatStateOf(0f) }

    // Drive continuous preview motion matching TintaLiveWallpaperService speed
    LaunchedEffect(motionSpeed, effect, axis, isDragging) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phaseSeconds = (phaseSeconds + dt * motionSpeed) % 3600f
                    if (!isDragging) {
                        // Gentle spring back toward center when finger releases
                        val settle = (dt * 4.5f).coerceIn(0f, 1f)
                        manualTiltX += (0f - manualTiltX) * settle
                        manualTiltY += (0f - manualTiltY) * settle
                    }
                }
                lastNanos = nanos
            }
        }
    }

    val sign = if (invertTilt) -1f else 1f
    val autoTiltX = sin(phaseSeconds * 0.85f) * 0.55f
    val autoTiltY = cos(phaseSeconds * 0.62f) * 0.42f

    val activeTiltX = when (axis) {
        MotionAxis.BOTH, MotionAxis.HORIZONTAL -> {
            val raw = if (isDragging || kotlin.math.abs(manualTiltX) > 0.02f) manualTiltX else autoTiltX
            (raw * sign).coerceIn(-1f, 1f)
        }
        MotionAxis.VERTICAL, MotionAxis.AUTO_ONLY -> 0f
    }
    val activeTiltY = when (axis) {
        MotionAxis.BOTH, MotionAxis.VERTICAL -> {
            val raw = if (isDragging || kotlin.math.abs(manualTiltY) > 0.02f) manualTiltY else autoTiltY
            (raw * sign).coerceIn(-1f, 1f)
        }
        MotionAxis.HORIZONTAL, MotionAxis.AUTO_ONLY -> 0f
    }

    val (overscanExtra, zoomPulse, displayX, displayY) = when (effect) {
        ParallaxEffect.GYRO_DEPTH -> Quad(
            0.14f * depthStrength,
            1f,
            activeTiltX,
            activeTiltY,
        )
        ParallaxEffect.CINEMATIC_3D -> Quad(
            0.18f * depthStrength,
            1f + (0.045f * depthStrength) * (sin(phaseSeconds * 0.72f) * 0.5f + 0.5f),
            (activeTiltX + 0.16f * sin(phaseSeconds * 0.45f)).coerceIn(-1f, 1f),
            (activeTiltY + 0.12f * cos(phaseSeconds * 0.38f)).coerceIn(-1f, 1f),
        )
        ParallaxEffect.HOLO_PRISM -> Quad(
            0.15f * depthStrength,
            1f + 0.018f * depthStrength * sin(phaseSeconds * 0.9f),
            activeTiltX,
            activeTiltY,
        )
        ParallaxEffect.SOFT_DRIFT -> Quad(
            0.18f * depthStrength,
            1f + (0.055f * depthStrength) * (sin(phaseSeconds * 0.31f + 1.1f) * 0.5f + 0.5f),
            (sin(phaseSeconds * 0.36f) * 0.45f + activeTiltX * 0.55f).coerceIn(-1f, 1f),
            (cos(phaseSeconds * 0.27f) * 0.35f + activeTiltY * 0.55f).coerceIn(-1f, 1f),
        )
        ParallaxEffect.CHROMATIC_WAVE -> Quad(
            0.15f * depthStrength,
            1f,
            (activeTiltX + 0.08f * sin(phaseSeconds * 1.4f)).coerceIn(-1f, 1f),
            activeTiltY,
        )
    }

    val colorFilter = remember(
        editParams.brightness,
        editParams.contrast,
        editParams.saturation,
        editParams.warmth,
    ) {
        val hasToneShift = kotlin.math.abs(editParams.brightness) > 0.005f ||
            kotlin.math.abs(editParams.contrast - 1f) > 0.01f ||
            kotlin.math.abs(editParams.saturation - 1f) > 0.01f ||
            kotlin.math.abs(editParams.warmth) > 0.005f
        if (hasToneShift) ColorFilter.colorMatrix(ColorMatrix(editParams.toColorMatrixArray())) else null
    }
    val cropAlignment = when (editParams.cropAlignment) {
        CropAlignment.TOP -> Alignment.TopCenter
        CropAlignment.CENTER -> Alignment.Center
        CropAlignment.BOTTOM -> Alignment.BottomCenter
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Black,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .width(174.dp)
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(26.dp))
            .onSizeChanged { previewSize = it }
            .pointerInput(axis) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val w = previewSize.width.coerceAtLeast(1).toFloat()
                        val h = previewSize.height.coerceAtLeast(1).toFloat()
                        manualTiltX = (manualTiltX + (dragAmount.x / (w * 0.45f))).coerceIn(-1f, 1f)
                        manualTiltY = (manualTiltY + (dragAmount.y / (h * 0.45f))).coerceIn(-1f, 1f)
                    },
                )
            }
            .testTag("live_interactive_preview"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val scaleFactor = (1.03f + overscanExtra) * zoomPulse
            val maxShiftX = ((scaleFactor - 1f) * previewSize.width * 0.46f).coerceAtLeast(0f)
            val maxShiftY = ((scaleFactor - 1f) * previewSize.height * 0.46f).coerceAtLeast(0f)

            WallpaperImage(
                item = wallpaper,
                contentDescription = wallpaper.title,
                contentScale = ContentScale.Crop,
                alignment = cropAlignment,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scaleFactor * editParams.scale * if (editParams.flipHorizontal) -1f else 1f
                        scaleY = scaleFactor * editParams.scale
                        rotationZ = editParams.rotationDegrees.toFloat()
                        translationX = (displayX * maxShiftX).coerceIn(-maxShiftX, maxShiftX)
                        translationY = (displayY * maxShiftY).coerceIn(-maxShiftY, maxShiftY)
                    }
                    .then(
                        if (editParams.blurRadius > 0) Modifier.blur(editParams.blurRadius.dp) else Modifier,
                    ),
            )

            // Match WallpaperPreviewScreen dim / scrim overlays
            if (editParams.dimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = editParams.dimAlpha)),
                )
            }
            if (editParams.topScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = editParams.topScrimAlpha),
                                0.42f to Color.Transparent,
                            ),
                        ),
                )
            }
            if (editParams.bottomScrimAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.62f to Color.Transparent,
                                1f to Color.Black.copy(alpha = editParams.bottomScrimAlpha),
                            ),
                        ),
                )
            }

            // Effect-specific optical overlay matching TintaLiveWallpaperService
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val alpha = overlayIntensity.coerceIn(0f, 1f)
                when (effect) {
                    ParallaxEffect.CINEMATIC_3D -> if (alpha > 0.01f) {
                        val lx = w * (0.5f + activeTiltX * 0.35f + 0.16f * sin(phaseSeconds * 0.55f))
                        val ly = h * (0.28f + activeTiltY * 0.25f + 0.08f * cos(phaseSeconds * 0.45f))
                        drawRect(
                            brush = Brush.radialGradient(
                                0f to Color(0xFFFFD8A8).copy(alpha = 0.28f * alpha),
                                0.48f to Color(0xFF5642E6).copy(alpha = 0.17f * alpha),
                                1f to Color.Transparent,
                                center = Offset(lx, ly),
                                radius = max(w, h) * 0.72f,
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                0.52f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.49f * alpha),
                                center = Offset(w * 0.5f, h * 0.5f),
                                radius = max(w, h) * 0.72f,
                            ),
                        )
                    }
                    ParallaxEffect.HOLO_PRISM -> if (alpha > 0.01f) {
                        val t = phaseSeconds * 0.9f
                        val sx = activeTiltX * w * 0.32f + sin(t) * w * 0.18f
                        val sy = activeTiltY * h * 0.24f + cos(t * 0.8f) * h * 0.14f
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.Transparent,
                                0.28f to Color(0xFF5642E6).copy(alpha = 0.36f * alpha),
                                0.52f to Color(0xFF12D6C5).copy(alpha = 0.38f * alpha),
                                0.74f to Color(0xFFFF7EB3).copy(alpha = 0.34f * alpha),
                                1f to Color.Transparent,
                                start = Offset(sx - w * 0.3f, sy),
                                end = Offset(sx + w * 1.1f, sy + h * 0.85f),
                            ),
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                0f to Color.White.copy(alpha = 0.26f * alpha),
                                1f to Color.Transparent,
                                center = Offset(w * (0.5f - activeTiltX * 0.42f), h * (0.38f - activeTiltY * 0.32f)),
                                radius = max(w, h) * 0.52f,
                            ),
                        )
                    }
                    ParallaxEffect.CHROMATIC_WAVE -> if (alpha > 0.01f) {
                        val bandCenterY = ((phaseSeconds * 0.18f) % 1.4f - 0.2f) * h + activeTiltY * h * 0.08f
                        val bandHalfH = h * 0.14f
                        val topY = (bandCenterY - bandHalfH).coerceAtLeast(0f)
                        val botY = (bandCenterY + bandHalfH).coerceAtMost(h)
                        if (botY > topY) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to Color(0xFF12D6C5).copy(alpha = 0.34f * alpha),
                                    0.6f to Color(0xFFFF6B81).copy(alpha = 0.28f * alpha),
                                    1f to Color.Transparent,
                                    startY = bandCenterY - bandHalfH,
                                    endY = bandCenterY + bandHalfH,
                                ),
                                topLeft = Offset(0f, topY),
                                size = Size(w, botY - topY),
                            )
                        }
                        val shift = (activeTiltX * 0.5f + 0.5f).coerceIn(0f, 1f)
                        val y1 = (phaseSeconds * 110f) % h
                        drawRect(
                            color = Color(0xFF12D6C5).copy(alpha = 0.43f * alpha * (0.4f + 0.6f * shift)),
                            topLeft = Offset(0f, y1),
                            size = Size(w, 3f),
                        )
                        val y2 = ((phaseSeconds * 78f) + h * 0.48f) % h
                        drawRect(
                            color = Color(0xFFFF6B81).copy(alpha = 0.37f * alpha * (0.4f + 0.6f * (1f - shift))),
                            topLeft = Offset(0f, y2),
                            size = Size(w, 2f),
                        )
                    }
                    else -> Unit
                }
            }

            // Minimal lock-screen clock hint to judge contrast & legibility
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp),
            ) {
                Text(
                    text = "09:41",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1).sp,
                )
            }

            // Interactive drag hint chip
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.52f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TouchApp,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isDragging) "Tilting…" else if (axis == MotionAxis.AUTO_ONLY) "Auto Motion" else "Drag to tilt",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

private data class Quad(
    val overscanExtra: Float,
    val zoomPulse: Float,
    val displayX: Float,
    val displayY: Float,
)

@Composable
private fun LiveTuningSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(50.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .testTag(testTag),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp),
        )
    }
}

@Composable
private fun LiveToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
