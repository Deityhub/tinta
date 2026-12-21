package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CropAlignment
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperFilterPreset
import kotlin.math.roundToInt

private enum class EditorTab(val label: String) {
    PRESETS("Presets"),
    TONE("Tone"),
    SCREEN("Screen"),
    FRAME("Frame"),
}

@Composable
fun WallpaperEditorPanel(
    params: WallpaperEditParams,
    isSavingCopy: Boolean,
    onParamsChange: (WallpaperEditParams) -> Unit,
    onSaveConfig: () -> Unit,
    onSaveCopy: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(EditorTab.PRESETS) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Black.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("adjust_panel"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Header row: Reset + Save Config + Save Copy
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Editor",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                if (params.isModified) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.testTag("reset_edits_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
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

            // Tab selector segmented pill
            KromellPillSegmentedRow(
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperFilterPreset.entries.forEach { preset ->
                            val isSelected = params.presetName == preset.name
                            KromellFilterPill(
                                selected = isSelected,
                                label = preset.label,
                                onClick = { onParamsChange(params.withPreset(preset)) },
                                selectedContainerColor = Color.White,
                                selectedContentColor = Color(0xFF13121A),
                                unselectedContainerColor = Color.White.copy(alpha = 0.15f),
                                unselectedContentColor = Color.White,
                                modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
                            )
                        }
                    }
                }
                EditorTab.TONE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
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
                                KromellFilterPill(
                                    selected = active,
                                    label = label,
                                    onClick = {
                                        onParamsChange(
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
                            onValueChange = { onParamsChange(params.copy(brightness = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "Contrast",
                            valueText = "${(params.contrast * 100).roundToInt()}%",
                            value = params.contrast,
                            range = 0.6f..1.6f,
                            tag = "contrast_slider",
                            onValueChange = { onParamsChange(params.copy(contrast = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "Saturate",
                            valueText = "${(params.saturation * 100).roundToInt()}%",
                            value = params.saturation,
                            range = 0f..1.8f,
                            tag = "saturation_slider",
                            onValueChange = { onParamsChange(params.copy(saturation = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "Warmth",
                            valueText = "${(params.warmth * 100).roundToInt()}",
                            value = params.warmth,
                            range = -0.4f..0.4f,
                            tag = "warmth_slider",
                            onValueChange = { onParamsChange(params.copy(warmth = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "OLED",
                            valueText = "${(params.oledBlackBoost * 100).roundToInt()}%",
                            value = params.oledBlackBoost,
                            range = 0f..0.4f,
                            tag = "oled_boost_slider",
                            onValueChange = { onParamsChange(params.copy(oledBlackBoost = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "Vignette",
                            valueText = "${(params.vignette * 100).roundToInt()}%",
                            value = params.vignette,
                            range = 0f..0.8f,
                            tag = "vignette_slider",
                            onValueChange = { onParamsChange(params.copy(vignette = it, presetName = "CUSTOM")) },
                        )
                        EditorSliderRow(
                            label = "Grain",
                            valueText = "${(params.grain * 100).roundToInt()}%",
                            value = params.grain,
                            range = 0f..0.4f,
                            tag = "grain_slider",
                            onValueChange = { onParamsChange(params.copy(grain = it, presetName = "CUSTOM")) },
                        )
                    }
                }
                EditorTab.SCREEN -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 228.dp)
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
                                KromellFilterPill(
                                    selected = active,
                                    label = label,
                                    onClick = {
                                        onParamsChange(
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
                            onValueChange = { onParamsChange(params.copy(dimAlpha = it)) },
                        )
                        EditorSliderRow(
                            label = "Blur",
                            valueText = "${params.blurRadius}",
                            value = params.blurRadius.toFloat(),
                            range = 0f..25f,
                            tag = "blur_slider",
                            onValueChange = { onParamsChange(params.copy(blurRadius = it.roundToInt())) },
                        )
                        EditorSliderRow(
                            label = "Clock",
                            valueText = "${(params.topScrimAlpha * 100).roundToInt()}%",
                            value = params.topScrimAlpha,
                            range = 0f..0.65f,
                            tag = "top_scrim_slider",
                            onValueChange = { onParamsChange(params.copy(topScrimAlpha = it)) },
                        )
                        EditorSliderRow(
                            label = "Dock",
                            valueText = "${(params.bottomScrimAlpha * 100).roundToInt()}%",
                            value = params.bottomScrimAlpha,
                            range = 0f..0.65f,
                            tag = "bottom_scrim_slider",
                            onValueChange = { onParamsChange(params.copy(bottomScrimAlpha = it)) },
                        )
                    }
                }
                EditorTab.FRAME -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            text = "Pinch & drag image to zoom (${"%.1f".format(params.scale)}×)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        KromellPillSegmentedRow(
                            options = CropAlignment.entries,
                            selected = params.cropAlignment,
                            label = { it.label },
                            tagFor = { "crop_align_${it.name.lowercase()}" },
                            onSelect = { alignment ->
                                onParamsChange(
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
                                    onParamsChange(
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
                                    onParamsChange(params.copy(flipHorizontal = !params.flipHorizontal))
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
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tag: String,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.width(56.dp),
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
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
