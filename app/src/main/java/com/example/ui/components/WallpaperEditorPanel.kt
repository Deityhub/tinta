package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CollectionSummary
import com.example.data.CropAlignment
import com.example.data.CustomEditorLook
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperFilterPreset
import kotlin.math.roundToInt

private enum class EditorTab(val label: String) {
    PRESETS("Presets"),
    TONE("Tone"),
    SCREEN("Screen"),
    FRAME("Frame"),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WallpaperEditorPanel(
    params: WallpaperEditParams,
    customLooks: List<CustomEditorLook>,
    collections: List<CollectionSummary>,
    canUndo: Boolean,
    canRedo: Boolean,
    isSavingCopy: Boolean,
    onParamsChange: (WallpaperEditParams) -> Unit,
    onDiscreteParamsChange: (WallpaperEditParams) -> Unit,
    onSliderDragStart: () -> Unit,
    onSliderDragFinish: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSaveLook: (String) -> Unit,
    onDeleteLook: (String) -> Unit,
    onApplyLookToCollection: (String, String, CustomEditorLook) -> Unit,
    onSaveConfig: () -> Unit,
    onSaveCopy: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(EditorTab.PRESETS) }
    var showSaveLookDialog by remember { mutableStateOf(false) }
    var managingLook by remember { mutableStateOf<CustomEditorLook?>(null) }
    val panelMaxHeight = TintaSheetDefaults.maxHeight()
    val editorTabContentMaxHeight = (panelMaxHeight - 240.dp).coerceAtLeast(160.dp)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Black.copy(alpha = 0.80f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = panelMaxHeight)
            .testTag("adjust_panel"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Header row: title + Undo/Redo + Reset + Save + Copy
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Editor",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("editor_undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo edit",
                        tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.30f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("editor_redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo edit",
                        tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.30f),
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (params.isModified) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("reset_edits_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset edits",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Tab selector segmented pill
            TintaPillSegmentedRow(
                options = EditorTab.entries,
                selected = activeTab,
                label = { it.label },
                tagFor = { "editor_tab_${it.name.lowercase()}" },
                onSelect = { activeTab = it },
                trackColor = Color.White.copy(alpha = 0.12f),
                selectedContainerColor = Color.White,
                selectedContentColor = Color(0xFF13121A),
                unselectedContentColor = Color.White.copy(alpha = 0.86f),
            )

            Spacer(modifier = Modifier.height(8.dp))

            when (activeTab) {
                EditorTab.PRESETS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = editorTabContentMaxHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WallpaperFilterPreset.entries.forEach { preset ->
                                val isSelected = params.presetName == preset.name
                                TintaFilterPill(
                                    selected = isSelected,
                                    label = preset.label,
                                    onClick = { onDiscreteParamsChange(params.withPreset(preset)) },
                                    selectedContainerColor = Color.White,
                                    selectedContentColor = Color(0xFF13121A),
                                    unselectedContainerColor = Color.White.copy(alpha = 0.15f),
                                    unselectedContentColor = Color.White,
                                    modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
                                )
                            }
                        }

                        if (customLooks.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                customLooks.forEach { look ->
                                    val isSelected = params.presetName == look.presetKey
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.18f),
                                        border = if (isSelected) null else BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .combinedClickable(
                                                onClick = { onDiscreteParamsChange(params.withCustomLook(look)) },
                                                onLongClick = { managingLook = look },
                                            )
                                            .testTag("custom_look_${look.id}"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BookmarkBorder,
                                                contentDescription = null,
                                                tint = if (isSelected) Color(0xFF13121A) else Color.White.copy(alpha = 0.9f),
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = look.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isSelected) Color(0xFF13121A) else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Long-press a saved look to apply it to a collection or delete it.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f),
                            )
                        }
                    }
                }
                EditorTab.TONE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = editorTabContentMaxHeight)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple("OLED Off", 0f, 0f),
                                Triple("Subtle OLED", 0.12f, 0.15f),
                                Triple("Deep Black", 0.24f, 0.28f),
                                Triple("True Night", 0.36f, 0.42f),
                            ).forEach { (label, boost, vig) ->
                                val active = kotlin.math.abs(params.oledBlackBoost - boost) < 0.03f
                                TintaFilterPill(
                                    selected = active,
                                    label = label,
                                    onClick = {
                                        onDiscreteParamsChange(
                                            params.copy(
                                                oledBlackBoost = boost,
                                                vignette = maxOf(params.vignette, vig).let { if (boost == 0f) 0f else it },
                                                presetName = "CUSTOM",
                                            ),
                                        )
                                    },
                                    selectedContainerColor = Color.White,
                                    selectedContentColor = Color(0xFF13121A),
                                    unselectedContainerColor = Color.White.copy(alpha = 0.14f),
                                    unselectedContentColor = Color.White,
                                    modifier = Modifier.testTag("oled_quick_${label.lowercase().replace(' ', '_')}"),
                                )
                            }
                        }
                        EditorSliderRow(
                            label = "Bright",
                            valueText = "${(params.brightness * 100).roundToInt()}",
                            value = params.brightness,
                            range = -0.35f..0.35f,
                            tag = "brightness_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(brightness = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Contrast",
                            valueText = "${(params.contrast * 100).roundToInt()}%",
                            value = params.contrast,
                            range = 0.6f..1.6f,
                            tag = "contrast_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(contrast = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Saturate",
                            valueText = "${(params.saturation * 100).roundToInt()}%",
                            value = params.saturation,
                            range = 0f..1.8f,
                            tag = "saturation_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(saturation = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Warmth",
                            valueText = "${(params.warmth * 100).roundToInt()}",
                            value = params.warmth,
                            range = -0.4f..0.4f,
                            tag = "warmth_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(warmth = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "OLED",
                            valueText = "${(params.oledBlackBoost * 100).roundToInt()}%",
                            value = params.oledBlackBoost,
                            range = 0f..0.4f,
                            tag = "oled_boost_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(oledBlackBoost = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Vignette",
                            valueText = "${(params.vignette * 100).roundToInt()}%",
                            value = params.vignette,
                            range = 0f..0.8f,
                            tag = "vignette_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(vignette = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Grain",
                            valueText = "${(params.grain * 100).roundToInt()}%",
                            value = params.grain,
                            range = 0f..0.4f,
                            tag = "grain_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(grain = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Sharp",
                            valueText = "${(params.sharpness * 100).roundToInt()}%",
                            value = params.sharpness,
                            range = 0f..1f,
                            tag = "sharpness_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(sharpness = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Deband",
                            valueText = "${(params.deband * 100).roundToInt()}%",
                            value = params.deband,
                            range = 0f..1f,
                            tag = "deband_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(deband = it, presetName = "CUSTOM"))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                    }
                }
                EditorTab.SCREEN -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = editorTabContentMaxHeight)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                Triple("Clear", 0f, 0f),
                                Triple("Clock Safe", 0.42f, 0f),
                                Triple("Icon Safe", 0f, 0.42f),
                                Triple("Both", 0.38f, 0.38f),
                            ).forEach { (label, topA, botA) ->
                                val active = kotlin.math.abs(params.topScrimAlpha - topA) < 0.03f &&
                                    kotlin.math.abs(params.bottomScrimAlpha - botA) < 0.03f
                                TintaFilterPill(
                                    selected = active,
                                    label = label,
                                    onClick = {
                                        onDiscreteParamsChange(
                                            params.copy(
                                                topScrimAlpha = topA,
                                                bottomScrimAlpha = botA,
                                            ),
                                        )
                                    },
                                    selectedContainerColor = Color.White,
                                    selectedContentColor = Color(0xFF13121A),
                                    unselectedContainerColor = Color.White.copy(alpha = 0.14f),
                                    unselectedContentColor = Color.White,
                                    modifier = Modifier.testTag("scrim_quick_${label.lowercase().replace(' ', '_')}"),
                                )
                            }
                        }
                        EditorSliderRow(
                            label = "Dim",
                            valueText = "${(params.dimAlpha * 100).roundToInt()}%",
                            value = params.dimAlpha,
                            range = 0f..0.6f,
                            tag = "dim_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(dimAlpha = it))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Blur",
                            valueText = "${params.blurRadius}",
                            value = params.blurRadius.toFloat(),
                            range = 0f..25f,
                            tag = "blur_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(blurRadius = it.roundToInt()))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Clock",
                            valueText = "${(params.topScrimAlpha * 100).roundToInt()}%",
                            value = params.topScrimAlpha,
                            range = 0f..0.65f,
                            tag = "top_scrim_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(topScrimAlpha = it))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                        EditorSliderRow(
                            label = "Dock",
                            valueText = "${(params.bottomScrimAlpha * 100).roundToInt()}%",
                            value = params.bottomScrimAlpha,
                            range = 0f..0.65f,
                            tag = "bottom_scrim_slider",
                            onValueChange = {
                                onSliderDragStart()
                                onParamsChange(params.copy(bottomScrimAlpha = it))
                            },
                            onValueChangeFinished = onSliderDragFinish,
                        )
                    }
                }
                EditorTab.FRAME -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = editorTabContentMaxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = "Pinch & drag image to zoom (${"%.1f".format(params.scale)}×)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TintaPillSegmentedRow(
                            options = CropAlignment.entries,
                            selected = params.cropAlignment,
                            label = { it.label },
                            tagFor = { "crop_align_${it.name.lowercase()}" },
                            onSelect = { alignment ->
                                onDiscreteParamsChange(
                                    params.copy(
                                        cropAlignment = alignment,
                                        offsetYFraction = 0f,
                                    ),
                                )
                            },
                            trackColor = Color.White.copy(alpha = 0.12f),
                            selectedContainerColor = Color.White,
                            selectedContentColor = Color(0xFF13121A),
                            unselectedContentColor = Color.White.copy(alpha = 0.86f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onDiscreteParamsChange(
                                        params.copy(rotationDegrees = (params.rotationDegrees + 90) % 360),
                                    )
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("rotate_90_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Rotate ${params.rotationDegrees}°",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    onDiscreteParamsChange(params.copy(flipHorizontal = !params.flipHorizontal))
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (params.flipHorizontal) Color.White else Color.White.copy(alpha = 0.16f),
                                    contentColor = if (params.flipHorizontal) Color(0xFF13121A) else Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("flip_horizontal_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flip,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Flip H",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom action row: Save Look on the left, Save & Copy on the right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = { showSaveLookDialog = true },
                        )
                        .testTag("save_custom_look_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Save Look",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                TextButton(
                    onClick = onSaveConfig,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.testTag("save_edit_config_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }

                TextButton(
                    onClick = onSaveCopy,
                    enabled = !isSavingCopy,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.testTag("save_edited_copy_button"),
                ) {
                    if (isSavingCopy) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CopyAll,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (showSaveLookDialog) {
        SaveCustomLookDialog(
            onDismiss = { showSaveLookDialog = false },
            onSave = { name ->
                onSaveLook(name)
                showSaveLookDialog = false
            },
        )
    }

    managingLook?.let { look ->
        ManageCustomLookDialog(
            look = look,
            collections = collections,
            onDismiss = { managingLook = null },
            onApplyToCollection = { colId, colName ->
                onApplyLookToCollection(colId, colName, look)
                managingLook = null
            },
            onDelete = {
                onDeleteLook(look.id)
                managingLook = null
            },
        )
    }
}

@Composable
private fun SaveCustomLookDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    TintaPopupDialog(
        onDismissRequest = onDismiss,
        title = "Save custom look",
        message = "Saves tone, OLED, scrims, sharpness & de-banding without changing crop or rotation.",
        icon = Icons.Filled.BookmarkBorder,
        confirmLabel = "Save Look",
        confirmTestTag = "confirm_save_custom_look_button",
        onConfirm = { onSave(name.trim().ifBlank { "Custom Look" }) },
        content = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Look name") },
                placeholder = { Text("e.g. Midnight Crisp") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_look_name_input"),
            )
        },
    )
}

@Composable
private fun ManageCustomLookDialog(
    look: CustomEditorLook,
    collections: List<CollectionSummary>,
    onDismiss: () -> Unit,
    onApplyToCollection: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    TintaPopupDialog(
        onDismissRequest = onDismiss,
        title = look.name,
        message = look.summaryTags().joinToString(" · "),
        icon = Icons.Outlined.CollectionsBookmark,
        confirmLabel = "Delete Look",
        isDestructive = true,
        confirmTestTag = "delete_custom_look_button",
        dismissLabel = "Close",
        onConfirm = onDelete,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (collections.isNotEmpty()) {
                    Text(
                        text = "Apply to collection",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    collections.forEach { col ->
                        OutlinedButton(
                            onClick = { onApplyToCollection(col.id, col.name) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apply_look_collection_${col.id}"),
                        ) {
                            Text(
                                text = "${col.name} (${col.itemCount})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Create a collection in Library to batch-apply this look across multiple wallpapers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tag: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.width(58.dp),
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(tag),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
            modifier = Modifier
                .width(40.dp)
                .padding(start = 6.dp),
        )
    }
}
