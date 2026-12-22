package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CollectionSummary
import com.example.data.ColorPaletteExtractor
import com.example.data.CropAlignment
import com.example.data.ExportAspectSize
import com.example.data.ExtractedPalette
import com.example.data.LiveWallpaperConfig
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperTarget
import com.example.ui.components.CollectionPickerSheet
import com.example.ui.components.LiveWallpaperSheet
import com.example.ui.components.MultiAspectExportSheet
import com.example.ui.components.SetWallpaperSheet
import com.example.ui.components.TintaModalBottomSheet
import com.example.ui.components.WallpaperEditorPanel
import com.example.ui.components.WallpaperImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperPreviewScreen(
    item: WallpaperItem,
    savedEditConfig: WallpaperEditParams,
    extractedPalette: ExtractedPalette,
    collections: List<CollectionSummary>,
    isDownloading: Boolean,
    isApplying: Boolean,
    isSharing: Boolean,
    isSavingCopy: Boolean,
    isPreparingRemix: Boolean,
    isExpandingToFit: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: (WallpaperEditParams) -> Unit,
    onSaveEditConfig: (WallpaperEditParams) -> Unit,
    onSaveEditedCopy: (WallpaperEditParams) -> Unit,
    onApplyWallpaper: (WallpaperTarget, WallpaperEditParams) -> Unit,
    onOpenSystemWallpaperPicker: (WallpaperEditParams) -> Unit = {},
    isExportingMultiSizes: Boolean = false,
    liveWallpaperConfig: LiveWallpaperConfig = LiveWallpaperConfig(),
    isApplyingLiveWallpaper: Boolean = false,
    onApplyLiveWallpaper: (WallpaperEditParams, LiveWallpaperConfig, Boolean, () -> Unit) -> Unit = { _, _, _, _ -> },
    onExportMultipleSizes: (List<ExportAspectSize>, WallpaperEditParams) -> Unit = { _, _ -> },
    onGenerateVariations: () -> Unit,
    onExpandToFit: () -> Unit,
    onUsePaletteInStudio: (List<String>) -> Unit,
    onToggleInCollection: (String) -> Unit,
    onCreateCollectionWithItem: (String) -> Unit,
    onShare: () -> Unit,
    onUsePrompt: () -> Unit,
    onRemixImage: () -> Unit,
    onColorCopied: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var showAdjustPanel by remember { mutableStateOf(false) }
    var showApplySheet by remember { mutableStateOf(false) }
    var showLiveSheet by remember { mutableStateOf(false) }
    var showMultiExportSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showColorsSheet by remember { mutableStateOf(false) }
    var showCollectionPicker by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var editParams by remember(item.id, savedEditConfig) { mutableStateOf(savedEditConfig) }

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

    fun resetEdits() {
        editParams = WallpaperEditParams()
    }

    val cdDownload = stringResource(R.string.cd_download)
    val cdSetWallpaper = stringResource(R.string.cd_set_wallpaper)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(containerSize) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (containerSize.width <= 0 || containerSize.height <= 0) return@detectTransformGestures
                    val newScale = (editParams.scale * zoom).coerceIn(1f, 3f)
                    val maxX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                    val maxY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                    val currentX = editParams.offsetXFraction * containerSize.width
                    val currentY = editParams.offsetYFraction * containerSize.height
                    val nextX = (currentX + pan.x).coerceIn(-maxX, maxX)
                    val nextY = (currentY + pan.y).coerceIn(-maxY, maxY)
                    editParams = editParams.copy(
                        scale = newScale,
                        offsetXFraction = nextX / containerSize.width.toFloat(),
                        offsetYFraction = nextY / containerSize.height.toFloat(),
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { chromeVisible = !chromeVisible },
    ) {
        // Wallpaper image with live zoom, pan, alignment, rotation, flip, tone filter & blur preview
        WallpaperImage(
            item = item,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            alignment = cropAlignment,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = editParams.scale * if (editParams.flipHorizontal) -1f else 1f
                    scaleY = editParams.scale
                    rotationZ = editParams.rotationDegrees.toFloat()
                    translationX = editParams.offsetXFraction * containerSize.width
                    translationY = editParams.offsetYFraction * containerSize.height
                }
                .then(
                    if (editParams.blurRadius > 0) Modifier.blur(editParams.blurRadius.dp) else Modifier,
                ),
        )

        // Live Dim overlay
        if (editParams.dimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = editParams.dimAlpha)),
            )
        }

        // Live Top Scrim (clock readability)
        if (editParams.topScrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = editParams.topScrimAlpha),
                            0.42f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Live Bottom Scrim (dock readability)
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

        // Live Vignette overlay
        if (editParams.vignette > 0.005f) {
            val vignetteAlpha = (editParams.vignette * 0.85f).coerceIn(0f, 0.85f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.48f to Color.Transparent,
                            1f to Color.Black.copy(alpha = vignetteAlpha),
                            center = Offset.Unspecified,
                        ),
                    ),
            )
        }

        // Top Bar Chrome
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.64f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PreviewCircleIconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tag = "preview_back_button",
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                PreviewCircleIconButton(
                    onClick = { showAdjustPanel = !showAdjustPanel },
                    contentDescription = stringResource(R.string.cd_adjust_wallpaper),
                    tag = "toggle_adjust_button",
                    highlighted = showAdjustPanel || editParams.isModified,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = if (showAdjustPanel || editParams.isModified) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = { showColorsSheet = true },
                    contentDescription = "Grab wallpaper colors",
                    tag = "preview_grab_colors_button",
                    highlighted = showColorsSheet,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = if (showColorsSheet) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = { showLiveSheet = true },
                    contentDescription = "Configure Live & Parallax",
                    tag = "preview_live_motion_button",
                    highlighted = showLiveSheet,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MotionPhotosOn,
                        contentDescription = null,
                        tint = if (showLiveSheet) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = { showInfoSheet = true },
                    contentDescription = "Wallpaper details",
                    tag = "preview_info_button",
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = { if (!isSharing) onShare() },
                    contentDescription = stringResource(R.string.cd_share),
                    tag = "preview_share_button",
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Bottom Controls + Optional Dim/Blur Sliders Panel
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                AnimatedVisibility(visible = showAdjustPanel) {
                    WallpaperEditorPanel(
                        params = editParams,
                        isSavingCopy = isSavingCopy,
                        onParamsChange = { editParams = it },
                        onSaveConfig = { onSaveEditConfig(editParams) },
                        onSaveCopy = { onSaveEditedCopy(editParams) },
                        onReset = { resetEdits() },
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }

                if (!showAdjustPanel && editParams.isModified) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Start)
                            .padding(bottom = 8.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { resetEdits() }
                            .testTag("reset_edits_pill"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Reset framing & edits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${item.style} · ${item.aspectRatio} · ${item.resolution}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }
                    PreviewCircleIconButton(
                        onClick = onToggleFavorite,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tag = "preview_favorite_button",
                    ) {
                        Icon(
                            imageVector = if (item.isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Outlined.FavoriteBorder
                            },
                            contentDescription = null,
                            tint = if (item.isFavorite) Color(0xFFFF6B81) else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { if (!isDownloading) onDownload(editParams) },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = cdDownload }
                            .testTag("download_button"),
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDownloading) "Saving…" else "Download",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Button(
                        onClick = { showApplySheet = true },
                        enabled = !isApplying,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF13121A),
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .semantics { contentDescription = cdSetWallpaper }
                            .testTag("set_wallpaper_button"),
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                color = Color(0xFF13121A),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Wallpaper,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isApplying) "Applying…" else "Set Wallpaper",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showApplySheet) {
        SetWallpaperSheet(
            isApplying = isApplying,
            onSelectTarget = { target -> onApplyWallpaper(target, editParams) },
            onOpenSystemPicker = { onOpenSystemWallpaperPicker(editParams) },
            onSetAsLiveParallax = { showLiveSheet = true },
            onExportMultiSizes = { showMultiExportSheet = true },
            onDismiss = { showApplySheet = false },
        )
    }

    if (showLiveSheet) {
        LiveWallpaperSheet(
            wallpaper = item,
            editParams = editParams,
            currentConfig = liveWallpaperConfig,
            isApplying = isApplyingLiveWallpaper,
            onApply = { updatedConfig, openSystemPicker ->
                onApplyLiveWallpaper(editParams, updatedConfig, openSystemPicker) {
                    showLiveSheet = false
                }
            },
            onDismiss = { showLiveSheet = false },
        )
    }

    if (showMultiExportSheet) {
        MultiAspectExportSheet(
            title = item.title,
            isExporting = isExportingMultiSizes,
            onExportSizes = { sizes ->
                onExportMultipleSizes(sizes, editParams)
                showMultiExportSheet = false
            },
            onDismiss = { showMultiExportSheet = false },
        )
    }

    if (showInfoSheet) {
        TintaModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val dims = if (item.width > 0 && item.height > 0) " · ${item.width}×${item.height}" else ""
                Text(
                    text = "${item.style} · ${item.aspectRatio} · ${item.resolution}$dims",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "PROMPT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = item.prompt,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                if (extractedPalette.dominantColors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "DOMINANT PALETTE (TAP TO COPY HEX)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        extractedPalette.dominantColors.forEach { argb ->
                            val hex = ColorPaletteExtractor.colorToHex(argb)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("hex", hex))
                                        onColorCopied(hex)
                                    }
                                    .testTag("palette_swatch_$hex"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    CircleShape,
                                                ),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = hex,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (extractedPalette.dominantColors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                showInfoSheet = false
                                onUsePaletteInStudio(
                                    extractedPalette.dominantColors.map { ColorPaletteExtractor.colorToHex(it) },
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("use_palette_procedural_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Gradient,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Use Colors in Design",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        showInfoSheet = false
                        onRemixImage()
                    },
                    enabled = !isPreparingRemix,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remix_image_button"),
                ) {
                    if (isPreparingRemix) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPreparingRemix) "Preparing Image…" else "Remix This Image",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        showInfoSheet = false
                        onExpandToFit()
                    },
                    enabled = !isExpandingToFit,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expand_to_fit_button"),
                ) {
                    if (isExpandingToFit) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FitScreen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isExpandingToFit) "Expanding Canvas…" else "Expand to Fit (9:16 Outpaint)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        showInfoSheet = false
                        onGenerateVariations()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_variations_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Collections,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Generate Variations (2 Takes)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        showInfoSheet = false
                        onUsePrompt()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_prompt_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Use Prompt in Studio",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        showInfoSheet = false
                        showCollectionPicker = true
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_to_collection_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = stringResource(R.string.cd_add_to_collection),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save to Collection",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    if (showColorsSheet) {
        TintaModalBottomSheet(
            onDismissRequest = { showColorsSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Wallpaper Colors",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap any swatch to copy its hex code, or load all tones into the Design tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (extractedPalette.dominantColors.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Extracting palette…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val swatchColors = extractedPalette.dominantColors.map { Color(it) }
                    val gradientColors = if (swatchColors.size >= 2) swatchColors else listOf(swatchColors.first(), swatchColors.first())
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(gradientColors)),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        extractedPalette.dominantColors.forEach { argb ->
                            val hex = ColorPaletteExtractor.colorToHex(argb)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("hex", hex))
                                        onColorCopied(hex)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb))
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    CircleShape,
                                                ),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = hex,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = {
                            showColorsSheet = false
                            onUsePaletteInStudio(
                                extractedPalette.dominantColors.map { ColorPaletteExtractor.colorToHex(it) },
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_use_colors_in_design_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Gradient,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Use Colors in Design View",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showCollectionPicker) {
        CollectionPickerSheet(
            item = item,
            collections = collections,
            onToggleInCollection = onToggleInCollection,
            onCreateCollection = onCreateCollectionWithItem,
            onDismiss = { showCollectionPicker = false },
        )
    }
}

@Composable
private fun PreviewCircleIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    tag: String,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .semantics { this.contentDescription = contentDescription }
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (highlighted) Color.White else Color.Black.copy(alpha = 0.45f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
