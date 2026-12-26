package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.example.data.CropAlignment
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperEditRenderer
import com.example.data.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Saved non-destructive edit presets keyed by wallpaper id. Grid/cover/spotlight images read this
 * so saved edits appear immediately everywhere a wallpaper is rendered.
 */
val LocalWallpaperEditConfigs = compositionLocalOf<Map<String, WallpaperEditParams>> { emptyMap() }

/**
 * Renders a wallpaper image so pixel-level edits (rotation/flip-before-crop, tone ColorMatrix,
 * OLED black crush, Gaussian-matched blur) match the exported bitmap from WallpaperDeviceHelper.
 */
@Composable
fun EditedWallpaperImage(
    item: WallpaperItem,
    editParams: WallpaperEditParams,
    contentDescription: String,
    modifier: Modifier = Modifier,
    extraScale: Float = 1f,
    extraTranslationX: Float = 0f,
    extraTranslationY: Float = 0f,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val needsPixelPipeline = WallpaperEditRenderer.needsPixelPreviewBitmap(editParams)

    val cropAlignment = when (editParams.cropAlignment) {
        CropAlignment.TOP -> Alignment.TopCenter
        CropAlignment.CENTER -> Alignment.Center
        CropAlignment.BOTTOM -> Alignment.BottomCenter
    }

    val colorFilter = remember(
        editParams.brightness,
        editParams.contrast,
        editParams.saturation,
        editParams.warmth,
    ) {
        if (WallpaperEditRenderer.needsColorMatrix(editParams)) {
            ColorFilter.colorMatrix(ColorMatrix(editParams.toColorMatrixArray()))
        } else {
            null
        }
    }

    val maxPreviewSide = remember(resources) {
        val metrics = resources.displayMetrics
        val displayLongest = max(metrics.widthPixels, metrics.heightPixels)
        max(displayLongest, WallpaperEditRenderer.PREVIEW_MAX_DIMENSION).coerceAtMost(3200)
    }

    // Load the base bitmap at native/display resolution lazily only when pixel processing is needed
    val basePreviewBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = item.id,
        key2 = item.localPath,
        key3 = needsPixelPipeline,
    ) {
        if (!needsPixelPipeline) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            decodePreviewBaseBitmap(context, item, maxPreviewSide)
        }
    }

    // Keep the previous rendered frame visible while the updated slider value computes
    var processedPreviewBitmap by remember(item.id, item.localPath) {
        mutableStateOf<Bitmap?>(null)
    }
    val latestParams by rememberUpdatedState(editParams)
    val renderTrigger = remember(item.id, item.localPath) {
        Channel<Unit>(Channel.CONFLATED)
    }

    LaunchedEffect(
        basePreviewBitmap,
        needsPixelPipeline,
        editParams.rotationDegrees,
        editParams.flipHorizontal,
        editParams.brightness,
        editParams.contrast,
        editParams.saturation,
        editParams.warmth,
        editParams.oledBlackBoost,
        editParams.blurRadius,
        editParams.sharpness,
        editParams.deband,
    ) {
        if (!needsPixelPipeline) {
            processedPreviewBitmap = null
            return@LaunchedEffect
        }
        if (basePreviewBitmap != null) {
            renderTrigger.trySend(Unit)
        }
    }

    LaunchedEffect(basePreviewBitmap, item.id, item.localPath) {
        val base = basePreviewBitmap ?: return@LaunchedEffect
        for (ignored in renderTrigger) {
            val snapshot = latestParams
            if (!WallpaperEditRenderer.needsPixelPreviewBitmap(snapshot)) {
                processedPreviewBitmap = null
                continue
            }
            val rendered = withContext(Dispatchers.Default) {
                WallpaperEditRenderer.processPreviewBitmap(base, snapshot)
            }
            if (WallpaperEditRenderer.needsPixelPreviewBitmap(latestParams)) {
                processedPreviewBitmap = rendered
            } else if (rendered !== base && !rendered.isRecycled) {
                rendered.recycle()
            }
        }
    }

    val activeProcessed = if (needsPixelPipeline) processedPreviewBitmap else null

    if (activeProcessed != null) {
        Image(
            bitmap = activeProcessed.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alignment = cropAlignment,
            filterQuality = FilterQuality.High,
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = editParams.scale * extraScale
                    scaleY = editParams.scale * extraScale
                    translationX = extraTranslationX
                    translationY = extraTranslationY
                },
        )
    } else {
        WallpaperImageBase(
            item = item,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alignment = cropAlignment,
            colorFilter = colorFilter,
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = editParams.scale * extraScale * if (editParams.flipHorizontal) -1f else 1f
                    scaleY = editParams.scale * extraScale
                    rotationZ = editParams.rotationDegrees.toFloat()
                    translationX = extraTranslationX
                    translationY = extraTranslationY
                }
                .then(
                    if (editParams.blurRadius > 0) Modifier.blur(editParams.blurRadius.dp) else Modifier,
                ),
        )
    }
}

