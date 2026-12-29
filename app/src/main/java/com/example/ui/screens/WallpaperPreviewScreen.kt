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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import com.example.data.CustomEditorLook
import com.example.data.EditorHistoryState
import com.example.data.ExportAspectSize
import com.example.data.ExtractedPalette
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperTarget
import com.example.ui.components.CollectionPickerSheet
import com.example.ui.components.EditedWallpaperImage
import com.example.ui.components.MultiAspectExportSheet
import com.example.ui.components.SetWallpaperSheet
import com.example.ui.components.TintaModalBottomSheet
import com.example.ui.components.WallpaperEditOverlays
import com.example.ui.components.WallpaperEditorPanel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperPreviewScreen(
    item: WallpaperItem,
    items: List<WallpaperItem>,
    savedEditConfigs: Map<String, WallpaperEditParams>,
    extractedPalette: ExtractedPalette,
    collections: List<CollectionSummary>,
    onPageChanged: (WallpaperItem) -> Unit,
    customLooks: List<CustomEditorLook> = emptyList(),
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
    onSaveCustomLook: (String, WallpaperEditParams) -> Unit = { _, _ -> },
    onDeleteCustomLook: (String) -> Unit = {},
    onApplyLookToCollection: (String, String, CustomEditorLook) -> Unit = { _, _, _ -> },
    onApplyWallpaper: (WallpaperTarget, WallpaperEditParams) -> Unit,
    onOpenSystemWallpaperPicker: (WallpaperEditParams) -> Unit = {},
    isExportingMultiSizes: Boolean = false,
    onExportMultipleSizes: (List<ExportAspectSize>, WallpaperEditParams) -> Unit = { _, _ -> },
    onGenerateVariations: () -> Unit,
    onExpandToFit: () -> Unit,
    onUsePaletteInStudio: (List<String>) -> Unit,
    onToggleInCollection: (String) -> Unit,
    onRemoveFromCollection: (String) -> Unit,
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
    var showMultiExportSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showColorsSheet by remember { mutableStateOf(false) }
    var showCollectionPicker by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val pagerItems = remember(items, item.id) {
        if (items.any { it.id == item.id }) items else listOf(item)
    }
    val initialPage = remember(item.id) {
        pagerItems.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { pagerItems.size },
    )
    val editParamsByItem = remember { mutableStateMapOf<String, WallpaperEditParams>() }
    val activeItem by remember(pagerState, pagerItems) {
        derivedStateOf { pagerItems.getOrNull(pagerState.currentPage) ?: item }
    }
    val savedEditConfig = savedEditConfigs[activeItem.id] ?: WallpaperEditParams()
    val editParams = editParamsByItem[activeItem.id] ?: savedEditConfig
    var editHistory by remember(activeItem.id) { mutableStateOf(EditorHistoryState()) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    val displayedParams = if (isComparingOriginal) WallpaperEditParams() else editParams

    LaunchedEffect(item.id, pagerItems) {
        val targetIndex = pagerItems.indexOfFirst { it.id == item.id }
        if (targetIndex >= 0 && pagerState.currentPage != targetIndex) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    LaunchedEffect(pagerState, pagerItems) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            val pageItem = pagerItems.getOrNull(page) ?: return@collect
            isComparingOriginal = false
            showInfoSheet = false
            showCollectionPicker = false
            onPageChanged(pageItem)
        }
    }

    fun updateActiveParams(next: WallpaperEditParams) {
        editParamsByItem[activeItem.id] = next
    }

    fun applyDiscreteEdit(next: WallpaperEditParams) {
        editHistory = editHistory.push(previous = editParams, next = next)
        updateActiveParams(next)
    }

    fun resetEdits() {
        applyDiscreteEdit(WallpaperEditParams())
    }

    fun performUndo() {
        val (restored, nextHistory) = editHistory.undo(editParams)
        updateActiveParams(restored)
        editHistory = nextHistory
    }

    fun performRedo() {
        val (restored, nextHistory) = editHistory.redo(editParams)
        updateActiveParams(restored)
        editHistory = nextHistory
    }

    val cdDownload = stringResource(R.string.cd_download)
    val cdSetWallpaper = stringResource(R.string.cd_set_wallpaper)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = editParams.scale <= 1.001f && !isComparingOriginal,
            beyondViewportPageCount = 1,
            key = { page -> pagerItems.getOrNull(page)?.id ?: page },
        ) { page ->
            val pageItem = pagerItems.getOrNull(page) ?: return@HorizontalPager
            val pageSaved = savedEditConfigs[pageItem.id] ?: WallpaperEditParams()
            val pageParams = editParamsByItem[pageItem.id] ?: pageSaved
            val pageDisplayedParams = if (pageItem.id == activeItem.id && isComparingOriginal) {
                WallpaperEditParams()
            } else {
                pageParams
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pageItem.id, containerSize) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                val base = editParamsByItem[pageItem.id]
                                    ?: savedEditConfigs[pageItem.id]
                                    ?: WallpaperEditParams()
                                val shouldHandle = pressedCount >= 2 || base.scale > 1.001f
                                if (shouldHandle && containerSize.width > 0 && containerSize.height > 0) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val newScale = (base.scale * zoom).coerceIn(1f, 3f)
                                    val maxX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                    val maxY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                    val currentX = base.offsetXFraction * containerSize.width
                                    val currentY = base.offsetYFraction * containerSize.height
                                    val zoomOffsetX = if (zoom != 1f) {
                                        (containerSize.width / 2f - centroid.x) * (newScale / base.scale - 1f)
                                    } else {
                                        0f
                                    }
                                    val zoomOffsetY = if (zoom != 1f) {
                                        (containerSize.height / 2f - centroid.y) * (newScale / base.scale - 1f)
                                    } else {
                                        0f
                                    }
                                    val nextX = (currentX + pan.x + zoomOffsetX).coerceIn(-maxX, maxX)
                                    val nextY = (currentY + pan.y + zoomOffsetY).coerceIn(-maxY, maxY)
                                    editParamsByItem[pageItem.id] = base.copy(
                                        scale = newScale,
                                        offsetXFraction = nextX / containerSize.width.toFloat(),
                                        offsetYFraction = nextY / containerSize.height.toFloat(),
                                    )
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { chromeVisible = !chromeVisible },
            ) {
                EditedWallpaperImage(
                    item = pageItem,
                    editParams = pageDisplayedParams,
                    contentDescription = pageItem.title,
                    extraTranslationX = pageDisplayedParams.offsetXFraction * containerSize.width,
                    extraTranslationY = pageDisplayedParams.offsetYFraction * containerSize.height,
                )
                WallpaperEditOverlays(editParams = pageDisplayedParams)
            }
        }

        // Floating indicator while holding Before/After compare
        AnimatedVisibility(
            visible = isComparingOriginal,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.76f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f)),
                modifier = Modifier.testTag("comparing_original_badge"),
            ) {
                Text(
                    text = "ORIGINAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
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
                if (editParams.isModified) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isComparingOriginal) Color.White else Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            isComparingOriginal = true
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                isComparingOriginal = false
                                            }
                                        },
                                    )
                                }
                                .testTag("hold_compare_pill"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Compare,
                                    contentDescription = "Hold to compare original",
                                    tint = if (isComparingOriginal) Color(0xFF13121A) else Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hold to compare",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isComparingOriginal) Color(0xFF13121A) else Color.White,
                                )
                            }
                        }

                        if (!showAdjustPanel) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { resetEdits() }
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
                                        text = "Reset",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeItem.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${activeItem.style} · ${activeItem.aspectRatio} · ${activeItem.resolution}",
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
                            imageVector = if (activeItem.isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Outlined.FavoriteBorder
                            },
                            contentDescription = null,
                            tint = if (activeItem.isFavorite) Color(0xFFFF6B81) else Color.White,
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

    if (showAdjustPanel) {
        WallpaperEditorPanel(
            params = editParams,
            customLooks = customLooks,
            collections = collections,
            canUndo = editHistory.canUndo,
            canRedo = editHistory.canRedo,
            isSavingCopy = isSavingCopy,
            onParamsChange = ::updateActiveParams,
            onDiscreteParamsChange = ::applyDiscreteEdit,
            onSliderDragStart = { editHistory = editHistory.beginGesture(editParams) },
            onSliderDragFinish = { editHistory = editHistory.commitGesture(editParams) },
            onUndo = ::performUndo,
            onRedo = ::performRedo,
            onSaveLook = { name -> onSaveCustomLook(name, editParams) },
            onDeleteLook = onDeleteCustomLook,
            onApplyLookToCollection = onApplyLookToCollection,
            onSaveConfig = { onSaveEditConfig(editParams) },
            onSaveCopy = { onSaveEditedCopy(editParams) },
            onReset = { resetEdits() },
            onDismiss = { showAdjustPanel = false },
        )
    }

    if (showApplySheet) {
        SetWallpaperSheet(
            isApplying = isApplying,
            onSelectTarget = { target -> onApplyWallpaper(target, editParams) },
            onOpenSystemPicker = { onOpenSystemWallpaperPicker(editParams) },
            onExportMultiSizes = { showMultiExportSheet = true },
            onDismiss = { showApplySheet = false },
        )
    }

    if (showMultiExportSheet) {
        MultiAspectExportSheet(
            title = activeItem.title,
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
                    text = activeItem.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val dims = if (activeItem.width > 0 && activeItem.height > 0) " · ${activeItem.width}×${activeItem.height}" else ""
                Text(
                    text = "${activeItem.style} · ${activeItem.aspectRatio} · ${activeItem.resolution}$dims",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (activeItem.isDailyFresh) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (activeItem.isFavorite) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = if (activeItem.isFavorite) {
                                "AI Rotation · Kept forever"
                            } else {
                                "AI Rotation · Favorite to keep"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeItem.isFavorite) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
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
                        text = activeItem.prompt,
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
                val memberships = collections.filter { activeItem.id in it.wallpaperIds }
                if (memberships.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "IN COLLECTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    memberships.forEach { col ->
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onRemoveFromCollection(col.id) },
                            shape = CircleShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remove_from_collection_${col.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkRemove,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Remove from ${col.name}",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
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
                    .verticalScroll(rememberScrollState())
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
            item = activeItem,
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
