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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CollectionSummary
import com.example.data.ColorPaletteExtractor
import com.example.data.CropAlignment
import com.example.data.ExtractedPalette
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperTarget
import com.example.ui.components.CollectionPickerSheet
import com.example.ui.components.MaterialYouSystemPreviewOverlay
import com.example.ui.components.SafeZoneGuidesOverlay
import com.example.ui.components.SetWallpaperSheet
import com.example.ui.components.WallpaperEditorPanel
import com.example.ui.components.WallpaperImage
import com.example.ui.theme.OutfitFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PreviewOverlayMode {
    NONE,
    LOCK,
    HOME,
    SYSTEM,
}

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

    var overlayMode by remember { mutableStateOf(PreviewOverlayMode.NONE) }
    var showSafeGuides by remember { mutableStateOf(false) }
    var showAdjustPanel by remember { mutableStateOf(false) }
    var showApplySheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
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

    val timeLabel = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateLabel = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date()) }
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

        // Lock Screen Clock Preview
        AnimatedVisibility(
            visible = overlayMode == PreviewOverlayMode.LOCK,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.36f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.32f),
                            ),
                        ),
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Text(
                        text = timeLabel,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 84.sp,
                        letterSpacing = (-2).sp,
                        color = Color.White,
                    )
                }
            }
        }

        // Home Screen Launcher Icon Grid Preview
        AnimatedVisibility(
            visible = overlayMode == PreviewOverlayMode.HOME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            HomeScreenPreviewOverlay()
        }

        // Material You System Accent Preview
        AnimatedVisibility(
            visible = overlayMode == PreviewOverlayMode.SYSTEM,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            MaterialYouSystemPreviewOverlay(palette = extractedPalette)
        }

        // Punch-Hole & Safe-Zone Framing Guides
        AnimatedVisibility(
            visible = showSafeGuides,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            SafeZoneGuidesOverlay()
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
                    onClick = {
                        overlayMode = if (overlayMode == PreviewOverlayMode.LOCK) {
                            PreviewOverlayMode.NONE
                        } else {
                            PreviewOverlayMode.LOCK
                        }
                    },
                    contentDescription = stringResource(R.string.cd_toggle_lock_preview),
                    tag = "toggle_lock_preview_button",
                    highlighted = overlayMode == PreviewOverlayMode.LOCK,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LockClock,
                        contentDescription = null,
                        tint = if (overlayMode == PreviewOverlayMode.LOCK) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = {
                        overlayMode = if (overlayMode == PreviewOverlayMode.HOME) {
                            PreviewOverlayMode.NONE
                        } else {
                            PreviewOverlayMode.HOME
                        }
                    },
                    contentDescription = stringResource(R.string.cd_toggle_home_preview),
                    tag = "toggle_home_preview_button",
                    highlighted = overlayMode == PreviewOverlayMode.HOME,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        tint = if (overlayMode == PreviewOverlayMode.HOME) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = {
                        overlayMode = if (overlayMode == PreviewOverlayMode.SYSTEM) {
                            PreviewOverlayMode.NONE
                        } else {
                            PreviewOverlayMode.SYSTEM
                        }
                    },
                    contentDescription = stringResource(R.string.cd_toggle_system_preview),
                    tag = "toggle_system_preview_button",
                    highlighted = overlayMode == PreviewOverlayMode.SYSTEM,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = if (overlayMode == PreviewOverlayMode.SYSTEM) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                PreviewCircleIconButton(
                    onClick = { showSafeGuides = !showSafeGuides },
                    contentDescription = stringResource(R.string.cd_toggle_safe_guides),
                    tag = "toggle_safe_guides_button",
                    highlighted = showSafeGuides,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GridOn,
                        contentDescription = null,
                        tint = if (showSafeGuides) Color(0xFF13121A) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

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
                        showSafeGuides = showSafeGuides,
                        onToggleSafeGuides = { showSafeGuides = !showSafeGuides },
                        onParamsChange = { editParams = it },
                        onSaveConfig = { onSaveEditConfig(editParams) },
                        onSaveCopy = { onSaveEditedCopy(editParams) },
                        onReset = { resetEdits() },
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }

                if (!showAdjustPanel && editParams.isModified) {
                    Surface(
                        onClick = { resetEdits() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .align(Alignment.Start)
                            .padding(bottom = 10.dp)
                            .heightIn(min = 48.dp)
                            .testTag("reset_edits_pill"),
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
                    Surface(
                        onClick = { if (!isDownloading) onDownload(editParams) },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .semantics { contentDescription = cdDownload }
                            .testTag("download_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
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
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isDownloading) "Saving…" else "Download",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }

                    Button(
                        onClick = { showApplySheet = true },
                        enabled = !isApplying,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF13121A),
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(54.dp)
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
            onDismiss = { showApplySheet = false },
        )
    }

    if (showInfoSheet) {
        val infoSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = infoSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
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
                            Surface(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("hex", hex))
                                    onColorCopied(hex)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("palette_swatch_$hex"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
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
                    if (extractedPalette.dominantColors.size >= 2) {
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
                                .height(48.dp)
                                .testTag("use_palette_procedural_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Gradient,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Design Gradient from These Colors",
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
                        .height(52.dp)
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
                        .height(52.dp)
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
                        .height(52.dp)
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
                        .height(52.dp)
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
                        .height(52.dp)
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
private fun HomeScreenPreviewOverlay() {
    val gridApps = listOf(
        listOf(
            "Photos" to Icons.Outlined.PhotoLibrary,
            "Music" to Icons.Outlined.MusicNote,
            "Mail" to Icons.Outlined.MailOutline,
            "Clock" to Icons.Outlined.Schedule,
        ),
        listOf(
            "Browser" to Icons.Outlined.Public,
            "Settings" to Icons.Outlined.Settings,
            "Apps" to Icons.Outlined.Apps,
            "Camera" to Icons.Outlined.CameraAlt,
        ),
    )
    val dockApps = listOf(
        Icons.Outlined.Phone,
        Icons.Outlined.ChatBubbleOutline,
        Icons.Outlined.Public,
        Icons.Outlined.CameraAlt,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Launcher Search Pill
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.24f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search apps…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }

        Spacer(modifier = Modifier.height(34.dp))

        // App Grid Rows
        gridApps.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                row.forEach { (label, icon) ->
                    LauncherAppMock(label = label, icon = icon)
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        // Dock Row positioned above bottom preview buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 110.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            dockApps.forEach { icon ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                    modifier = Modifier.size(54.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherAppMock(
    label: String,
    icon: ImageVector,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier.size(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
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
