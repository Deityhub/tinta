package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ImageGenerationResult
import com.example.ai.PromptEnhanceResult
import com.example.ai.WallpaperAiRepository
import com.example.data.AccentPalette
import com.example.data.AiProviderConfig
import com.example.data.AiProviderPreferencesRepository
import com.example.data.AiProviderType
import com.example.data.BuilderComposition
import com.example.data.BuilderLighting
import com.example.data.BuilderPalette
import com.example.data.BuilderState
import com.example.data.BuilderSubject
import com.example.data.CuratedCatalog
import com.example.data.PromptMode
import com.example.data.RemixPreset
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.ThemeSettings
import com.example.data.WallpaperAspect
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperItem
import com.example.data.WallpaperRepository
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    CREATE,
    EXPLORE,
    FAVORITES,
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(val elapsedSeconds: Int) : GenerationUiState
    data class Success(val wallpaper: WallpaperItem) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

data class StudioUiState(
    val promptMode: PromptMode = PromptMode.BUILDER,
    val builder: BuilderState = BuilderState(),
    val prompt: String = "",
    val remixSourceBitmap: Bitmap? = null,
    val remixSourceLabel: String = "",
    val remixPreset: RemixPreset = RemixPreset.OLED_DARKROOM,
    val remixCustomInstruction: String = "",
    val selectedStyle: WallpaperStyle = WallpaperStyle.ABSTRACT_3D,
    val selectedAspect: WallpaperAspect = WallpaperAspect.PORTRAIT_9_16,
    val selectedResolution: WallpaperResolution = WallpaperResolution.RES_2K,
    val isEnhancingPrompt: Boolean = false,
    val generationState: GenerationUiState = GenerationUiState.Idle,
) {
    val effectivePrompt: String
        get() = when (promptMode) {
            PromptMode.BUILDER -> builder.buildPrompt()
            PromptMode.CUSTOM -> prompt.trim()
            PromptMode.REMIX -> buildString {
                append(remixPreset.instruction)
                val extra = remixCustomInstruction.trim()
                if (extra.isNotEmpty()) {
                    append(" Additional instructions: ")
                    append(extra)
                }
            }
        }
}

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class ShareWallpaper(val intent: Intent) : UiEvent
}

