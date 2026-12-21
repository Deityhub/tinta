package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.CircularProgressIndicator
import com.example.data.NegativePromptPreset
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPalettePreset
import com.example.data.ProceduralPattern
import com.example.data.ProceduralPresets
import com.example.data.PromptRecipe
import kotlin.math.roundToInt

@Composable
fun ProceduralControlsSection(
    config: ProceduralConfig,
    sourcePhoto: Bitmap?,
    sourcePhotoLabel: String,
    isImportingPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onMatchPhotoColors: () -> Unit,
    onPhotoOverlayChange: (Float) -> Unit,
    onPhotoBlurChange: (Float) -> Unit,
    onPhotoDimChange: (Float) -> Unit,
    onSelectPattern: (ProceduralPattern) -> Unit,
    onSelectPalettePreset: (ProceduralPalettePreset) -> Unit,
    onHexStopChange: (Int, String) -> Unit,
    onRandomizeSeed: () -> Unit,
    onGrainChange: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var editingStopIndex by remember { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "BASE PHOTO (OPTIONAL · OFFLINE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (sourcePhoto == null) {
                    FilledTonalButton(
                        onClick = onPickPhoto,
                        enabled = !isImportingPhoto,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("design_import_photo_button"),
                    ) {
                        if (isImportingPhoto) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isImportingPhoto) "Loading photo…" else "Import Photo to Design",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    bitmap = sourcePhoto.asImageBitmap(),
                                    contentDescription = "Selected design base photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Base Photo Active",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = sourcePhotoLabel.ifBlank { "Device image" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = onClearPhoto,
                                    modifier = Modifier.testTag("design_clear_photo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove base photo",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = onMatchPhotoColors,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("design_match_colors_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Palette,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Match Colors", style = MaterialTheme.typography.labelMedium)
                                }
                                FilledTonalButton(
                                    onClick = onPickPhoto,
                                    enabled = !isImportingPhoto,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("design_change_photo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Change", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            DesignSliderRow(
                                label = "Overlay",
                                value = config.photoOverlayStrength,
                                valueRange = 0f..1f,
                                onValueChange = onPhotoOverlayChange,
                                testTag = "design_overlay_slider",
                            )
                            DesignSliderRow(
                                label = "Blur",
                                value = config.photoBlur,
                                valueRange = 0f..1f,
                                onValueChange = onPhotoBlurChange,
                                testTag = "design_blur_slider",
                            )
                            DesignSliderRow(
                                label = "Dim",
                                value = config.photoDim,
                                valueRange = 0f..0.75f,
                                onValueChange = onPhotoDimChange,
                                testTag = "design_dim_slider",
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (sourcePhoto != null) {
                            "OVERLAY PATTERN (OFFLINE · INSTANT)"
                        } else {
                            "PATTERN ENGINE (OFFLINE · INSTANT)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onRandomizeSeed,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("procedural_shuffle_seed"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Layout")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProceduralPattern.entries.forEach { pattern ->
                        KromellFilterPill(
                            selected = config.pattern == pattern,
                            label = pattern.label,
                            onClick = { onSelectPattern(pattern) },
                            modifier = Modifier.testTag("procedural_pattern_${pattern.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = config.pattern.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "COLOR PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProceduralPresets.palettes.forEach { preset ->
                        val c1 = ProceduralConfig.parseHexOrNull(preset.hexColors.first())?.let { Color(it) }
                            ?: MaterialTheme.colorScheme.primary
                        val c2 = ProceduralConfig.parseHexOrNull(preset.hexColors.getOrElse(2) { preset.hexColors.last() })?.let { Color(it) }
                            ?: MaterialTheme.colorScheme.secondary
                        val isSelected = config.hexStops.map { it.uppercase() } == preset.hexColors.map { it.uppercase() }
                        KromellFilterPill(
                            selected = isSelected,
                            label = preset.label,
                            leadingGradient = c1 to c2,
                            onClick = { onSelectPalettePreset(preset) },
                            modifier = Modifier.testTag("procedural_preset_${preset.id}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CUSTOM COLOR STOPS (TAP HEX TO EDIT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            val clipText = clipboard.getText()?.text.orEmpty().trim()
                            if (ProceduralConfig.parseHexOrNull(clipText) != null) {
                                val formatted = if (clipText.startsWith("#")) clipText.uppercase() else "#${clipText.uppercase()}"
                                onHexStopChange(1, formatted)
                            } else {
                                editingStopIndex = 0
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("procedural_paste_hex_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = "Paste copied hex color",
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paste Hex", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Live gradient preview strip
                val parsedComposeColors = config.parsedColors().map { Color(it) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(parsedComposeColors)),
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    config.hexStops.forEachIndexed { idx, hex ->
                        val parsed = ProceduralConfig.parseHexOrNull(hex)
                        Surface(
                            onClick = { editingStopIndex = idx },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("procedural_stop_$idx"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(parsed?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceContainerHighest)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = hex.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Scale",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = config.patternScale,
                        onValueChange = onScaleChange,
                        valueRange = 0.2f..1f,
                        modifier = Modifier.weight(1f).testTag("procedural_scale_slider"),
                    )
                    Text(
                        text = "${(config.patternScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(40.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Grain",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = config.softGrain,
                        onValueChange = onGrainChange,
                        valueRange = 0f..0.35f,
                        modifier = Modifier.weight(1f).testTag("procedural_grain_slider"),
                    )
                    Text(
                        text = "${(config.softGrain * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(40.dp),
                    )
                }
            }
        }
    }

    editingStopIndex?.let { stopIdx ->
        var draftHex by remember(stopIdx) {
            mutableStateOf(config.hexStops.getOrElse(stopIdx) { "#5642E6" })
        }
        val isValid = ProceduralConfig.parseHexOrNull(draftHex) != null
        AlertDialog(
            onDismissRequest = { editingStopIndex = null },
            title = { Text("Edit Color Stop ${stopIdx + 1}") },
            text = {
                Column {
                    Text(
                        text = "Enter a 6-digit hex color code (e.g. #5642E6) or paste one copied from Preview.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftHex,
                        onValueChange = { draftHex = it },
                        singleLine = true,
                        label = { Text("Hex Code") },
                        placeholder = { Text("#5642E6") },
                        isError = draftHex.isNotBlank() && !isValid,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("procedural_hex_dialog_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = if (draftHex.trim().startsWith("#")) {
                            draftHex.trim().uppercase()
                        } else {
                            "#${draftHex.trim().uppercase()}"
                        }
                        onHexStopChange(stopIdx, cleaned)
                        editingStopIndex = null
                    },
                    enabled = isValid,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Apply Color")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingStopIndex = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DesignSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(56.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f).testTag(testTag),
        )
        Text(
            text = "${(value * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(40.dp),
        )
    }
}

@Composable
fun NegativePromptsBar(
    selectedNegatives: Set<NegativePromptPreset>,
    customNegative: String,
    onTogglePreset: (NegativePromptPreset) -> Unit,
    onCustomNegativeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "AVOID IN GENERATION (NEGATIVE PROMPTS)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NegativePromptPreset.entries.forEach { preset ->
                    val selected = preset in selectedNegatives
                    KromellFilterPill(
                        selected = selected,
                        label = preset.label,
                        onClick = { onTogglePreset(preset) },
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("negative_chip_${preset.name.lowercase()}"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = customNegative,
                onValueChange = onCustomNegativeChange,
                singleLine = true,
                label = { Text("Extra things to avoid (optional)") },
                placeholder = { Text("e.g., lens flare, power lines, harsh neon") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_negative_input"),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeBookSheet(
    recipes: List<PromptRecipe>,
    onSelectRecipe: (PromptRecipe) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    onSaveCurrentClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prompt Recipe Book",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Load favorite prompt combos & negative rules in one tap.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            FilledTonalButton(
                onClick = onSaveCurrentClick,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("save_current_recipe_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Current Studio Prompt as Recipe")
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (recipes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No recipes saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                recipes.forEach { recipe ->
                    Surface(
                        onClick = {
                            onSelectRecipe(recipe)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .testTag("recipe_card_${recipe.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bookmarks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = recipe.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = recipe.promptText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val negSummary = if (recipe.negativePresets.isEmpty()) {
                                    recipe.style.displayName
                                } else {
                                    "${recipe.style.displayName} · ${recipe.negativePresets.joinToString(" · ") { it.label }}"
                                }
                                Text(
                                    text = negSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteRecipe(recipe.id) },
                                modifier = Modifier.testTag("delete_recipe_${recipe.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete recipe",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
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
fun SaveRecipeDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Prompt Recipe") },
        text = {
            Column {
                Text(
                    text = "Give this prompt, art style, and negative rules combo a short memorable name.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Recipe Name") },
                    placeholder = { Text("e.g., Sunset Travertine") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("save_recipe_name_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(name.trim().ifBlank { "Studio Recipe" })
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_save_recipe_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel")
            }
        },
    )
}
