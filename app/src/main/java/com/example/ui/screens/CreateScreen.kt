package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.summaryLabel
import com.example.data.AiProviderConfig
import com.example.data.BuilderComposition
import com.example.data.BuilderLighting
import com.example.data.BuilderPalette
import com.example.data.BuilderState
import com.example.data.BuilderSubject
import com.example.data.CuratedCatalog
import com.example.data.PromptMode
import com.example.data.RemixPreset
import com.example.data.WallpaperAspect
import com.example.data.WallpaperItem
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import com.example.ui.GenerationUiState
import com.example.ui.StudioUiState
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.SetWallpaperSheet
import com.example.ui.components.StudioShimmerCanvas
import com.example.ui.components.WallpaperImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScreen(
    state: StudioUiState,
    aiProviderConfig: AiProviderConfig,
    isDownloading: Boolean,
    isApplying: Boolean,
    onOpenAiSettings: () -> Unit,
    onSetPromptMode: (PromptMode) -> Unit,
    onSelectSubject: (BuilderSubject) -> Unit,
    onSelectPalette: (BuilderPalette) -> Unit,
    onSelectLighting: (BuilderLighting) -> Unit,
    onSelectComposition: (BuilderComposition) -> Unit,
    onBuilderCustomDetailChange: (String) -> Unit,
    onSelectRemixPreset: (RemixPreset) -> Unit,
    onRemixCustomInstructionChange: (String) -> Unit,
    onImportPhotoForRemix: (Uri) -> Unit,
    onClearRemixSource: () -> Unit,
    onRandomizeBuilder: () -> Unit,
    onEditBuilderAsCustomPrompt: () -> Unit,
    onPromptChange: (String) -> Unit,
    onEnhancePrompt: () -> Unit,
    onSelectStyle: (WallpaperStyle) -> Unit,
    onSelectAspect: (WallpaperAspect) -> Unit,
    onSelectResolution: (WallpaperResolution) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onDismissGenerationError: () -> Unit,
    onDismissEnhanceError: () -> Unit,
    onDismissRemixError: () -> Unit,
    onOpenPreview: (WallpaperItem) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onDownload: (WallpaperItem) -> Unit,
    onApplyWallpaper: (WallpaperItem, WallpaperTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingApplyItem by remember { mutableStateOf<WallpaperItem?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onImportPhotoForRemix(uri) },
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val bottomClearance = if (maxWidth >= 600.dp) 28.dp else 108.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomClearance),
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Engine: ${aiProviderConfig.summaryLabel()} · Tap to switch",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onOpenAiSettings)
                            .padding(vertical = 2.dp)
                            .testTag("studio_provider_link"),
                    )
                }
                FilledTonalButton(
                    onClick = onRandomizeBuilder,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("surprise_me_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Surprise preset combo",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Surprise",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = state.generationState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "studio_stage",
            ) { genState ->
                when (genState) {
                    is GenerationUiState.Idle -> {
                        StudioIdleStage(
                            titlePreview = when (state.promptMode) {
                                PromptMode.BUILDER -> state.builder.deriveTitle()
                                PromptMode.CUSTOM -> "Custom Study"
                                PromptMode.REMIX -> state.remixPreset.label
                            },
                            aspect = state.selectedAspect,
                            resolution = state.selectedResolution,
                            style = state.selectedStyle,
                            onSampleClick = {
                                onOpenPreview(CuratedCatalog.starterWallpapers.first())
                            },
                        )
                    }
                    is GenerationUiState.Loading -> {
                        StudioShimmerCanvas(
                            elapsedSeconds = genState.elapsedSeconds,
                            onCancel = onCancelGeneration,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(336.dp),
                        )
                    }
                    is GenerationUiState.Success -> {
                        StudioResultCard(
                            item = genState.wallpaper,
                            isDownloading = isDownloading,
                            isApplying = isApplying,
                            onOpenPreview = { onOpenPreview(genState.wallpaper) },
                            onToggleFavorite = { onToggleFavorite(genState.wallpaper) },
                            onDownload = { onDownload(genState.wallpaper) },
                            onSetWallpaper = { pendingApplyItem = genState.wallpaper },
                        )
                    }
                    is GenerationUiState.Error -> {
                        StudioErrorCard(
                            message = genState.message,
                            onRetry = onGenerate,
                            onOpenAiSettings = onOpenAiSettings,
                            onDismiss = onDismissGenerationError,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PromptMode.entries.forEachIndexed { index, mode ->
                    val selected = mode == state.promptMode
                    val icon = when (mode) {
                        PromptMode.BUILDER -> Icons.Filled.Tune
                        PromptMode.CUSTOM -> Icons.Filled.Edit
                        PromptMode.REMIX -> Icons.Filled.AutoFixHigh
                    }
                    SegmentedButton(
                        selected = selected,
                        onClick = { onSetPromptMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = PromptMode.entries.size,
                        ),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("prompt_mode_${mode.name.lowercase()}"),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(
                targetState = state.promptMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "prompt_mode_content",
            ) { mode ->
                when (mode) {
                    PromptMode.BUILDER -> {
                        BuilderControlsSection(
                            builder = state.builder,
                            isEnhancing = state.isEnhancingPrompt,
                            enhanceError = state.enhanceError,
                            onDismissEnhanceError = onDismissEnhanceError,
                            onSelectSubject = onSelectSubject,
                            onSelectPalette = onSelectPalette,
                            onSelectLighting = onSelectLighting,
                            onSelectComposition = onSelectComposition,
                            onCustomDetailChange = onBuilderCustomDetailChange,
                            onEditAsCustomPrompt = onEditBuilderAsCustomPrompt,
                            onEnhance = onEnhancePrompt,
                        )
                    }
                    PromptMode.CUSTOM -> {
                        CustomPromptSection(
                            prompt = state.prompt,
                            isEnhancing = state.isEnhancingPrompt,
                            enhanceError = state.enhanceError,
                            onDismissEnhanceError = onDismissEnhanceError,
                            onPromptChange = onPromptChange,
                            onEnhancePrompt = onEnhancePrompt,
                        )
                    }
                    PromptMode.REMIX -> {
                        RemixControlsSection(
                            sourceBitmap = state.remixSourceBitmap,
                            sourceLabel = state.remixSourceLabel,
                            isImportingImage = state.isImportingRemixImage,
                            remixError = state.remixError,
                            onDismissRemixError = onDismissRemixError,
                            selectedPreset = state.remixPreset,
                            customInstruction = state.remixCustomInstruction,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onClearSource = onClearRemixSource,
                            onSelectPreset = onSelectRemixPreset,
                            onCustomInstructionChange = onRemixCustomInstructionChange,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (state.promptMode != PromptMode.REMIX) {
                SectionLabel("ART STYLE")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WallpaperStyle.entries.filter { it != WallpaperStyle.ALL }.forEach { style ->
                        val selected = style == state.selectedStyle
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStyle(style) },
                            label = {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            shape = CircleShape,
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("style_chip_${style.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            SectionLabel("ASPECT RATIO")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WallpaperAspect.entries.forEach { aspect ->
                    val selected = aspect == state.selectedAspect
                    Surface(
                        onClick = { onSelectAspect(aspect) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .testTag("aspect_chip_${aspect.name.lowercase()}"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            val (glyphW, glyphH) = when (aspect) {
                                WallpaperAspect.PORTRAIT_9_16 -> 10.dp to 17.dp
                                WallpaperAspect.PORTRAIT_3_4 -> 12.dp to 16.dp
                                WallpaperAspect.SQUARE_1_1 -> 14.dp to 14.dp
                                WallpaperAspect.LANDSCAPE_16_9 -> 18.dp to 10.dp
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = glyphW, height = glyphH)
                                    .border(
                                        width = 1.8.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        shape = RoundedCornerShape(3.dp),
                                    ),
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = aspect.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            SectionLabel("FIDELITY")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WallpaperResolution.entries.forEach { res ->
                    val selected = res == state.selectedResolution
                    Surface(
                        onClick = { onSelectResolution(res) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("resolution_chip_${res.label.lowercase()}"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 12.dp),
                        ) {
                            Text(
                                text = res.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = res.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            val isGenerating = state.generationState is GenerationUiState.Loading
            val ctaLabel = when {
                isGenerating && state.promptMode == PromptMode.REMIX -> "Remixing Wallpaper…"
                isGenerating -> "Generating Wallpaper…"
                state.promptMode == PromptMode.REMIX -> "Remix into ${state.selectedResolution.label} Wallpaper"
                else -> "Generate ${state.selectedResolution.label} Wallpaper"
            }
            Button(
                onClick = onGenerate,
                enabled = !isGenerating,
                shape = CircleShape,
                contentPadding = PaddingValues(vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("generate_button"),
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (state.promptMode == PromptMode.REMIX) {
                            Icons.Filled.AutoFixHigh
                        } else {
                            Icons.Filled.AutoAwesome
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    pendingApplyItem?.let { item ->
        SetWallpaperSheet(
            isApplying = isApplying,
            onSelectTarget = { target -> onApplyWallpaper(item, target) },
            onDismiss = { pendingApplyItem = null },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RemixControlsSection(
    sourceBitmap: Bitmap?,
    sourceLabel: String,
    isImportingImage: Boolean,
    remixError: String?,
    onDismissRemixError: () -> Unit,
    selectedPreset: RemixPreset,
    customInstruction: String,
    onPickPhoto: () -> Unit,
    onClearSource: () -> Unit,
    onSelectPreset: (RemixPreset) -> Unit,
    onCustomInstructionChange: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!remixError.isNullOrBlank()) {
            InlineErrorBanner(
                message = remixError,
                onDismiss = onDismissRemixError,
                testTag = "remix_error_banner",
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        SectionLabel("SOURCE IMAGE")
        Spacer(modifier = Modifier.height(8.dp))

        if (isImportingImage) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .testTag("remix_importing_card"),
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Preparing photo…",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Optimizing resolution for AI remixing",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (sourceBitmap == null) {
            Surface(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .testTag("pick_remix_photo_button"),
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = "Pick photo to remix",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Choose a photo to remix",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Or tap \"Remix This Image\" on any Explore wallpaper",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = "Selected remix source",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 76.dp, height = 104.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sourceLabel.ifBlank { "Source photo" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onPickPhoto,
                                shape = CircleShape,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Replace")
                            }
                            TextButton(
                                onClick = onClearSource,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Clear", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SectionLabel("TRANSFORM PRESET")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RemixPreset.entries.forEach { preset ->
                val selected = preset == selectedPreset
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) },
                    shape = CircleShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("remix_preset_${preset.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = customInstruction,
            onValueChange = onCustomInstructionChange,
            label = { Text("Extra edit instructions (optional)") },
            placeholder = { Text("e.g., turn the sky deep indigo with a crescent moon") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remix_instruction_input"),
        )
    }
}

@Composable
private fun BuilderControlsSection(
    builder: BuilderState,
    isEnhancing: Boolean,
    enhanceError: String?,
    onDismissEnhanceError: () -> Unit,
    onSelectSubject: (BuilderSubject) -> Unit,
    onSelectPalette: (BuilderPalette) -> Unit,
    onSelectLighting: (BuilderLighting) -> Unit,
    onSelectComposition: (BuilderComposition) -> Unit,
    onCustomDetailChange: (String) -> Unit,
    onEditAsCustomPrompt: () -> Unit,
    onEnhance: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!enhanceError.isNullOrBlank()) {
            InlineErrorBanner(
                message = enhanceError,
                onDismiss = onDismissEnhanceError,
                testTag = "builder_enhance_error_banner",
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        SectionLabel("SUBJECT")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BuilderSubject.entries.forEach { subject ->
                val selected = subject == builder.subject
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubject(subject) },
                    label = { Text(subject.label, style = MaterialTheme.typography.labelMedium) },
                    shape = CircleShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("subject_chip_${subject.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SectionLabel("COLOR PALETTE")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BuilderPalette.entries.forEach { palette ->
                val selected = palette == builder.palette
                Surface(
                    onClick = { onSelectPalette(palette) },
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("palette_chip_${palette.name.lowercase()}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(palette.swatchPrimary),
                                            Color(palette.swatchSecondary),
                                        ),
                                    ),
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        Color.White.copy(alpha = 0.35f)
                                    },
                                    shape = CircleShape,
                                ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = palette.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SectionLabel("LIGHTING & ATMOSPHERE")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BuilderLighting.entries.forEach { lighting ->
                val selected = lighting == builder.lighting
                FilterChip(
                    selected = selected,
                    onClick = { onSelectLighting(lighting) },
                    label = { Text(lighting.label, style = MaterialTheme.typography.labelMedium) },
                    shape = CircleShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lighting_chip_${lighting.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SectionLabel("COMPOSITION")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BuilderComposition.entries.forEach { comp ->
                val selected = comp == builder.composition
                FilterChip(
                    selected = selected,
                    onClick = { onSelectComposition(comp) },
                    label = { Text(comp.label, style = MaterialTheme.typography.labelMedium) },
                    shape = CircleShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("composition_chip_${comp.name.lowercase()}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = builder.customDetail,
            onValueChange = onCustomDetailChange,
            label = { Text("Add extra detail (optional)") },
            placeholder = { Text("e.g., delicate water droplets, tiny crescent moon") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("builder_extra_input"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "READY TO GENERATE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onEditAsCustomPrompt,
                        modifier = Modifier.testTag("edit_builder_prompt_button"),
                    ) {
                        Text("Edit text")
                    }
                    TextButton(
                        onClick = onEnhance,
                        enabled = !isEnhancing,
                        modifier = Modifier.testTag("enhance_builder_button"),
                    ) {
                        if (isEnhancing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_enhance_prompt),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isEnhancing) "Refining…" else "Enhance")
                    }
                }
                if (isEnhancing) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clip(CircleShape),
                    )
                }
                Text(
                    text = builder.buildPrompt(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CustomPromptSection(
    prompt: String,
    isEnhancing: Boolean,
    enhanceError: String?,
    onDismissEnhanceError: () -> Unit,
    onPromptChange: (String) -> Unit,
    onEnhancePrompt: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!enhanceError.isNullOrBlank()) {
            InlineErrorBanner(
                message = enhanceError,
                onDismiss = onDismissEnhanceError,
                testTag = "prompt_enhance_error_banner",
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DESCRIBE YOUR VISION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (prompt.isNotEmpty() && !isEnhancing) {
                        IconButton(
                            onClick = { onPromptChange("") },
                            modifier = Modifier.testTag("clear_prompt_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear prompt",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = onPromptChange,
                    placeholder = {
                        Text(
                            text = "e.g., Sculpted obsidian glass waves with warm amber rim lighting…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${prompt.length} chars",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp),
                    )

                    FilledTonalButton(
                        onClick = onEnhancePrompt,
                        enabled = !isEnhancing,
                        shape = CircleShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("enhance_prompt_button"),
                    ) {
                        if (isEnhancing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = stringResource(R.string.cd_enhance_prompt),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEnhancing) "Refining…" else "Enhance",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                if (isEnhancing) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CuratedCatalog.inspirationPrompts.forEachIndexed { index, idea ->
                Surface(
                    onClick = { onPromptChange(idea) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("idea_chip_$index"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = idea,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioIdleStage(
    titlePreview: String,
    aspect: WallpaperAspect,
    resolution: WallpaperResolution,
    style: WallpaperStyle,
    onSampleClick: () -> Unit,
) {
    val heroSample = CuratedCatalog.starterWallpapers.first()
    Surface(
        onClick = onSampleClick,
        shape = RoundedCornerShape(30.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .testTag("studio_idle_stage"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperImage(
                item = heroSample,
                contentDescription = "Featured preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0A0912).copy(alpha = 0.90f),
                                Color(0xFF0A0912).copy(alpha = 0.28f),
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(22.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = "${aspect.label} · ${resolution.label} · ${style.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = titlePreview,
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Customize options below and tap Generate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
        }
    }
}

@Composable
private fun StudioResultCard(
    item: WallpaperItem,
    isDownloading: Boolean,
    isApplying: Boolean,
    onOpenPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onSetWallpaper: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_result_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenPreview),
            ) {
                WallpaperImage(
                    item = item,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    IconButton(onClick = onToggleFavorite) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (item.isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = stringResource(R.string.cd_favorite),
                                tint = if (item.isFavorite) Color(0xFFFF6B81) else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = onOpenPreview) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInFull,
                                contentDescription = "Open full preview",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onDownload,
                    enabled = !isDownloading,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("studio_download_button"),
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = if (isDownloading) "Saving…" else "Save")
                }

                Button(
                    onClick = onSetWallpaper,
                    enabled = !isApplying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("studio_apply_button"),
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Wallpaper,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = if (isApplying) "Applying…" else "Set Wallpaper")
                }
            }
        }
    }
}

@Composable
private fun StudioErrorCard(
    message: String,
    onRetry: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_error_card"),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .testTag("close_generation_error_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_dismiss_error),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Generation could not finish",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = onOpenAiSettings,
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Use Own Key")
                    }
                    Button(
                        onClick = onRetry,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Try Again")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dismiss_generation_error_button"),
                ) {
                    Text(
                        text = "Dismiss & Reset",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
