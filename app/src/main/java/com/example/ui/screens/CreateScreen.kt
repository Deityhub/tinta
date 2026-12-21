package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.data.NegativePromptPreset
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPalettePreset
import com.example.data.ProceduralPattern
import com.example.data.PromptMode
import com.example.data.PromptRecipe
import com.example.data.RemixPreset
import com.example.data.WallpaperAspect
import com.example.data.WallpaperItem
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import com.example.ui.GenerationUiState
import com.example.ui.StudioUiState
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.KromellFilterPill
import com.example.ui.components.KromellPillSegmentedRow
import com.example.ui.components.NegativePromptsBar
import com.example.ui.components.ProceduralControlsSection
import com.example.ui.components.RecipeBookSheet
import com.example.ui.components.SaveRecipeDialog
import com.example.ui.components.SetWallpaperSheet
import com.example.ui.components.StudioShimmerCanvas
import com.example.ui.components.WallpaperImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScreen(
    state: StudioUiState,
    recipes: List<PromptRecipe>,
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
    onSelectProceduralPattern: (ProceduralPattern) -> Unit,
    onSelectProceduralPalettePreset: (ProceduralPalettePreset) -> Unit,
    onProceduralHexStopChange: (Int, String) -> Unit,
    onRandomizeProceduralSeed: () -> Unit,
    onResetProceduralDesign: () -> Unit,
    onProceduralGrainChange: (Float) -> Unit,
    onProceduralScaleChange: (Float) -> Unit,
    onImportPhotoForDesign: (Uri) -> Unit,
    onClearProceduralSource: () -> Unit,
    onMatchProceduralPalette: () -> Unit,
    onProceduralPhotoOverlayChange: (Float) -> Unit,
    onProceduralPhotoBlurChange: (Float) -> Unit,
    onProceduralPhotoDimChange: (Float) -> Unit,
    onPreviewLiveDesign: (Boolean) -> Unit,
    onDownloadLiveDesign: () -> Unit,
    onApplyLiveDesign: (WallpaperTarget) -> Unit,
    onApplyLiveDesignPair: () -> Unit,
    onToggleNegativePreset: (NegativePromptPreset) -> Unit,
    onCustomNegativeChange: (String) -> Unit,
    onToggleGeneratePairMode: () -> Unit,
    onSaveRecipe: (String) -> Unit,
    onApplyRecipe: (PromptRecipe) -> Unit,
    onDeleteRecipe: (String) -> Unit,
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
    onApplyWallpaperPair: (WallpaperItem, WallpaperItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingApplyItem by remember { mutableStateOf<WallpaperItem?>(null) }
    var pendingLiveDesignApply by remember { mutableStateOf(false) }
    var showRecipeBookSheet by remember { mutableStateOf(false) }
    var showSaveRecipeDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onImportPhotoForRemix(uri) },
    )
    val designPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onImportPhotoForDesign(uri) },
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.BottomStart,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onOpenAiSettings)
                        .testTag("studio_provider_link"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.promptMode == PromptMode.PROCEDURAL) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                    ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.promptMode == PromptMode.PROCEDURAL) {
                                    "Offline Procedural Engine"
                                } else {
                                    aiProviderConfig.summaryLabel()
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Studio",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { showRecipeBookSheet = true },
                            modifier = Modifier.testTag("open_recipe_book_button"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Bookmarks,
                                        contentDescription = "Open Prompt Recipe Book",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                if (state.promptMode == PromptMode.PROCEDURAL) {
                                    onRandomizeProceduralSeed()
                                } else {
                                    onRandomizeBuilder()
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("surprise_me_button"),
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
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (state.promptMode == PromptMode.PROCEDURAL) {
                DesignLiveStage(
                    config = state.procedural,
                    aspect = state.selectedAspect,
                    resolution = state.selectedResolution,
                    sourcePhoto = state.proceduralSourceBitmap,
                    pairMode = state.generatePairMode,
                    isPreparingPreview = state.isPreparingLivePreview,
                    isDownloading = isDownloading,
                    isApplying = isApplying,
                    onOpenPreview = onPreviewLiveDesign,
                    onDownload = onDownloadLiveDesign,
                    onSetWallpaper = {
                        if (state.generatePairMode) {
                            onApplyLiveDesignPair()
                        } else {
                            pendingLiveDesignApply = true
                        }
                    },
                )
            } else {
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
                                    PromptMode.PROCEDURAL -> state.procedural.deriveTitle()
                                },
                                aspect = state.selectedAspect,
                                resolution = state.selectedResolution,
                                style = state.selectedStyle,
                                activePalette = if (state.promptMode == PromptMode.BUILDER) state.builder.palette else null,
                                onSampleClick = {
                                    onOpenPreview(CuratedCatalog.starterWallpapers.first())
                                },
                            )
                        }
                        is GenerationUiState.Loading -> {
                            StudioShimmerCanvas(
                                elapsedSeconds = genState.elapsedSeconds,
                                onCancel = onCancelGeneration,
                                isProcedural = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(336.dp),
                            )
                        }
                    is GenerationUiState.Success -> {
                        StudioResultCard(
                            item = genState.wallpaper,
                            companionHomeItem = genState.companionHomeWallpaper,
                            isDownloading = isDownloading,
                            isApplying = isApplying,
                            onOpenPreview = { onOpenPreview(genState.wallpaper) },
                            onOpenHomePreview = { genState.companionHomeWallpaper?.let(onOpenPreview) },
                            onToggleFavorite = { onToggleFavorite(genState.wallpaper) },
                            onDownload = { onDownload(genState.wallpaper) },
                            onSetWallpaper = { pendingApplyItem = genState.wallpaper },
                            onApplyPair = {
                                genState.companionHomeWallpaper?.let { home ->
                                    onApplyWallpaperPair(genState.wallpaper, home)
                                }
                            },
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
            }

            Spacer(modifier = Modifier.height(16.dp))

            KromellPillSegmentedRow(
                options = PromptMode.entries,
                selected = state.promptMode,
                label = { it.label },
                tagFor = { "prompt_mode_${it.name.lowercase()}" },
                onSelect = onSetPromptMode,
                icon = { mode ->
                    when (mode) {
                        PromptMode.BUILDER -> Icons.Filled.Tune
                        PromptMode.CUSTOM -> Icons.Filled.Edit
                        PromptMode.REMIX -> Icons.Filled.AutoFixHigh
                        PromptMode.PROCEDURAL -> Icons.Filled.Gradient
                    }
                },
            )

            if (state.promptMode != PromptMode.PROCEDURAL && !aiProviderConfig.isActiveProviderConfigured) {
                Spacer(modifier = Modifier.height(12.dp))
                AiSetupBanner(
                    providerName = aiProviderConfig.activeProvider.displayName,
                    onSetupClick = onOpenAiSettings,
                )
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
                    PromptMode.PROCEDURAL -> {
                        ProceduralControlsSection(
                            config = state.procedural,
                            sourcePhoto = state.proceduralSourceBitmap,
                            sourcePhotoLabel = state.proceduralSourceLabel,
                            isImportingPhoto = state.isImportingProceduralImage,
                            onPickPhoto = {
                                designPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onClearPhoto = onClearProceduralSource,
                            onMatchPhotoColors = onMatchProceduralPalette,
                            onPhotoOverlayChange = onProceduralPhotoOverlayChange,
                            onPhotoBlurChange = onProceduralPhotoBlurChange,
                            onPhotoDimChange = onProceduralPhotoDimChange,
                            onSelectPattern = onSelectProceduralPattern,
                            onSelectPalettePreset = onSelectProceduralPalettePreset,
                            onHexStopChange = onProceduralHexStopChange,
                            onResetDesign = onResetProceduralDesign,
                            onGrainChange = onProceduralGrainChange,
                            onScaleChange = onProceduralScaleChange,
                        )
                    }
                }
            }

            if (state.promptMode != PromptMode.PROCEDURAL) {
                Spacer(modifier = Modifier.height(14.dp))
                NegativePromptsBar(
                    selectedNegatives = state.selectedNegatives,
                    customNegative = state.customNegative,
                    onTogglePreset = onToggleNegativePreset,
                    onCustomNegativeChange = onCustomNegativeChange,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (state.promptMode != PromptMode.REMIX && state.promptMode != PromptMode.PROCEDURAL) {
                        SectionLabel("ART STYLE")
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WallpaperStyle.entries.filter { it != WallpaperStyle.ALL }.forEach { style ->
                                val selected = style == state.selectedStyle
                                KromellFilterPill(
                                    selected = selected,
                                    label = style.displayName,
                                    onClick = { onSelectStyle(style) },
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("style_chip_${style.name.lowercase()}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    SectionLabel("ASPECT RATIO")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperAspect.entries.forEach { aspect ->
                            val selected = aspect == state.selectedAspect
                            val cardColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "aspect_bg",
                            )
                            Surface(
                                onClick = { onSelectAspect(aspect) },
                                shape = RoundedCornerShape(18.dp),
                                color = cardColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 54.dp)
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

                    Spacer(modifier = Modifier.height(14.dp))

                    SectionLabel("FIDELITY")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperResolution.entries.forEach { res ->
                            val selected = res == state.selectedResolution
                            val cardColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "res_bg",
                            )
                            Surface(
                                onClick = { onSelectResolution(res) },
                                shape = RoundedCornerShape(18.dp),
                                color = cardColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("resolution_chip_${res.label.lowercase()}"),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp),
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
                }
            }

            if (state.promptMode != PromptMode.REMIX) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    onClick = onToggleGeneratePairMode,
                    shape = RoundedCornerShape(22.dp),
                    color = if (state.generatePairMode) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_pair_toggle"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (state.generatePairMode) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Layers,
                                    contentDescription = null,
                                    tint = if (state.generatePairMode) {
                                        MaterialTheme.colorScheme.onSecondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cohesive Lock + Home Pair",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (state.generatePairMode) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = "Create a hero Lock Screen + calm matching Home backdrop",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.generatePairMode) {
                                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Switch(
                            checked = state.generatePairMode,
                            onCheckedChange = { onToggleGeneratePairMode() },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (state.promptMode == PromptMode.PROCEDURAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onDownloadLiveDesign,
                        enabled = !isDownloading,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("design_bottom_download_button"),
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
                        Text(text = if (isDownloading) "Saving…" else "Save ${state.selectedResolution.label}")
                    }
                    Button(
                        onClick = {
                            if (state.generatePairMode) {
                                onApplyLiveDesignPair()
                            } else {
                                pendingLiveDesignApply = true
                            }
                        },
                        enabled = !isApplying,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("generate_button"),
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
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
                            text = when {
                                isApplying -> "Applying…"
                                state.generatePairMode -> "Set Lock + Home"
                                else -> "Set Wallpaper"
                            },
                        )
                    }
                }
            } else {
                val isGenerating = state.generationState is GenerationUiState.Loading
                val ctaLabel = when {
                    isGenerating && state.promptMode == PromptMode.REMIX -> "Remixing Wallpaper…"
                    isGenerating && state.generatePairMode -> "Generating Lock + Home Pair…"
                    isGenerating -> "Generating Wallpaper…"
                    state.promptMode == PromptMode.REMIX -> "Remix into ${state.selectedResolution.label} Wallpaper"
                    state.generatePairMode -> "Generate Lock + Home Pair"
                    else -> "Generate ${state.selectedResolution.label} Wallpaper"
                }
                Button(
                    onClick = onGenerate,
                    enabled = !isGenerating,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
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
    }

    pendingApplyItem?.let { item ->
        SetWallpaperSheet(
            isApplying = isApplying,
            onSelectTarget = { target -> onApplyWallpaper(item, target) },
            onDismiss = { pendingApplyItem = null },
        )
    }

    if (pendingLiveDesignApply) {
        SetWallpaperSheet(
            isApplying = isApplying,
            onSelectTarget = { target -> onApplyLiveDesign(target) },
            onDismiss = { pendingLiveDesignApply = false },
        )
    }

    if (showRecipeBookSheet) {
        RecipeBookSheet(
            recipes = recipes,
            onSelectRecipe = onApplyRecipe,
            onDeleteRecipe = onDeleteRecipe,
            onSaveCurrentClick = {
                showRecipeBookSheet = false
                showSaveRecipeDialog = true
            },
            onDismiss = { showRecipeBookSheet = false },
        )
    }

    if (showSaveRecipeDialog) {
        SaveRecipeDialog(
            onConfirm = onSaveRecipe,
            onDismiss = { showSaveRecipeDialog = false },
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
private fun AiSetupBanner(
    providerName: String,
    onSetupClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setup_ai_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Set up AI to generate",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Add your $providerName API key or choose another provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onSetupClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.testTag("setup_ai_banner_button"),
            ) {
                Text("Setup AI", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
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
                            ) {
                                Text("Replace")
                            }
                            TextButton(
                                onClick = onClearSource,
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
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RemixPreset.entries.forEach { preset ->
                val selected = preset == selectedPreset
                KromellFilterPill(
                    selected = selected,
                    label = preset.label,
                    onClick = { onSelectPreset(preset) },
                    modifier = Modifier.testTag("remix_preset_${preset.name.lowercase()}"),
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
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SectionLabel("SUBJECT")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BuilderSubject.entries.forEach { subject ->
                        KromellFilterPill(
                            selected = subject == builder.subject,
                            label = subject.label,
                            onClick = { onSelectSubject(subject) },
                            modifier = Modifier.testTag("subject_chip_${subject.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SectionLabel("COLOR PALETTE")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BuilderPalette.entries.forEach { palette ->
                        KromellFilterPill(
                            selected = palette == builder.palette,
                            label = palette.label,
                            leadingGradient = Color(palette.swatchPrimary) to Color(palette.swatchSecondary),
                            onClick = { onSelectPalette(palette) },
                            modifier = Modifier.testTag("palette_chip_${palette.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SectionLabel("LIGHTING & ATMOSPHERE")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BuilderLighting.entries.forEach { lighting ->
                        KromellFilterPill(
                            selected = lighting == builder.lighting,
                            label = lighting.label,
                            onClick = { onSelectLighting(lighting) },
                            modifier = Modifier.testTag("lighting_chip_${lighting.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SectionLabel("COMPOSITION")
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BuilderComposition.entries.forEach { comp ->
                        KromellFilterPill(
                            selected = comp == builder.composition,
                            label = comp.label,
                            onClick = { onSelectComposition(comp) },
                            modifier = Modifier.testTag("composition_chip_${comp.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = builder.customDetail,
                    onValueChange = onCustomDetailChange,
                    label = { Text("Add extra detail (optional)") },
                    placeholder = { Text("e.g., delicate water droplets, tiny crescent moon") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("builder_extra_input"),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("enhance_prompt_button"),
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
                        .height(36.dp)
                        .testTag("idea_chip_$index"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .widthIn(max = 220.dp)
                            .padding(horizontal = 14.dp),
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
private fun DesignLiveStage(
    config: ProceduralConfig,
    aspect: WallpaperAspect,
    resolution: WallpaperResolution,
    sourcePhoto: Bitmap?,
    pairMode: Boolean,
    isPreparingPreview: Boolean,
    isDownloading: Boolean,
    isApplying: Boolean,
    onOpenPreview: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onSetWallpaper: () -> Unit,
) {
    val heroBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = config,
        key2 = aspect,
        key3 = sourcePhoto,
    ) {
        value = com.example.data.ProceduralWallpaperEngine
            .generatePreview(
                config = config,
                aspect = aspect,
                calmHomeVariant = false,
                sourcePhoto = sourcePhoto,
            )
            .asImageBitmap()
    }

    val homeBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = config,
        key2 = aspect,
        key3 = Pair(sourcePhoto, pairMode),
    ) {
        value = if (pairMode) {
            com.example.data.ProceduralWallpaperEngine
                .generatePreview(
                    config = config,
                    aspect = aspect,
                    calmHomeVariant = true,
                    sourcePhoto = sourcePhoto,
                )
                .asImageBitmap()
        } else {
            null
        }
    }

    val aspectFloat = when (aspect) {
        WallpaperAspect.PORTRAIT_9_16 -> 9f / 16f
        WallpaperAspect.PORTRAIT_3_4 -> 3f / 4f
        WallpaperAspect.SQUARE_1_1 -> 1f
        WallpaperAspect.LANDSCAPE_16_9 -> 16f / 9f
    }

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_idle_stage"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (pairMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .clickable { onOpenPreview(false) }
                            .testTag("design_live_lock_preview"),
                    ) {
                        heroBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Live Lock Screen design preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "Lock Hero",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .clickable { onOpenPreview(true) }
                            .testTag("design_live_home_preview"),
                    ) {
                        homeBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Live Home Screen design preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "Calm Home",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val matchHeight = aspect == WallpaperAspect.PORTRAIT_9_16 || aspect == WallpaperAspect.PORTRAIT_3_4
                        val canvasModifier = if (matchHeight) {
                            Modifier
                                .heightIn(max = if (aspect == WallpaperAspect.PORTRAIT_9_16) 390.dp else 340.dp)
                                .aspectRatio(aspectFloat, matchHeightConstraintsFirst = true)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp)
                                .aspectRatio(aspectFloat, matchHeightConstraintsFirst = false)
                        }

                        Box(
                            modifier = canvasModifier
                                .clip(RoundedCornerShape(20.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    RoundedCornerShape(20.dp),
                                )
                                .clickable { onOpenPreview(false) }
                                .testTag("design_live_canvas"),
                        ) {
                            heroBitmap?.let { bmp ->
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Live Design Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.52f),
                            modifier = Modifier.align(Alignment.TopStart),
                        ) {
                            Text(
                                text = "Live · ${aspect.label} · ${resolution.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        IconButton(
                            onClick = { onOpenPreview(false) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("design_expand_preview_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isPreparingPreview) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInFull,
                                        contentDescription = "Open full preview",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                        .weight(1.3f)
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
                    Text(
                        text = when {
                            isApplying -> "Applying…"
                            pairMode -> "Set Lock + Home"
                            else -> "Set Wallpaper"
                        },
                    )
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
    activePalette: BuilderPalette?,
    onSampleClick: () -> Unit,
) {
    val heroSample = CuratedCatalog.starterWallpapers.first()
    val tintPrimary by animateColorAsState(
        targetValue = when {
            activePalette != null -> Color(activePalette.swatchPrimary).copy(alpha = 0.85f)
            else -> Color(0xFF0A0912).copy(alpha = 0.88f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "idle_tint_primary",
    )
    val tintSecondary by animateColorAsState(
        targetValue = when {
            activePalette != null -> Color(activePalette.swatchSecondary).copy(alpha = 0.36f)
            else -> Color(0xFF0A0912).copy(alpha = 0.28f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "idle_tint_secondary",
    )

    Surface(
        onClick = onSampleClick,
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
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
                            colors = listOf(tintPrimary, tintSecondary),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF09080F).copy(alpha = 0.72f),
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
                    color = Color.White.copy(alpha = 0.84f),
                )
            }
        }
    }
}

@Composable
private fun StudioResultCard(
    item: WallpaperItem,
    companionHomeItem: WallpaperItem?,
    isDownloading: Boolean,
    isApplying: Boolean,
    onOpenPreview: () -> Unit,
    onOpenHomePreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownload: () -> Unit,
    onSetWallpaper: () -> Unit,
    onApplyPair: () -> Unit,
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
            if (companionHomeItem != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenPreview)
                            .testTag("pair_lock_preview"),
                    ) {
                        WallpaperImage(
                            item = item,
                            contentDescription = "${item.title} Lock Screen",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "Lock Hero",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenHomePreview)
                            .testTag("pair_home_preview"),
                    ) {
                        WallpaperImage(
                            item = companionHomeItem,
                            contentDescription = "${companionHomeItem.title} Home Screen",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "Calm Home",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            } else {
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
                        .height(44.dp)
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
                    onClick = {
                        if (companionHomeItem != null) onApplyPair() else onSetWallpaper()
                    },
                    enabled = !isApplying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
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
                    Text(
                        text = if (isApplying) "Applying…" else "Set Wallpaper",
                    )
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
                    modifier = Modifier.testTag("dismiss_generation_error_button"),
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