class PrismWallViewModel(
    private val aiRepository: WallpaperAiRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val deviceHelper: WallpaperDeviceHelper,
    private val themePreferences: ThemePreferencesRepository,
    private val aiProviderPreferences: AiProviderPreferencesRepository,
) : ViewModel() {

    val themeSettings: StateFlow<ThemeSettings> = themePreferences.themeSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ThemeSettings(),
    )

    val aiProviderConfig: StateFlow<AiProviderConfig> = aiProviderPreferences.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AiProviderConfig(),
    )

    private val _selectedTab = MutableStateFlow(AppTab.CREATE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _exploreFilter = MutableStateFlow(WallpaperStyle.ALL)
    val exploreFilter: StateFlow<WallpaperStyle> = _exploreFilter.asStateFlow()

    private val _previewItemId = MutableStateFlow<String?>(null)
    private val _previewFallbackItem = MutableStateFlow<WallpaperItem?>(null)

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    private val _isApplying = MutableStateFlow(false)
    val isApplying: StateFlow<Boolean> = _isApplying.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var timerJob: Job? = null

    val savedWallpapers: StateFlow<List<WallpaperItem>> = wallpaperRepository.allSavedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val favorites: StateFlow<List<WallpaperItem>> = wallpaperRepository.favoritesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val creations: StateFlow<List<WallpaperItem>> = wallpaperRepository.generatedFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val exploreCatalog: StateFlow<List<WallpaperItem>> = combine(
        savedWallpapers,
        _exploreFilter,
    ) { saved, filter ->
        val savedById = saved.associateBy { it.id }
        val curatedMerged = CuratedCatalog.starterWallpapers.map { starter ->
            val match = savedById[starter.id]
            if (match != null) starter.copy(isFavorite = match.isFavorite) else starter
        }
        val userGenerated = saved.filter { it.isUserGenerated }
        val combined = userGenerated + curatedMerged
        if (filter == WallpaperStyle.ALL) {
            combined
        } else {
            combined.filter { it.style == filter.displayName }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CuratedCatalog.starterWallpapers,
    )

    val previewItem: StateFlow<WallpaperItem?> = combine(
        _previewItemId,
        _previewFallbackItem,
        savedWallpapers,
        _studioState,
    ) { id, fallback, saved, studio ->
        if (id == null) return@combine null
        saved.firstOrNull { it.id == id }
            ?: CuratedCatalog.starterWallpapers.firstOrNull { it.id == id }
            ?: (studio.generationState as? GenerationUiState.Success)
                ?.wallpaper
                ?.takeIf { it.id == id }
            ?: fallback?.takeIf { it.id == id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch {
            themePreferences.setAccentPalette(palette)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setUseDynamicColor(enabled)
        }
    }

    fun setUseAmoledBlack(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setUseAmoledBlack(enabled)
        }
    }

    fun saveAiProviderConfig(config: AiProviderConfig) {
        viewModelScope.launch {
            aiProviderPreferences.saveConfig(config)
            _events.tryEmit(
                UiEvent.ShowMessage("Active AI provider: ${config.activeProvider.displayName}"),
            )
        }
    }

    fun clearAiProviderKey(provider: AiProviderType) {
        viewModelScope.launch {
            aiProviderPreferences.clearKeyFor(provider)
            _events.tryEmit(UiEvent.ShowMessage("Removed saved key for ${provider.displayName}"))
        }
    }

    fun setPromptMode(mode: PromptMode) {
        _studioState.update { state ->
            if (mode == PromptMode.CUSTOM && state.prompt.isBlank()) {
                state.copy(promptMode = mode, prompt = state.builder.buildPrompt())
            } else {
                state.copy(promptMode = mode)
            }
        }
    }

    fun selectBuilderSubject(subject: BuilderSubject) {
        _studioState.update { state ->
            state.copy(
                builder = state.builder.copy(subject = subject),
                selectedStyle = subject.suggestedStyle,
            )
        }
    }

    fun selectBuilderPalette(palette: BuilderPalette) {
        _studioState.update { it.copy(builder = it.builder.copy(palette = palette)) }
    }

    fun selectBuilderLighting(lighting: BuilderLighting) {
        _studioState.update { it.copy(builder = it.builder.copy(lighting = lighting)) }
    }

    fun selectBuilderComposition(composition: BuilderComposition) {
        _studioState.update { it.copy(builder = it.builder.copy(composition = composition)) }
    }

    fun updateBuilderCustomDetail(detail: String) {
        _studioState.update { it.copy(builder = it.builder.copy(customDetail = detail)) }
    }

    fun selectRemixPreset(preset: RemixPreset) {
        _studioState.update { it.copy(remixPreset = preset) }
    }

    fun updateRemixCustomInstruction(text: String) {
        _studioState.update { it.copy(remixCustomInstruction = text) }
    }

    fun importPhotoForRemix(uri: Uri) {
        viewModelScope.launch {
            deviceHelper.loadBitmapFromUri(uri).fold(
                onSuccess = { bitmap ->
                    _studioState.update {
                        it.copy(
                            promptMode = PromptMode.REMIX,
                            remixSourceBitmap = bitmap,
                            remixSourceLabel = "Selected photo (${bitmap.width}×${bitmap.height})",
                        )
                    }
                    _selectedTab.value = AppTab.CREATE
                },
                onFailure = { err ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Could not load selected photo."),
                    )
                },
            )
        }
    }

    fun loadWallpaperForRemix(item: WallpaperItem) {
        viewModelScope.launch {
            runCatching { deviceHelper.loadBitmap(item) }.fold(
                onSuccess = { bitmap ->
                    _studioState.update {
                        it.copy(
                            promptMode = PromptMode.REMIX,
                            remixSourceBitmap = bitmap,
                            remixSourceLabel = item.title,
                        )
                    }
                    closePreview()
                    _selectedTab.value = AppTab.CREATE
                    _events.tryEmit(UiEvent.ShowMessage("Loaded \"${item.title}\" in Remix mode"))
                },
                onFailure = { err ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Could not load image for remix."),
                    )
                },
            )
        }
    }

    fun clearRemixSource() {
        _studioState.update {
            it.copy(remixSourceBitmap = null, remixSourceLabel = "")
        }
    }

    fun randomizeBuilder() {
        val nextSubject = BuilderSubject.entries.random()
        val nextPalette = BuilderPalette.entries.random()
        val nextLighting = BuilderLighting.entries.random()
        val nextComposition = BuilderComposition.entries.random()
        _studioState.update { state ->
            state.copy(
                promptMode = PromptMode.BUILDER,
                builder = BuilderState(
                    subject = nextSubject,
                    palette = nextPalette,
                    lighting = nextLighting,
                    composition = nextComposition,
                    customDetail = "",
                ),
                selectedStyle = nextSubject.suggestedStyle,
            )
        }
        _events.tryEmit(UiEvent.ShowMessage("Picked a fresh preset combo"))
    }

    fun editBuilderAsCustomPrompt() {
        _studioState.update { state ->
            state.copy(
                promptMode = PromptMode.CUSTOM,
                prompt = state.builder.buildPrompt(),
            )
        }
    }

    fun updatePrompt(prompt: String) {
        _studioState.update { it.copy(prompt = prompt) }
    }

    fun selectStyle(style: WallpaperStyle) {
        _studioState.update { it.copy(selectedStyle = style) }
    }

    fun selectAspect(aspect: WallpaperAspect) {
        _studioState.update { it.copy(selectedAspect = aspect) }
    }

    fun selectResolution(resolution: WallpaperResolution) {
        _studioState.update { it.copy(selectedResolution = resolution) }
    }

    fun setExploreFilter(style: WallpaperStyle) {
        _exploreFilter.value = style
    }

    fun openPreview(item: WallpaperItem) {
        _previewFallbackItem.value = item
        _previewItemId.value = item.id
    }

    fun closePreview() {
        _previewItemId.value = null
        _previewFallbackItem.value = null
    }

    fun usePromptInStudio(item: WallpaperItem) {
        val matchedStyle = WallpaperStyle.entries.firstOrNull { it.displayName == item.style }
            ?: WallpaperStyle.ABSTRACT_3D
        _studioState.update {
            it.copy(
                promptMode = PromptMode.CUSTOM,
                prompt = item.prompt,
                selectedStyle = matchedStyle,
            )
        }
        closePreview()
        _selectedTab.value = AppTab.CREATE
    }

    fun enhancePrompt() {
        val current = _studioState.value
        if (current.isEnhancingPrompt) return

        val baseDraft = current.effectivePrompt
        viewModelScope.launch {
            val activeConfig = aiProviderPreferences.getConfig()
            _studioState.update {
                it.copy(
                    promptMode = PromptMode.CUSTOM,
                    prompt = baseDraft,
                    isEnhancingPrompt = true,
                )
            }
            val result = aiRepository.enhancePrompt(
                config = activeConfig,
                draft = baseDraft,
                style = current.selectedStyle,
                onStreamDelta = { partial ->
                    _studioState.update { it.copy(prompt = partial) }
                },
            )
            when (result) {
                is PromptEnhanceResult.Success -> {
                    _studioState.update {
                        it.copy(prompt = result.enhancedPrompt, isEnhancingPrompt = false)
                    }
                    _events.tryEmit(UiEvent.ShowMessage("Prompt refined"))
                }
                is PromptEnhanceResult.Error -> {
                    _studioState.update { it.copy(isEnhancingPrompt = false) }
                    _events.tryEmit(UiEvent.ShowMessage(result.message))
                }
            }
        }
    }

    fun generateWallpaper() {
        val current = _studioState.value
        if (current.generationState is GenerationUiState.Loading) return

        if (current.promptMode == PromptMode.REMIX && current.remixSourceBitmap == null) {
            _events.tryEmit(UiEvent.ShowMessage("Pick a photo or tap Remix on any wallpaper first."))
            return
        }

        val promptText = current.effectivePrompt
        if (promptText.isEmpty()) {
            _events.tryEmit(
                UiEvent.ShowMessage("Write a description or switch to Builder for prebuilt options."),
            )
            return
        }

        timerJob?.cancel()
        _studioState.update { it.copy(generationState = GenerationUiState.Loading(elapsedSeconds = 0)) }
        timerJob = viewModelScope.launch {
            var seconds = 0
            while (true) {
                delay(1_000L)
                seconds += 1
                _studioState.update { state ->
                    if (state.generationState is GenerationUiState.Loading) {
                        state.copy(generationState = GenerationUiState.Loading(seconds))
                    } else {
                        state
                    }
                }
            }
        }

        viewModelScope.launch {
            try {
                val activeConfig = aiProviderPreferences.getConfig()
                val result = if (current.promptMode == PromptMode.REMIX && current.remixSourceBitmap != null) {
                    aiRepository.remixWallpaper(
                        config = activeConfig,
                        sourceBitmap = current.remixSourceBitmap,
                        instruction = promptText,
                        aspect = current.selectedAspect,
                        resolution = current.selectedResolution,
                    )
                } else {
                    aiRepository.generateWallpaper(
                        config = activeConfig,
                        userPrompt = promptText,
                        style = current.selectedStyle,
                        aspect = current.selectedAspect,
                        resolution = current.selectedResolution,
                    )
                }
                timerJob?.cancel()
                when (result) {
                    is ImageGenerationResult.Success -> {
                        val savedItem = wallpaperRepository.saveGeneratedWallpaper(
                            bitmap = result.bitmap,
                            prompt = promptText,
                            style = current.selectedStyle,
                            aspect = current.selectedAspect,
                            resolution = current.selectedResolution,
                        )
                        _studioState.update {
                            it.copy(generationState = GenerationUiState.Success(savedItem))
                        }
                    }
                    is ImageGenerationResult.Error -> {
                        _studioState.update {
                            it.copy(generationState = GenerationUiState.Error(result.message))
                        }
                    }
                }
            } catch (e: Exception) {
                timerJob?.cancel()
                _studioState.update {
                    it.copy(
                        generationState = GenerationUiState.Error(
                            e.localizedMessage ?: "Failed to save generated wallpaper.",
                        ),
                    )
                }
            }
        }
    }

    fun toggleFavorite(item: WallpaperItem) {
        viewModelScope.launch {
            val isNowFav = wallpaperRepository.toggleFavorite(item)
            _studioState.update { state ->
                val currentGen = state.generationState
                if (currentGen is GenerationUiState.Success && currentGen.wallpaper.id == item.id) {
                    state.copy(
                        generationState = GenerationUiState.Success(
                            currentGen.wallpaper.copy(isFavorite = isNowFav),
                        ),
                    )
                } else {
                    state
                }
            }
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (isNowFav) "Added to Favorites" else "Removed from Favorites",
                ),
            )
        }
    }

    fun deleteWallpaper(item: WallpaperItem) {
        viewModelScope.launch {
            wallpaperRepository.deleteGenerated(item)
            if (_previewItemId.value == item.id) {
                closePreview()
            }
            _studioState.update { state ->
                val currentGen = state.generationState
                if (currentGen is GenerationUiState.Success && currentGen.wallpaper.id == item.id) {
                    state.copy(generationState = GenerationUiState.Idle)
                } else {
                    state
                }
            }
            _events.tryEmit(
                UiEvent.ShowMessage(
                    if (item.isUserGenerated) "Deleted from device" else "Removed from Favorites",
                ),
            )
        }
    }

    fun downloadWallpaper(item: WallpaperItem) {
        if (_isDownloading.value) return
        viewModelScope.launch {
            _isDownloading.value = true
            val result = deviceHelper.downloadToGallery(item)
            _isDownloading.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Failed to download wallpaper."),
                    )
                },
            )
        }
    }

    fun applyWallpaper(item: WallpaperItem, target: WallpaperTarget) {
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            val result = deviceHelper.setDeviceWallpaper(item, target)
            _isApplying.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Could not set wallpaper."),
                    )
                },
            )
        }
    }

    fun shareWallpaper(item: WallpaperItem) {
        viewModelScope.launch {
            val result = deviceHelper.buildShareIntent(item)
            result.fold(
                onSuccess = { intent -> _events.tryEmit(UiEvent.ShareWallpaper(intent)) },
                onFailure = { err ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Could not share wallpaper."),
                    )
                },
            )
        }
    }

    companion object {
        fun provideFactory(
            aiRepository: WallpaperAiRepository,
            wallpaperRepository: WallpaperRepository,
            deviceHelper: WallpaperDeviceHelper,
            themePreferences: ThemePreferencesRepository,
            aiProviderPreferences: AiProviderPreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PrismWallViewModel(
                    aiRepository = aiRepository,
                    wallpaperRepository = wallpaperRepository,
                    deviceHelper = deviceHelper,
                    themePreferences = themePreferences,
                    aiProviderPreferences = aiProviderPreferences,
                )
            }
        }
    }
}