/**
 * Draws dim, top/bottom scrims, vignette, and film grain using the exact same parameters and
 * layer order as WallpaperEditRenderer.processBitmapForWallpaper.
 */
@Composable
fun WallpaperEditOverlays(
    editParams: WallpaperEditParams,
    modifier: Modifier = Modifier,
) {
    val maxGrainBrush = remember(editParams.grain > 0.005f) {
        if (editParams.grain > 0.005f) {
            val tile = WallpaperEditRenderer.createMaxGrainTileBitmap()
            ShaderBrush(BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
        } else {
            null
        }
    }

    if (editParams.dimAlpha > 0.005f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = WallpaperEditRenderer.clampedDimAlpha(editParams.dimAlpha))),
        )
    }

    if (editParams.topScrimAlpha > 0.005f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = WallpaperEditRenderer.clampedScrimAlpha(editParams.topScrimAlpha)),
                        WallpaperEditRenderer.TOP_SCRIM_END_FRACTION to Color.Transparent,
                    ),
                ),
        )
    }

    if (editParams.bottomScrimAlpha > 0.005f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        WallpaperEditRenderer.BOTTOM_SCRIM_START_FRACTION to Color.Transparent,
                        1f to Color.Black.copy(alpha = WallpaperEditRenderer.clampedScrimAlpha(editParams.bottomScrimAlpha)),
                    ),
                ),
        )
    }

    if (editParams.vignette > 0.005f) {
        val vignetteAlpha = WallpaperEditRenderer.effectiveVignetteAlpha(editParams.vignette)
        Canvas(modifier = modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = WallpaperEditRenderer.vignetteRadius(w, h)
            drawRect(
                brush = Brush.radialGradient(
                    0f to Color.Transparent,
                    WallpaperEditRenderer.VIGNETTE_INNER_STOP to Color.Transparent,
                    1f to Color.Black.copy(alpha = vignetteAlpha),
                    center = Offset(w / 2f, h / 2f),
                    radius = radius,
                ),
            )
        }
    }

    if (editParams.grain > 0.005f && maxGrainBrush != null) {
        val normalizedAlpha = (editParams.grain / WallpaperEditRenderer.MAX_GRAIN).coerceIn(0f, 1f)
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(brush = maxGrainBrush, alpha = normalizedAlpha)
        }
    }
}

private fun decodePreviewBaseBitmap(
    context: android.content.Context,
    item: WallpaperItem,
    maxSide: Int = WallpaperEditRenderer.PREVIEW_MAX_DIMENSION,
): Bitmap? {
    return runCatching {
        when {
            !item.localPath.isNullOrBlank() && File(item.localPath).exists() -> {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(item.localPath, bounds)
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
                }
                val decoded = BitmapFactory.decodeFile(item.localPath, opts) ?: return@runCatching null
                val scaled = WallpaperEditRenderer.downscaleForPreview(decoded, maxSide)
                if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()
                scaled
            }
            item.drawableRes != null && item.drawableRes != 0 -> {
                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                    inScaled = false
                }
                BitmapFactory.decodeResource(context.resources, item.drawableRes, bounds)
                val opts = BitmapFactory.Options().apply {
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
                }
                val decoded = BitmapFactory.decodeResource(context.resources, item.drawableRes, opts)
                    ?: return@runCatching null
                val scaled = WallpaperEditRenderer.downscaleForPreview(decoded, maxSide)
                if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()
                scaled
            }
            else -> null
        }
    }.getOrNull()
}

private fun computeInSampleSize(rawW: Int, rawH: Int, maxSide: Int): Int {
    val longest = max(rawW, rawH)
    var sample = 1
    while (longest / (sample * 2) >= maxSide) {
        sample *= 2
    }
    return sample
}
