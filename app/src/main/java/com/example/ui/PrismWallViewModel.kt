package com.example.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ConnectionTestResult
import com.example.ai.ImageGenerationResult
import com.example.ai.PromptEnhanceResult
import com.example.ai.WallpaperAiRepository
import com.example.data.AccentPalette
import com.example.data.ActiveWallpapersState
import com.example.data.AiProviderConfig
import com.example.data.AiProviderPreferencesRepository
import com.example.data.AiProviderType
import com.example.data.AppliedHistoryItem
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotatePreferencesRepository
import com.example.data.BuilderComposition
import com.example.data.BuilderLighting
import com.example.data.BuilderPalette
import com.example.data.BuilderState
import com.example.data.BuilderSubject
import com.example.data.CollectionPackManager
import com.example.data.CollectionSortOrder
import com.example.data.CollectionSummary
import com.example.data.ColorFamily
import com.example.data.ColorPaletteExtractor
import com.example.data.CuratedCatalog
import com.example.data.CustomEditorLook
import com.example.data.DialogStyle
import com.example.data.ErrorContext
import com.example.data.ExportAspectSize
import com.example.data.ExplorePreferencesRepository
import com.example.data.ExtractedPalette
import com.example.data.FeaturedRotationState
import com.example.data.filterAndSortCollections
import com.example.data.WallpaperMood
import com.example.data.LocalBackupManager
import com.example.data.NegativePromptPreset
import com.example.data.DRAFT_WALLPAPER_ID_PREFIX
import com.example.data.PrismWallDatabase
import com.example.data.PREVIEW_WALLPAPER_ID_PREFIX
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPalettePreset
import com.example.data.ProceduralPattern
import com.example.data.ProceduralPresets
import com.example.data.ProceduralWallpaperEngine
import com.example.data.PromptMode
import com.example.data.PromptRecipe
import com.example.data.RemixPreset
import com.example.data.SnackbarActionType
import com.example.data.StorageStats
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.ThemeSettings
import com.example.data.UserFriendlyErrorMapper
import com.example.data.WallpaperAspect
import com.example.data.WallpaperBlockedBySystemException
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperItem
import com.example.data.WallpaperRepository
import com.example.data.WallpaperResolution
import com.example.data.WallpaperSortOrder
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import com.example.ui.components.ProviderConnectionUiStatus
import com.example.ui.components.VariationsState
import com.example.work.TintaWidgetProvider
import com.example.work.WallpaperRotationScheduler
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.map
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
    data class Success(
        val wallpaper: WallpaperItem,
        val companionHomeWallpaper: WallpaperItem? = null,
    ) : GenerationUiState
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
    val procedural: ProceduralConfig = ProceduralConfig(),
    val proceduralSourceBitmap: Bitmap? = null,
    val proceduralSourceLabel: String = "",
    val isImportingProceduralImage: Boolean = false,
    val isGrabbingPalette: Boolean = false,
    val isPreparingLivePreview: Boolean = false,
    val selectedNegatives: Set<NegativePromptPreset> = setOf(
        NegativePromptPreset.NO_TEXT,
        NegativePromptPreset.NO_BLUR,
    ),
    val customNegative: String = "",
    val generatePairMode: Boolean = false,
    val selectedStyle: WallpaperStyle = WallpaperStyle.ABSTRACT_3D,
    val selectedAspect: WallpaperAspect = WallpaperAspect.PORTRAIT_9_16,
    val selectedResolution: WallpaperResolution = WallpaperResolution.RES_2K,
    val isEnhancingPrompt: Boolean = false,
    val isImportingRemixImage: Boolean = false,
    val enhanceError: String? = null,
    val remixError: String? = null,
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
            PromptMode.PROCEDURAL -> procedural.describePrompt()
        }

    val effectiveNegativePrompt: String
        get() = buildList {
            selectedNegatives.forEach { add(it.avoidPhrase) }
            val extra = customNegative.trim()
            if (extra.isNotEmpty()) add(extra)
        }.joinToString(", ")
}

sealed interface UiEvent {
    data class ShowMessage(
        val message: String,
        val isError: Boolean = false,
        val actionLabel: String? = null,
        val action: SnackbarActionType? = null,
    ) : UiEvent
    data class ShareWallpaper(val intent: Intent) : UiEvent
    data class ShareFile(val intent: Intent, val title: String = "Share file") : UiEvent
    data class LaunchSystemWallpaperPicker(val intent: Intent) : UiEvent
}

class PrismWallViewModel(
    private val appContext: Context,
    private val database: PrismWallDatabase,
    private val aiRepository: WallpaperAiRepository,
    private val wallpaperRepository: WallpaperRepository,
    private val deviceHelper: WallpaperDeviceHelper,
    private val themePreferences: ThemePreferencesRepository,
    private val aiProviderPreferences: AiProviderPreferencesRepository,
    private val autoRotatePreferences: AutoRotatePreferencesRepository,
    private val explorePreferences: ExplorePreferencesRepository,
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

    val autoRotateConfig: StateFlow<AutoRotateConfig> = autoRotatePreferences.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AutoRotateConfig(),
    )

    private val _featuredRotation = MutableStateFlow<FeaturedRotationState?>(null)
    val featuredRotation: StateFlow<FeaturedRotationState?> = _featuredRotation.asStateFlow()
    private var featuredRotationSaveJob: Job? = null

    private val _isRotatingNow = MutableStateFlow(false)
    val isRotatingNow: StateFlow<Boolean> = _isRotatingNow.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.CREATE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _exploreFilter = MutableStateFlow(WallpaperStyle.ALL)
    val exploreFilter: StateFlow<WallpaperStyle> = _exploreFilter.asStateFlow()

    private val _exploreColorFilter = MutableStateFlow(ColorFamily.ALL)
    val exploreColorFilter: StateFlow<ColorFamily> = _exploreColorFilter.asStateFlow()

    private val _exploreMoodFilter = MutableStateFlow(WallpaperMood.ALL)
    val exploreMoodFilter: StateFlow<WallpaperMood> = _exploreMoodFilter.asStateFlow()

    private val _exploreSearchQuery = MutableStateFlow("")
    val exploreSearchQuery: StateFlow<String> = _exploreSearchQuery.asStateFlow()

    private val _exploreSortOrder = MutableStateFlow(WallpaperSortOrder.NEWEST)
    val exploreSortOrder: StateFlow<WallpaperSortOrder> = _exploreSortOrder.asStateFlow()

    private val _favoritesSearchQuery = MutableStateFlow("")
    val favoritesSearchQuery: StateFlow<String> = _favoritesSearchQuery.asStateFlow()

    private val _favoritesSortOrder = MutableStateFlow(WallpaperSortOrder.NEWEST)
    val favoritesSortOrder: StateFlow<WallpaperSortOrder> = _favoritesSortOrder.asStateFlow()

    private val _favoritesStyleFilter = MutableStateFlow(WallpaperStyle.ALL)
    val favoritesStyleFilter: StateFlow<WallpaperStyle> = _favoritesStyleFilter.asStateFlow()

    private val _favoritesColorFilter = MutableStateFlow(ColorFamily.ALL)
    val favoritesColorFilter: StateFlow<ColorFamily> = _favoritesColorFilter.asStateFlow()

    private val _favoritesMoodFilter = MutableStateFlow(WallpaperMood.ALL)
    val favoritesMoodFilter: StateFlow<WallpaperMood> = _favoritesMoodFilter.asStateFlow()

    private val _paletteCache = MutableStateFlow<Map<String, ExtractedPalette>>(emptyMap())

    private val _isImportingLibraryPhoto = MutableStateFlow(false)
    val isImportingLibraryPhoto: StateFlow<Boolean> = _isImportingLibraryPhoto.asStateFlow()

    private val _isExportingMultiSizes = MutableStateFlow(false)
    val isExportingMultiSizes: StateFlow<Boolean> = _isExportingMultiSizes.asStateFlow()

    private val _selectedCollectionId = MutableStateFlow<String?>(null)
    val selectedCollectionId: StateFlow<String?> = _selectedCollectionId.asStateFlow()

    private val _collectionsSearchQuery = MutableStateFlow("")
    val collectionsSearchQuery: StateFlow<String> = _collectionsSearchQuery.asStateFlow()

    private val _collectionsSortOrder = MutableStateFlow(CollectionSortOrder.NEWEST)
    val collectionsSortOrder: StateFlow<CollectionSortOrder> = _collectionsSortOrder.asStateFlow()

    private val _previewItemId = MutableStateFlow<String?>(null)
    private val _previewFallbackItem = MutableStateFlow<WallpaperItem?>(null)
    private val _previewQueueItems = MutableStateFlow<List<WallpaperItem>>(emptyList())

    private val _previewPalette = MutableStateFlow(ExtractedPalette())
    val previewPalette: StateFlow<ExtractedPalette> = _previewPalette.asStateFlow()

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    private val _isApplying = MutableStateFlow(false)
    val isApplying: StateFlow<Boolean> = _isApplying.asStateFlow()

    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _isSavingCopy = MutableStateFlow(false)
    val isSavingCopy: StateFlow<Boolean> = _isSavingCopy.asStateFlow()

    private val _deletingItemId = MutableStateFlow<String?>(null)
    val deletingItemId: StateFlow<String?> = _deletingItemId.asStateFlow()

    private val _isSavingAiConfig = MutableStateFlow(false)
    val isSavingAiConfig: StateFlow<Boolean> = _isSavingAiConfig.asStateFlow()

    private val _aiConnectionStatuses =
        MutableStateFlow<Map<AiProviderType, ProviderConnectionUiStatus>>(emptyMap())
    val aiConnectionStatuses: StateFlow<Map<AiProviderType, ProviderConnectionUiStatus>> =
        _aiConnectionStatuses.asStateFlow()

    private val _isExpandingToFit = MutableStateFlow(false)
    val isExpandingToFit: StateFlow<Boolean> = _isExpandingToFit.asStateFlow()

    private val _variationsState = MutableStateFlow(VariationsState())
    val variationsState: StateFlow<VariationsState> = _variationsState.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _isStorageBusy = MutableStateFlow(false)
    val isStorageBusy: StateFlow<Boolean> = _isStorageBusy.asStateFlow()

    private val _isCollectionPackBusy = MutableStateFlow(false)
    val isCollectionPackBusy: StateFlow<Boolean> = _isCollectionPackBusy.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var timerJob: Job? = null
    private var generationJob: Job? = null
    private var variationsJob: Job? = null
    private var paletteJob: Job? = null

    init {
        viewModelScope.launch {
            val config = runCatching { autoRotatePreferences.getConfig() }.getOrNull()
            if (config != null) {
                runCatching { WallpaperRotationScheduler.reconcileSchedule(appContext, config) }
            }
        }
        viewModelScope.launch {
            runCatching { wallpaperRepository.ensureStarterRecipes() }
        }
        viewModelScope.launch {
            _featuredRotation.value = runCatching {
                explorePreferences.getFeaturedRotation()
            }.getOrDefault(FeaturedRotationState())
        }
        viewModelScope.launch {
            // Index real color/mood palettes for curated catalog and saved wallpapers in background
            indexMissingPalettes(CuratedCatalog.starterWallpapers)
            wallpaperRepository.allSavedFlow.collect { saved ->
                indexMissingPalettes(saved)
            }
        }
    }

    val promptRecipes: StateFlow<List<PromptRecipe>> = wallpaperRepository.promptRecipesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val customEditorLooks: StateFlow<List<CustomEditorLook>> = wallpaperRepository.customEditorLooksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val editConfigs: StateFlow<Map<String, WallpaperEditParams>> = wallpaperRepository.editConfigsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyMap(),
    )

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

    val appliedHistory: StateFlow<List<AppliedHistoryItem>> = wallpaperRepository.appliedHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val activeWallpapers: StateFlow<ActiveWallpapersState> = appliedHistory.map { history ->
        val latestHome = history.firstOrNull {
            it.target == WallpaperTarget.HOME ||
                it.target == WallpaperTarget.BOTH ||
                it.target == WallpaperTarget.PAIRED
        }
        val latestLock = history.firstOrNull {
            it.target == WallpaperTarget.LOCK ||
                it.target == WallpaperTarget.BOTH ||
                it.target == WallpaperTarget.PAIRED
        }
        ActiveWallpapersState(
            homeWallpaperId = latestHome?.wallpaper?.id,
            lockWallpaperId = latestLock?.wallpaper?.id,
            homeTitle = latestHome?.wallpaper?.title,
            lockTitle = latestLock?.wallpaper?.title,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ActiveWallpapersState(),
    )

    val previousAppliedEntry: StateFlow<AppliedHistoryItem?> = appliedHistory.map { history ->
        val latestId = history.firstOrNull()?.wallpaper?.id ?: return@map null
        history.firstOrNull { it.wallpaper.id != latestId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    val collections: StateFlow<List<CollectionSummary>> = wallpaperRepository.collectionsSummaryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val filteredCollections: StateFlow<List<CollectionSummary>> = combine(
        collections,
        _collectionsSearchQuery,
        _collectionsSortOrder,
    ) { cols, query, sort ->
        filterAndSortCollections(cols, query, sort)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    private data class CatalogFilterArgs(
        val query: String,
        val sort: WallpaperSortOrder,
        val color: ColorFamily,
        val mood: WallpaperMood,
    )

    private val favoritesFilterArgs = combine(
        _favoritesSearchQuery,
        _favoritesSortOrder,
        _favoritesStyleFilter,
    ) { query, sort, style ->
        Triple(query, sort, style)
    }

    private val exploreFilterArgs = combine(
        _exploreFilter,
        _exploreColorFilter,
        _exploreMoodFilter,
        _exploreSearchQuery,
        _exploreSortOrder,
    ) { style, color, mood, query, sort ->
        style to CatalogFilterArgs(query, sort, color, mood)
    }

    val filteredFavorites: StateFlow<List<WallpaperItem>> = combine(
        favorites,
        favoritesFilterArgs,
        _paletteCache,
    ) { items, (query, sort, style), palettes ->
        val filtered = if (style == WallpaperStyle.ALL) items else items.filter { it.style == style.displayName }
        applySearchAndSort(filtered, query, sort, palettes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val filteredCreations: StateFlow<List<WallpaperItem>> = combine(
        creations,
        favoritesFilterArgs,
        _paletteCache,
    ) { items, (query, sort, style), palettes ->
        val filtered = if (style == WallpaperStyle.ALL) items else items.filter { it.style == style.displayName }
        applySearchAndSort(filtered, query, sort, palettes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val exploreCatalog: StateFlow<List<WallpaperItem>> = combine(
        savedWallpapers,
        exploreFilterArgs,
        _paletteCache,
    ) { saved, (filter, args), palettes ->
        val savedById = saved.associateBy { it.id }
        val curatedMerged = CuratedCatalog.starterWallpapers.map { starter ->
            val match = savedById[starter.id]
            if (match != null) starter.copy(isFavorite = match.isFavorite) else starter
        }
        val userGenerated = saved.filter { it.isUserGenerated }
        val combined = userGenerated + curatedMerged
        val styleFiltered = if (filter == WallpaperStyle.ALL) {
            combined
        } else {
            combined.filter { it.style == filter.displayName }
        }
        applySearchAndSort(styleFiltered, args.query, args.sort, palettes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CuratedCatalog.starterWallpapers,
    )

    /**
     * Unfiltered Featured pool: user-generated/imported wallpapers first, followed by curated
     * editions. Null until the first database emission so Explore can restore the persisted
     * featured rotation without racing saved wallpapers loading.
     */
    val featuredCatalog: StateFlow<List<WallpaperItem>?> = wallpaperRepository.allSavedFlow.map { saved ->
        val savedById = saved.associateBy { it.id }
        val curatedMerged = CuratedCatalog.starterWallpapers.map { starter ->
            val match = savedById[starter.id]
            if (match != null) starter.copy(isFavorite = match.isFavorite) else starter
        }
        val userGenerated = saved.filter { it.isUserGenerated }
        (userGenerated + curatedMerged).distinctBy { it.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    fun updateFeaturedRotation(wallpaperId: String, elapsedMillis: Long) {
        val state = FeaturedRotationState(
            wallpaperId = wallpaperId,
            elapsedMillis = elapsedMillis.coerceAtLeast(0L),
        )
        _featuredRotation.value = state
        featuredRotationSaveJob?.cancel()
        featuredRotationSaveJob = viewModelScope.launch {
            runCatching {
                explorePreferences.saveFeaturedRotation(state.wallpaperId ?: return@runCatching, state.elapsedMillis)
            }
        }
    }

    val selectedCollectionItems: StateFlow<List<WallpaperItem>> = combine(
        _selectedCollectionId,
        collections,
        savedWallpapers,
        favoritesFilterArgs,
        _paletteCache,
    ) { colId, cols, saved, (query, sort, style), palettes ->
        if (colId == null) return@combine emptyList()
        val col = cols.firstOrNull { it.id == colId } ?: return@combine emptyList()
        val savedById = saved.associateBy { it.id }
        val curatedMerged = CuratedCatalog.starterWallpapers.map { starter ->
            val match = savedById[starter.id]
            if (match != null) starter.copy(isFavorite = match.isFavorite) else starter
        }
        val allItems = (saved.filter { it.isUserGenerated } + curatedMerged).associateBy { it.id }
        val members = col.wallpaperIds.mapNotNull { allItems[it] ?: savedById[it] }
        val filtered = if (style == WallpaperStyle.ALL) members else members.filter { it.style == style.displayName }
        applySearchAndSort(filtered, query, sort, palettes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    val previewItem: StateFlow<WallpaperItem?> = combine(
        _previewItemId,
        _previewFallbackItem,
        savedWallpapers,
        _studioState,
    ) { id, fallback, saved, studio ->
        if (id == null) return@combine null
        resolvePreviewItem(id, fallback, saved, studio)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    val previewItems: StateFlow<List<WallpaperItem>> = combine(
        _previewQueueItems,
        _previewItemId,
        _previewFallbackItem,
        savedWallpapers,
        _studioState,
    ) { queueItems, currentId, fallback, saved, studio ->
        if (currentId == null) return@combine emptyList()
        val items = if (queueItems.isEmpty()) {
            listOfNotNull(fallback ?: saved.firstOrNull { it.id == currentId })
        } else {
            queueItems
        }
        val resolved = items.distinctBy { it.id }.map { queued ->
            resolvePreviewItem(
                id = queued.id,
                fallback = fallback?.takeIf { it.id == queued.id } ?: queued,
                saved = saved,
                studio = studio,
            ) ?: queued
        }
        if (resolved.none { it.id == currentId }) {
            resolvePreviewItem(currentId, fallback, saved, studio)?.let { resolved + it }.orEmpty()
        } else {
            resolved
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    private fun resolvePreviewItem(
        id: String,
        fallback: WallpaperItem?,
        saved: List<WallpaperItem>,
        studio: StudioUiState,
    ): WallpaperItem? =
        saved.firstOrNull { it.id == id }
            ?: CuratedCatalog.starterWallpapers.firstOrNull { it.id == id }
            ?: (studio.generationState as? GenerationUiState.Success)
                ?.wallpaper
                ?.takeIf { it.id == id }
            ?: fallback?.takeIf { it.id == id }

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

    fun setDialogStyle(style: DialogStyle) {
        viewModelScope.launch {
            themePreferences.setDialogStyle(style)
        }
    }

    fun saveAiProviderConfig(config: AiProviderConfig) {
        viewModelScope.launch {
            _isSavingAiConfig.value = true
            runCatching {
                aiProviderPreferences.saveConfig(config)
            }.onSuccess {
                _events.tryEmit(
                    UiEvent.ShowMessage("Active AI provider: ${config.activeProvider.displayName}"),
                )
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't save AI settings. Please try again.")
            }
            _isSavingAiConfig.value = false
        }
    }

    fun testAiProviderAndFetchModels(
        provider: AiProviderType,
        apiKey: String,
        customBaseUrl: String = "",
    ) {
        if (_aiConnectionStatuses.value[provider]?.isTesting == true) return
        viewModelScope.launch {
            _aiConnectionStatuses.update { map ->
                map + (provider to (map[provider] ?: ProviderConnectionUiStatus()).copy(isTesting = true))
            }
            when (val result = aiRepository.testAndFetchModels(provider, apiKey, customBaseUrl)) {
                is ConnectionTestResult.Success -> {
                    _aiConnectionStatuses.update { map ->
                        map + (
                            provider to ProviderConnectionUiStatus(
                                isTesting = false,
                                message = result.message,
                                isError = false,
                                fetchedModels = result.models,
                            )
                            )
                    }
                }
                is ConnectionTestResult.Error -> {
                    _aiConnectionStatuses.update { map ->
                        map + (
                            provider to (map[provider] ?: ProviderConnectionUiStatus()).copy(
                                isTesting = false,
                                message = result.message,
                                isError = true,
                            )
                            )
                    }
                }
            }
        }
    }

    fun clearAiProviderKey(provider: AiProviderType) {
        viewModelScope.launch {
            _isSavingAiConfig.value = true
            runCatching {
                aiProviderPreferences.clearKeyFor(provider)
            }.onSuccess {
                _aiConnectionStatuses.update { it - provider }
                _events.tryEmit(UiEvent.ShowMessage("Removed saved key for ${provider.displayName}"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't remove the saved API key. Please try again.")
            }
            _isSavingAiConfig.value = false
        }
    }

    private fun emitFriendlyError(
        message: String,
        actionLabel: String? = null,
        action: SnackbarActionType? = null,
    ) {
        _events.tryEmit(
            UiEvent.ShowMessage(
                message = message,
                isError = true,
                actionLabel = actionLabel,
                action = action,
            ),
        )
    }

    private fun emitThrowableError(
        throwable: Throwable,
        fallback: String,
        context: ErrorContext = ErrorContext.GENERAL,
        providerName: String? = null,
    ) {
        val friendly = UserFriendlyErrorMapper.fromThrowable(
            throwable = throwable,
            providerName = providerName,
            context = context,
            fallback = fallback,
        )
        emitFriendlyError(friendly.message, friendly.actionLabel, friendly.action)
    }

    fun clearGenerationError() {
        _studioState.update { state ->
            if (state.generationState is GenerationUiState.Error) {
                state.copy(generationState = GenerationUiState.Idle)
            } else {
                state
            }
        }
    }

    fun clearEnhanceError() {
        _studioState.update { it.copy(enhanceError = null) }
    }

    fun clearRemixError() {
        _studioState.update { it.copy(remixError = null) }
    }

    fun cancelGeneration() {
        timerJob?.cancel()
        timerJob = null
        generationJob?.cancel()
        generationJob = null
        _studioState.update { state ->
            if (state.generationState is GenerationUiState.Loading) {
                state.copy(generationState = GenerationUiState.Idle)
            } else {
                state
            }
        }
        _events.tryEmit(UiEvent.ShowMessage("Generation cancelled"))
    }

    fun setPromptMode(mode: PromptMode) {
        _studioState.update { state ->
            if (mode == PromptMode.CUSTOM && state.prompt.isBlank()) {
                state.copy(
                    promptMode = mode,
                    prompt = state.builder.buildPrompt(),
                    enhanceError = null,
                    remixError = null,
                )
            } else {
                state.copy(
                    promptMode = mode,
                    enhanceError = null,
                    remixError = null,
                )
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
        if (_studioState.value.isImportingRemixImage) return
        viewModelScope.launch {
            _studioState.update {
                it.copy(
                    promptMode = PromptMode.REMIX,
                    isImportingRemixImage = true,
                    remixError = null,
                )
            }
            deviceHelper.loadBitmapFromUri(uri).fold(
                onSuccess = { bitmap ->
                    _studioState.update {
                        it.copy(
                            promptMode = PromptMode.REMIX,
                            remixSourceBitmap = bitmap,
                            remixSourceLabel = "Selected photo (${bitmap.width}×${bitmap.height})",
                            isImportingRemixImage = false,
                            remixError = null,
                        )
                    }
                    _selectedTab.value = AppTab.CREATE
                },
                onFailure = { err ->
                    _studioState.update {
                        it.copy(
                            isImportingRemixImage = false,
                            remixError = null,
                        )
                    }
                    emitThrowableError(
                        throwable = err,
                        fallback = "Couldn't load the selected photo. Please try another image.",
                        context = ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    fun loadWallpaperForRemix(item: WallpaperItem) {
        if (_studioState.value.isImportingRemixImage) return
        viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isImportingRemixImage = true,
                    remixError = null,
                )
            }
            runCatching { deviceHelper.loadBitmap(item) }.fold(
                onSuccess = { bitmap ->
                    _studioState.update {
                        it.copy(
                            promptMode = PromptMode.REMIX,
                            remixSourceBitmap = bitmap,
                            remixSourceLabel = item.title,
                            isImportingRemixImage = false,
                            remixError = null,
                        )
                    }
                    closePreview()
                    _selectedTab.value = AppTab.CREATE
                    _events.tryEmit(UiEvent.ShowMessage("Loaded \"${item.title}\" in Remix mode"))
                },
                onFailure = { err ->
                    _studioState.update {
                        it.copy(
                            isImportingRemixImage = false,
                            remixError = null,
                        )
                    }
                    emitThrowableError(
                        throwable = err,
                        fallback = "Couldn't load that image for remix. Please try again.",
                        context = ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    fun clearRemixSource() {
        _studioState.update {
            it.copy(remixSourceBitmap = null, remixSourceLabel = "", remixError = null)
        }
    }

    fun resetCurrentStudioMode() {
        timerJob?.cancel()
        generationJob?.cancel()
        val current = _studioState.value
        val previous = current.generationState as? GenerationUiState.Success
        if (previous != null) {
            discardStudioDrafts(previous.wallpaper, previous.companionHomeWallpaper)
        }
        _studioState.value = StudioUiState(promptMode = current.promptMode)
        _events.tryEmit(UiEvent.ShowMessage("Studio settings reset"))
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
                enhanceError = null,
            )
        }
        _events.tryEmit(UiEvent.ShowMessage("Picked a fresh preset combo"))
    }

    fun editBuilderAsCustomPrompt() {
        _studioState.update { state ->
            state.copy(
                promptMode = PromptMode.CUSTOM,
                prompt = state.builder.buildPrompt(),
                enhanceError = null,
            )
        }
    }

    fun updatePrompt(prompt: String) {
        _studioState.update { it.copy(prompt = prompt, enhanceError = null) }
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

    fun selectProceduralPattern(pattern: ProceduralPattern) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(pattern = pattern),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun selectProceduralPalettePreset(preset: ProceduralPalettePreset) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(
                    hexStops = preset.hexColors,
                    seed = Random.nextLong(10_000L, 999_999L),
                ),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun updateProceduralHexStop(index: Int, hex: String) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            val updated = state.procedural.hexStops.toMutableList()
            if (index in updated.indices) {
                updated[index] = hex
            }
            state.copy(
                procedural = state.procedural.copy(hexStops = updated),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun randomizeProceduralSeed() {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            val currentColors = state.procedural.hexStops.map { it.uppercase() }
            val nextPalette = ProceduralPresets.palettes
                .filter { it.hexColors.map(String::uppercase) != currentColors }
                .randomOrNull()
                ?: ProceduralPresets.palettes.random()
            val nextPattern = ProceduralPattern.entries.random()
            state.copy(
                procedural = state.procedural.copy(
                    pattern = nextPattern,
                    hexStops = nextPalette.hexColors,
                    seed = Random.nextLong(10_000L, 999_999L),
                ),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun resetProceduralDesign() {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = ProceduralConfig(),
                proceduralSourceBitmap = null,
                proceduralSourceLabel = "",
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
        _events.tryEmit(UiEvent.ShowMessage("Design settings reset"))
    }

    fun updateProceduralGrain(grain: Float) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(softGrain = grain.coerceIn(0f, 0.35f)),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun updateProceduralScale(scale: Float) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(patternScale = scale.coerceIn(0.2f, 1f)),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun updateProceduralPhotoOverlay(overlay: Float) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(photoOverlayStrength = overlay.coerceIn(0f, 1f)),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun updateProceduralPhotoBlur(blur: Float) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(photoBlur = blur.coerceIn(0f, 1f)),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun updateProceduralPhotoDim(dim: Float) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                procedural = state.procedural.copy(photoDim = dim.coerceIn(0f, 0.75f)),
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun importPhotoForDesign(uri: Uri) {
        if (_studioState.value.isImportingProceduralImage) return
        viewModelScope.launch {
            _studioState.update { it.copy(isImportingProceduralImage = true) }
            deviceHelper.loadBitmapFromUri(uri).fold(
                onSuccess = { bitmap ->
                    discardCurrentStudioDrafts()
                    _studioState.update { state ->
                        state.copy(
                            promptMode = PromptMode.PROCEDURAL,
                            proceduralSourceBitmap = bitmap,
                            proceduralSourceLabel = "${bitmap.width}×${bitmap.height}",
                            isImportingProceduralImage = false,
                            generationState = if (state.generationState is GenerationUiState.Success) {
                                GenerationUiState.Idle
                            } else {
                                state.generationState
                            },
                        )
                    }
                    _events.tryEmit(UiEvent.ShowMessage("Loaded photo into Design Studio"))
                },
                onFailure = { err ->
                    _studioState.update { it.copy(isImportingProceduralImage = false) }
                    emitThrowableError(
                        throwable = err,
                        fallback = "Couldn't load the selected photo. Please try another image.",
                        context = ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    fun clearProceduralSource() {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                proceduralSourceBitmap = null,
                proceduralSourceLabel = "",
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
    }

    fun matchProceduralPaletteToPhoto() {
        val bitmap = _studioState.value.proceduralSourceBitmap ?: return
        viewModelScope.launch {
            runCatching { ColorPaletteExtractor.extractFromBitmap(bitmap) }
                .onSuccess { palette ->
                    val hexStops = palette.dominantColors.take(4).map { argb ->
                        String.format("#%06X", 0xFFFFFF and argb)
                    }
                    if (hexStops.size >= 2) {
                        val padded = if (hexStops.size < 4) {
                            hexStops + List(4 - hexStops.size) { hexStops.last() }
                        } else {
                            hexStops
                        }
                        discardCurrentStudioDrafts()
                        _studioState.update { state ->
                            state.copy(
                                procedural = state.procedural.copy(hexStops = padded),
                                generationState = if (state.generationState is GenerationUiState.Success) {
                                    GenerationUiState.Idle
                                } else {
                                    state.generationState
                                },
                            )
                        }
                        _events.tryEmit(UiEvent.ShowMessage("Matched color stops to your photo"))
                    }
                }
        }
    }

    fun grabWallpaperColorsToDesign(item: WallpaperItem) {
        if (_studioState.value.isGrabbingPalette) return
        viewModelScope.launch {
            _studioState.update { it.copy(isGrabbingPalette = true) }
            val result = deviceHelper.extractPalette(item)
            _studioState.update { it.copy(isGrabbingPalette = false) }
            result.fold(
                onSuccess = { palette ->
                    val hexStops = palette.dominantColors.take(4).map { argb ->
                        String.format("#%06X", 0xFFFFFF and argb)
                    }
                    if (hexStops.isEmpty()) {
                        _events.tryEmit(UiEvent.ShowMessage("No colors could be extracted from \"${item.title}\".", isError = true))
                        return@fold
                    }
                    val normalized = normalizePaletteStops(hexStops)
                    discardCurrentStudioDrafts()
                    _studioState.update { state ->
                        state.copy(
                            promptMode = PromptMode.PROCEDURAL,
                            procedural = state.procedural.copy(
                                hexStops = normalized,
                                seed = Random.nextLong(10_000L, 999_999L),
                            ),
                            generationState = if (state.generationState is GenerationUiState.Success) {
                                GenerationUiState.Idle
                            } else {
                                state.generationState
                            },
                        )
                    }
                    _events.tryEmit(UiEvent.ShowMessage("Grabbed colors from \"${item.title}\""))
                },
                onFailure = { err ->
                    emitThrowableError(
                        throwable = err,
                        fallback = "Couldn't read colors from that wallpaper.",
                        context = ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    private fun normalizePaletteStops(stops: List<String>): List<String> {
        if (stops.size >= 4) return stops.take(4)
        if (stops.size == 1) {
            val base = ProceduralConfig.parseHexOrNull(stops.first()) ?: 0xFF5642E6.toInt()
            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(base, it) }
            val light = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.72f).coerceIn(0f, 1f), (hsv[2] + 0.18f).coerceIn(0.15f, 1f)))
            val deep = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 18f) % 360f, (hsv[1] * 1.1f).coerceIn(0f, 1f), (hsv[2] * 0.58f).coerceIn(0.06f, 0.9f)))
            val dark = android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 34f) % 360f, (hsv[1] * 0.9f).coerceIn(0f, 1f), (hsv[2] * 0.30f).coerceIn(0.04f, 0.5f)))
            return listOf(stops.first(), ColorPaletteExtractor.colorToHex(light), ColorPaletteExtractor.colorToHex(deep), ColorPaletteExtractor.colorToHex(dark))
        }
        return stops + List(4 - stops.size) { stops.last() }
    }

    fun openProceduralWithPalette(hexStops: List<String>) {
        val cleaned = hexStops.filter { ProceduralConfig.parseHexOrNull(it) != null }.take(4)
        if (cleaned.isEmpty()) return
        val normalizedStops = normalizePaletteStops(cleaned)
        _studioState.update {
            it.copy(
                promptMode = PromptMode.PROCEDURAL,
                procedural = it.procedural.copy(
                    hexStops = normalizedStops,
                    seed = Random.nextLong(10_000L, 999_999L),
                ),
            )
        }
        closePreview()
        _selectedTab.value = AppTab.CREATE
        _events.tryEmit(UiEvent.ShowMessage("Loaded wallpaper colors into Design Studio"))
    }

    fun toggleNegativePreset(preset: NegativePromptPreset) {
        _studioState.update { state ->
            val next = if (preset in state.selectedNegatives) {
                state.selectedNegatives - preset
            } else {
                state.selectedNegatives + preset
            }
            state.copy(selectedNegatives = next)
        }
    }

    fun updateCustomNegative(text: String) {
        _studioState.update { it.copy(customNegative = text) }
    }

    fun toggleGeneratePairMode() {
        _studioState.update { it.copy(generatePairMode = !it.generatePairMode) }
    }

    fun saveCurrentAsRecipe(name: String) {
        val current = _studioState.value
        val promptText = when (current.promptMode) {
            PromptMode.BUILDER -> current.builder.buildPrompt()
            PromptMode.CUSTOM -> current.prompt.trim()
            PromptMode.REMIX -> current.effectivePrompt
            PromptMode.PROCEDURAL -> current.builder.buildPrompt()
        }
        if (promptText.isBlank()) {
            _events.tryEmit(UiEvent.ShowMessage("Enter or build a prompt before saving a recipe.", isError = true))
            return
        }
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.savePromptRecipe(
                    name = name,
                    promptMode = PromptMode.CUSTOM,
                    promptText = promptText,
                    style = current.selectedStyle,
                    negativePresets = current.selectedNegatives,
                    customNegative = current.customNegative,
                )
            }.onSuccess { saved ->
                _events.tryEmit(UiEvent.ShowMessage("Saved recipe \"${saved.name}\""))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't save recipe. Please try again.")
            }
        }
    }

    fun applyRecipe(recipe: PromptRecipe) {
        _studioState.update {
            it.copy(
                promptMode = PromptMode.CUSTOM,
                prompt = recipe.promptText,
                selectedStyle = recipe.style,
                selectedNegatives = recipe.negativePresets,
                customNegative = recipe.customNegative,
                enhanceError = null,
            )
        }
        _selectedTab.value = AppTab.CREATE
        _events.tryEmit(UiEvent.ShowMessage("Loaded recipe \"${recipe.name}\""))
    }

    fun deleteRecipe(id: String) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.deletePromptRecipe(id) }
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Removed recipe")) }
        }
    }

    fun setExploreFilter(style: WallpaperStyle) {
        _exploreFilter.value = style
    }

    fun setExploreColorFilter(family: ColorFamily) {
        _exploreColorFilter.value = family
    }

    fun setExploreMoodFilter(mood: WallpaperMood) {
        _exploreMoodFilter.value = mood
    }

    fun clearExploreFilters() {
        _exploreFilter.value = WallpaperStyle.ALL
        _exploreColorFilter.value = ColorFamily.ALL
        _exploreMoodFilter.value = WallpaperMood.ALL
        _exploreSearchQuery.value = ""
    }

    fun setExploreSearchQuery(query: String) {
        _exploreSearchQuery.value = query
    }

    fun setExploreSortOrder(order: WallpaperSortOrder) {
        _exploreSortOrder.value = order
    }

    fun setFavoritesSearchQuery(query: String) {
        _favoritesSearchQuery.value = query
    }

    fun setFavoritesSortOrder(order: WallpaperSortOrder) {
        _favoritesSortOrder.value = order
    }

    fun setFavoritesStyleFilter(style: WallpaperStyle) {
        _favoritesStyleFilter.value = style
    }

    fun setFavoritesColorFilter(color: ColorFamily) {
        _favoritesColorFilter.value = color
    }

    fun setFavoritesMoodFilter(mood: WallpaperMood) {
        _favoritesMoodFilter.value = mood
    }

    fun clearFavoritesFilters() {
        _favoritesSearchQuery.value = ""
        _favoritesStyleFilter.value = WallpaperStyle.ALL
        _favoritesColorFilter.value = ColorFamily.ALL
        _favoritesMoodFilter.value = WallpaperMood.ALL
    }

    fun setCollectionsSearchQuery(query: String) {
        _collectionsSearchQuery.value = query
    }

    fun setCollectionsSortOrder(order: CollectionSortOrder) {
        _collectionsSortOrder.value = order
    }

    fun importPhotoToLibrary(uri: Uri) {
        if (_isImportingLibraryPhoto.value) return
        viewModelScope.launch {
            _isImportingLibraryPhoto.value = true
            deviceHelper.loadBitmapFromUri(uri).fold(
                onSuccess = { bitmap ->
                    val savedResult = runCatching {
                        wallpaperRepository.saveImportedPhoto(bitmap, "Imported Photo")
                    }
                    if (!bitmap.isRecycled) bitmap.recycle()
                    _isImportingLibraryPhoto.value = false
                    savedResult.fold(
                        onSuccess = {
                            _events.tryEmit(UiEvent.ShowMessage("Imported photo into Creations"))
                        },
                        onFailure = { err ->
                            emitThrowableError(
                                throwable = err,
                                fallback = "Couldn't save the imported photo locally.",
                                context = ErrorContext.MEDIA_IO,
                            )
                        },
                    )
                },
                onFailure = { err ->
                    _isImportingLibraryPhoto.value = false
                    emitThrowableError(
                        throwable = err,
                        fallback = "Couldn't load the selected photo. Please try another image.",
                        context = ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    fun importSharedImages(uris: List<Uri>) {
        val targets = uris.distinct()
        if (targets.isEmpty() || _isImportingLibraryPhoto.value) return
        viewModelScope.launch {
            _isImportingLibraryPhoto.value = true
            var imported = 0
            var firstError: Throwable? = null

            targets.forEach { uri ->
                val loadResult = deviceHelper.loadBitmapFromUri(uri)
                val bitmap = loadResult.getOrNull()
                if (bitmap == null) {
                    firstError = firstError ?: loadResult.exceptionOrNull()
                    return@forEach
                }
                val saveResult = runCatching {
                    wallpaperRepository.saveImportedPhoto(bitmap, "Shared Photo")
                }
                if (!bitmap.isRecycled) bitmap.recycle()
                saveResult.fold(
                    onSuccess = { imported += 1 },
                    onFailure = { err -> firstError = firstError ?: err },
                )
            }

            _isImportingLibraryPhoto.value = false
            val skipped = targets.size - imported
            when {
                imported > 0 -> {
                    val message = when {
                        skipped > 0 -> "Imported $imported shared photos · skipped $skipped"
                        imported == 1 -> "Imported shared photo into Creations"
                        else -> "Imported $imported shared photos into Creations"
                    }
                    _events.tryEmit(UiEvent.ShowMessage(message))
                }
                firstError != null -> {
                    emitThrowableError(
                        throwable = firstError,
                        fallback = "Couldn't import the shared image. Please try another image.",
                        context = ErrorContext.MEDIA_IO,
                    )
                }
            }
        }
    }

    fun batchSetFavorites(items: List<WallpaperItem>, favorite: Boolean = true) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.setFavoritesBatch(items, favorite)
            }.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage("Updated ${items.size} favorite(s)"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't update favorites.")
            }
        }
    }

    fun batchAddToCollection(collectionId: String, items: List<WallpaperItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.addItemsToCollection(collectionId, items)
            }.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage("Added ${items.size} wallpaper(s) to collection"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't add selection to collection.")
            }
        }
    }

    fun removeFromCollection(
        collectionId: String,
        item: WallpaperItem,
        collectionName: String? = null,
    ) {
        removeItemsFromCollection(collectionId, listOf(item), collectionName)
    }

    fun removeItemsFromCollection(
        collectionId: String,
        items: List<WallpaperItem>,
        collectionName: String? = null,
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.removeItemsFromCollection(collectionId, items)
            }.onSuccess {
                val label = collectionName?.trim()?.takeIf { it.isNotEmpty() }?.let { " from \"$it\"" }.orEmpty()
                _events.tryEmit(UiEvent.ShowMessage("Removed ${items.size} wallpaper(s)$label"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't remove selection from collection.")
            }
        }
    }

    fun batchDeleteWallpapers(items: List<WallpaperItem>) {
        val deletable = items.filter { it.isUserGenerated }
        if (deletable.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.deleteWallpapersBatch(deletable)
            }.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage("Deleted ${deletable.size} wallpaper(s)"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't delete selected wallpapers.", ErrorContext.MEDIA_IO)
            }
        }
    }

    fun importDesignPreset(config: ProceduralConfig) {
        discardCurrentStudioDrafts()
        _studioState.update { state ->
            state.copy(
                promptMode = PromptMode.PROCEDURAL,
                procedural = config,
                generationState = if (state.generationState is GenerationUiState.Success) {
                    GenerationUiState.Idle
                } else {
                    state.generationState
                },
            )
        }
        _events.tryEmit(UiEvent.ShowMessage("Loaded preset \"${config.deriveTitle()}\""))
    }

    fun exportWallpaperMultipleSizes(
        item: WallpaperItem,
        editParams: WallpaperEditParams,
        sizes: List<ExportAspectSize>,
    ) {
        if (_isExportingMultiSizes.value || sizes.isEmpty()) return
        viewModelScope.launch {
            _isExportingMultiSizes.value = true
            val result = deviceHelper.exportMultipleSizes(item, editParams, sizes)
            _isExportingMultiSizes.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't export all screen sizes.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun exportDesignMultipleSizes(sizes: List<ExportAspectSize>) {
        if (_isExportingMultiSizes.value || sizes.isEmpty()) return
        val current = _studioState.value
        viewModelScope.launch {
            _isExportingMultiSizes.value = true
            val result = deviceHelper.exportProceduralMultipleSizes(
                config = current.procedural,
                sizes = sizes,
                sourcePhoto = current.proceduralSourceBitmap,
            )
            _isExportingMultiSizes.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't export design sizes.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun emitToast(message: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.ShowMessage(message, isError = isError))
    }

    fun skipCurrentRotatedWallpaper() {
        if (_isRotatingNow.value) return
        viewModelScope.launch {
            _isRotatingNow.value = true
            val result = WallpaperRotationScheduler.skipAndRotateNow(appContext)
            _isRotatingNow.value = false
            result.fold(
                onSuccess = { item ->
                    _events.tryEmit(UiEvent.ShowMessage("Skipped · Rotated to \"${item.title}\""))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't skip to another wallpaper right now.")
                },
            )
        }
    }

    fun clearSkippedWallpapers() {
        viewModelScope.launch {
            runCatching { autoRotatePreferences.clearSkippedWallpapers() }
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Cleared skipped wallpapers")) }
                .onFailure { err -> emitThrowableError(err, "Couldn't reset skipped list.") }
        }
    }

    fun selectCollection(id: String?) {
        _selectedCollectionId.value = id
    }

    fun createCollection(name: String, addItems: List<WallpaperItem> = emptyList()) {
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val id = wallpaperRepository.createCollection(name)
                if (addItems.isNotEmpty()) {
                    wallpaperRepository.addItemsToCollection(id, addItems)
                }
                id
            }.onSuccess {
                val msg = when {
                    addItems.size == 1 -> "Created \"${name.trim()}\" & added wallpaper"
                    addItems.size > 1 -> "Created \"${name.trim()}\" & added ${addItems.size} wallpapers"
                    else -> "Created collection \"${name.trim()}\""
                }
                _events.tryEmit(UiEvent.ShowMessage(msg))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't create collection. Please try again.")
            }
        }
    }

    fun exportCollectionPack(collectionId: String, uri: Uri) {
        if (_isCollectionPackBusy.value) return
        viewModelScope.launch {
            _isCollectionPackBusy.value = true
            val result = CollectionPackManager.exportCollectionPack(
                context = appContext,
                destUri = uri,
                collectionId = collectionId,
                db = database,
                deviceHelper = deviceHelper,
            )
            _isCollectionPackBusy.value = false
            result.fold(
                onSuccess = { summary ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(
                            "Exported \"${summary.collectionName}\" (${summary.wallpaperCount} wallpapers, ${summary.imageCount} images)",
                        ),
                    )
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't export the collection pack. Check storage and try again.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun shareCollectionPack(collectionId: String) {
        if (_isCollectionPackBusy.value) return
        viewModelScope.launch {
            _isCollectionPackBusy.value = true
            val packsDir = deviceHelper.collectionPacksDir
            val staleBefore = System.currentTimeMillis() - 60 * 60 * 1000L
            packsDir.listFiles()?.forEach { file ->
                if (file.lastModified() < staleBefore) runCatching { file.delete() }
            }
            val destFile = File(packsDir, "collection_${collectionId}_${System.currentTimeMillis()}.tinta-pack.zip")
            val result = CollectionPackManager.exportCollectionPackToFile(
                destFile = destFile,
                collectionId = collectionId,
                db = database,
                deviceHelper = deviceHelper,
            )
            _isCollectionPackBusy.value = false
            result.fold(
                onSuccess = { summary ->
                    val shareResult = runCatching {
                        val uri = FileProvider.getUriForFile(
                            appContext,
                            "${appContext.packageName}.fileprovider",
                            destFile,
                        )
                        Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Tinta collection: ${summary.collectionName}")
                            clipData = ClipData.newRawUri("Tinta collection pack", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    shareResult.fold(
                        onSuccess = { intent ->
                            _events.tryEmit(UiEvent.ShareFile(intent, "Share collection pack"))
                        },
                        onFailure = { err ->
                            runCatching { destFile.delete() }
                            emitThrowableError(err, "Couldn't share the collection pack. Please try again.", ErrorContext.MEDIA_IO)
                        },
                    )
                },
                onFailure = { err ->
                    runCatching { destFile.delete() }
                    emitThrowableError(err, "Couldn't prepare the collection pack for sharing.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun importCollectionPack(uri: Uri) {
        if (_isCollectionPackBusy.value) return
        viewModelScope.launch {
            _isCollectionPackBusy.value = true
            val result = CollectionPackManager.importCollectionPack(
                context = appContext,
                sourceUri = uri,
                db = database,
                deviceHelper = deviceHelper,
            )
            _storageStats.value = deviceHelper.computeStorageStats()
            _isCollectionPackBusy.value = false
            result.fold(
                onSuccess = { summary ->
                    _selectedCollectionId.value = summary.collectionId
                    selectTab(AppTab.FAVORITES)
                    val details = if (summary.wallpapersReused > 0) {
                        "${summary.wallpapersAdded} new, ${summary.wallpapersReused} existing"
                    } else {
                        "${summary.wallpaperCount} wallpapers"
                    }
                    _events.tryEmit(
                        UiEvent.ShowMessage("Imported collection \"${summary.collectionName}\" ($details)"),
                    )
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't import the collection pack. Select a valid Tinta pack file.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun renameCollection(id: String, newName: String) {
        if (newName.trim().isEmpty()) return
        viewModelScope.launch {
            runCatching { wallpaperRepository.renameCollection(id, newName) }
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Renamed collection")) }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't rename collection. Please try again.")
                }
        }
    }

    fun deleteCollection(id: String) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.deleteCollection(id) }
                .onSuccess {
                    if (_selectedCollectionId.value == id) {
                        _selectedCollectionId.value = null
                    }
                    _events.tryEmit(UiEvent.ShowMessage("Collection deleted"))
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't delete collection. Please try again.")
                }
        }
    }

    fun toggleItemInCollection(collectionId: String, item: WallpaperItem) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.toggleItemInCollection(collectionId, item) }
                .onSuccess { added ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(
                            if (added) "Saved to collection" else "Removed from collection",
                        ),
                    )
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't update collection. Please try again.")
                }
        }
    }

    private suspend fun indexMissingPalettes(items: List<WallpaperItem>) {
        val existing = _paletteCache.value
        val missing = items.filter { it.id !in existing && (!it.localPath.isNullOrBlank() || it.drawableRes != null) }
        if (missing.isEmpty()) return
        val extracted = mutableMapOf<String, ExtractedPalette>()
        for (item in missing) {
            deviceHelper.extractPalette(item).onSuccess { palette ->
                extracted[item.id] = palette
            }
        }
        if (extracted.isNotEmpty()) {
            _paletteCache.update { it + extracted }
        }
    }

    private fun applySearchAndSort(
        items: List<WallpaperItem>,
        query: String,
        sort: WallpaperSortOrder,
        palettes: Map<String, ExtractedPalette>,
    ): List<WallpaperItem> {
        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) {
            items
        } else {
            items.filter { item ->
                val palette = palettes[item.id]
                val colorLabel = (palette?.primaryFamily ?: ColorPaletteExtractor.guessFamilyForCatalogItem(item)).label.lowercase()
                val moodLabel = (palette?.mood ?: ColorPaletteExtractor.guessMoodForCatalogItem(item)).label.lowercase()
                item.title.lowercase().contains(q) ||
                    item.prompt.lowercase().contains(q) ||
                    item.style.lowercase().contains(q) ||
                    item.resolution.lowercase().contains(q) ||
                    item.aspectRatio.lowercase().contains(q) ||
                    colorLabel.contains(q) ||
                    moodLabel.contains(q)
            }
        }
        return when (sort) {
            WallpaperSortOrder.NEWEST -> searched
            WallpaperSortOrder.TITLE_AZ -> searched.sortedBy { it.title.lowercase() }
            WallpaperSortOrder.RESOLUTION -> searched.sortedWith(
                compareByDescending<WallpaperItem> { resolutionRank(it.resolution) }
                    .thenBy { it.title.lowercase() },
            )
        }
    }

    private fun resolutionRank(label: String): Int = when {
        label.contains("4K", ignoreCase = true) -> 4
        label.contains("2K", ignoreCase = true) -> 2
        else -> 1
    }

    fun openPreview(item: WallpaperItem, queue: List<WallpaperItem> = emptyList()) {
        val previousFallback = _previewFallbackItem.value
        if (previousFallback != null && previousFallback.id != item.id) {
            discardPreviewDraftIfUnsaved(previousFallback)
        }
        val ordered = queue.distinctBy { it.id }
        _previewQueueItems.value = when {
            ordered.isEmpty() -> listOf(item)
            ordered.any { it.id == item.id } -> ordered
            else -> listOf(item) + ordered
        }
        _previewFallbackItem.value = item
        _previewItemId.value = item.id
        loadPreviewPalette(item)
    }

    fun onPreviewPageChanged(item: WallpaperItem) {
        if (_previewItemId.value == item.id) return
        _previewFallbackItem.value = item
        _previewItemId.value = item.id
        loadPreviewPalette(item)
    }

    private fun loadPreviewPalette(item: WallpaperItem) {
        _previewPalette.value = _paletteCache.value[item.id] ?: ExtractedPalette()
        paletteJob?.cancel()
        paletteJob = viewModelScope.launch {
            deviceHelper.extractPalette(item).onSuccess { palette ->
                _paletteCache.update { it + (item.id to palette) }
                if (_previewItemId.value == item.id) {
                    _previewPalette.value = palette
                }
            }
        }
    }

    fun closePreview() {
        paletteJob?.cancel()
        val currentId = _previewItemId.value
        val fallback = _previewFallbackItem.value
        if (fallback != null && fallback.id == currentId) {
            discardPreviewDraftIfUnsaved(fallback)
        }
        _previewItemId.value = null
        _previewFallbackItem.value = null
        _previewQueueItems.value = emptyList()
        _previewPalette.value = ExtractedPalette()
    }

    private fun discardPreviewDraftIfUnsaved(item: WallpaperItem) {
        if (!item.id.startsWith(PREVIEW_WALLPAPER_ID_PREFIX)) return
        discardUnsavedDraft(item)
    }

    private fun discardStudioDrafts(vararg items: WallpaperItem?) {
        items.filterNotNull()
            .filter { it.id.startsWith(DRAFT_WALLPAPER_ID_PREFIX) }
            .forEach(::discardUnsavedDraft)
    }

    private fun discardCurrentStudioDrafts() {
        val previous = _studioState.value.generationState as? GenerationUiState.Success ?: return
        discardStudioDrafts(previous.wallpaper, previous.companionHomeWallpaper)
    }

    private fun discardUnsavedDraft(item: WallpaperItem) {
        viewModelScope.launch {
            if (!wallpaperRepository.isWallpaperSaved(item.id)) {
                deviceHelper.deleteInternalFile(item.localPath)
                _paletteCache.update { it - item.id }
            }
        }
    }

    private fun isTransientWallpaper(item: WallpaperItem): Boolean =
        item.id.startsWith(PREVIEW_WALLPAPER_ID_PREFIX) ||
            item.id.startsWith(DRAFT_WALLPAPER_ID_PREFIX)

    fun usePromptInStudio(item: WallpaperItem) {
        val matchedStyle = WallpaperStyle.entries.firstOrNull { it.displayName == item.style }
            ?: WallpaperStyle.ABSTRACT_3D
        _studioState.update {
            it.copy(
                promptMode = PromptMode.CUSTOM,
                prompt = item.prompt,
                selectedStyle = matchedStyle,
                enhanceError = null,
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
                    enhanceError = null,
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
                        it.copy(
                            prompt = result.enhancedPrompt,
                            isEnhancingPrompt = false,
                            enhanceError = null,
                        )
                    }
                    _events.tryEmit(UiEvent.ShowMessage("Prompt refined"))
                }
                is PromptEnhanceResult.Error -> {
                    _studioState.update {
                        it.copy(
                            isEnhancingPrompt = false,
                            enhanceError = null,
                        )
                    }
                    emitFriendlyError(result.message, result.actionLabel, result.action)
                }
            }
        }
    }

    fun generateWallpaper() {
        val current = _studioState.value
        if (current.generationState is GenerationUiState.Loading) return

        // Live Design direct export helpers handle Design tab actions; keep procedural fallback if invoked directly.
        if (current.promptMode == PromptMode.PROCEDURAL) {
            previewLiveDesign()
            return
        }

        if (current.promptMode == PromptMode.REMIX && current.remixSourceBitmap == null) {
            _studioState.update { it.copy(remixError = null) }
            emitFriendlyError("Pick a photo first to start remixing.")
            return
        }

        val promptText = current.effectivePrompt
        if (promptText.isEmpty()) {
            _studioState.update { it.copy(enhanceError = null) }
            emitFriendlyError("Add a prompt description or switch to Build mode first.")
            return
        }

        val activeAiConfig = aiProviderConfig.value
        if (!activeAiConfig.hasKeyFor(activeAiConfig.activeProvider)) {
            val previous = current.generationState as? GenerationUiState.Success
            if (previous != null) {
                discardStudioDrafts(previous.wallpaper, previous.companionHomeWallpaper)
            }
            _studioState.update { it.copy(generationState = GenerationUiState.Idle) }
            emitFriendlyError(
                message = "Add your ${activeAiConfig.activeProvider.displayName} API key in AI Settings to get started.",
                actionLabel = "Settings",
                action = SnackbarActionType.OPEN_AI_SETTINGS,
            )
            return
        }

        val negativePrompt = current.effectiveNegativePrompt

        val previous = current.generationState as? GenerationUiState.Success
        if (previous != null) {
            discardStudioDrafts(previous.wallpaper, previous.companionHomeWallpaper)
        }

        timerJob?.cancel()
        generationJob?.cancel()
        _studioState.update {
            it.copy(
                enhanceError = null,
                remixError = null,
                generationState = GenerationUiState.Loading(elapsedSeconds = 0),
            )
        }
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

        generationJob = viewModelScope.launch {
            try {
                val activeConfig = aiProviderPreferences.getConfig()
                val result = if (current.promptMode == PromptMode.REMIX && current.remixSourceBitmap != null) {
                    aiRepository.remixWallpaper(
                        config = activeConfig,
                        sourceBitmap = current.remixSourceBitmap,
                        instruction = promptText,
                        aspect = current.selectedAspect,
                        resolution = current.selectedResolution,
                        negativePrompt = negativePrompt,
                    )
                } else {
                    aiRepository.generateWallpaper(
                        config = activeConfig,
                        userPrompt = promptText,
                        style = current.selectedStyle,
                        aspect = current.selectedAspect,
                        resolution = current.selectedResolution,
                        negativePrompt = negativePrompt,
                    )
                }
                when (result) {
                    is ImageGenerationResult.Success -> {
                        val generatedItem = wallpaperRepository.createDraftWallpaper(
                            bitmap = result.bitmap,
                            prompt = promptText,
                            style = current.selectedStyle,
                            aspect = current.selectedAspect,
                            resolution = current.selectedResolution,
                        )

                        var companionHome: WallpaperItem? = null
                        if (current.generatePairMode && current.promptMode != PromptMode.REMIX) {
                            val homePrompt =
                                "Calm minimal atmospheric color-field and soft gradient companion matching the palette and mood of: $promptText. Generous uncluttered negative space behind home screen app icons, serene texture"
                            val homeResult = aiRepository.generateWallpaper(
                                config = activeConfig,
                                userPrompt = homePrompt,
                                style = current.selectedStyle,
                                aspect = current.selectedAspect,
                                resolution = current.selectedResolution,
                                negativePrompt = "$negativePrompt, busy center detail, harsh contrast",
                            )
                            if (homeResult is ImageGenerationResult.Success) {
                                companionHome = wallpaperRepository.createDraftWallpaper(
                                    bitmap = homeResult.bitmap,
                                    prompt = homePrompt,
                                    style = current.selectedStyle,
                                    aspect = current.selectedAspect,
                                    resolution = current.selectedResolution,
                                    titleOverride = "${generatedItem.title} (Home)",
                                )
                            }
                        }
                        timerJob?.cancel()
                        _studioState.update {
                            it.copy(
                                generationState = GenerationUiState.Success(
                                    wallpaper = generatedItem,
                                    companionHomeWallpaper = companionHome,
                                ),
                            )
                        }
                        if (current.generatePairMode && companionHome == null) {
                            _events.tryEmit(UiEvent.ShowMessage("Generated hero wallpaper (Home companion skipped)"))
                        }
                    }
                    is ImageGenerationResult.Error -> {
                        timerJob?.cancel()
                        _studioState.update {
                            it.copy(generationState = GenerationUiState.Idle)
                        }
                        emitFriendlyError(result.message, result.actionLabel, result.action)
                    }
                }
            } catch (e: CancellationException) {
                timerJob?.cancel()
                throw e
            } catch (e: Exception) {
                timerJob?.cancel()
                _studioState.update {
                    it.copy(generationState = GenerationUiState.Idle)
                }
                emitThrowableError(
                    throwable = e,
                    fallback = "Couldn't save your wallpaper. Please try again.",
                    context = ErrorContext.IMAGE_GENERATION,
                )
            } finally {
                timerJob?.cancel()
                timerJob = null
                generationJob = null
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
        if (_deletingItemId.value != null) return
        viewModelScope.launch {
            _deletingItemId.value = item.id
            runCatching {
                wallpaperRepository.deleteGenerated(item)
            }.onSuccess {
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
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't delete wallpaper. Please try again.")
            }
            _deletingItemId.value = null
        }
    }

    fun downloadWallpaper(item: WallpaperItem, editParams: WallpaperEditParams? = null) {
        if (_isDownloading.value) return
        viewModelScope.launch {
            _isDownloading.value = true
            val result = deviceHelper.downloadToGallery(item, editParams)
            _isDownloading.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    emitThrowableError(
                        err,
                        "Couldn't save wallpaper to gallery. Please try again.",
                        ErrorContext.MEDIA_IO,
                    )
                },
            )
        }
    }

    fun saveEditConfig(wallpaperId: String, params: WallpaperEditParams) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.saveEditConfig(wallpaperId, params) }
                .onSuccess {
                    _events.tryEmit(
                        UiEvent.ShowMessage(
                            if (params.isModified) "Saved edit preset for this wallpaper" else "Cleared saved edits",
                        ),
                    )
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't save your edits. Please try again.")
                }
        }
    }

    fun saveCustomEditorLook(name: String, params: WallpaperEditParams) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.saveCustomEditorLook(name, params) }
                .onSuccess { look ->
                    _events.tryEmit(UiEvent.ShowMessage("Saved look \"${look.name}\""))
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't save custom look. Please try again.")
                }
        }
    }

    fun deleteCustomEditorLook(id: String) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.deleteCustomEditorLook(id) }
                .onSuccess { _events.tryEmit(UiEvent.ShowMessage("Removed saved look")) }
                .onFailure { err -> emitThrowableError(err, "Couldn't remove look.") }
        }
    }

    fun applyCustomLookToCollection(collectionId: String, collectionName: String, look: CustomEditorLook) {
        viewModelScope.launch {
            runCatching { wallpaperRepository.applyCustomLookToCollection(collectionId, look) }
                .onSuccess { count ->
                    val label = if (count == 1) "1 wallpaper" else "$count wallpapers"
                    _events.tryEmit(UiEvent.ShowMessage("Applied \"${look.name}\" to $label in $collectionName"))
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't apply look to collection.")
                }
        }
    }

    fun saveEditedCopy(item: WallpaperItem, params: WallpaperEditParams) {
        if (_isSavingCopy.value) return
        viewModelScope.launch {
            _isSavingCopy.value = true
            runCatching { wallpaperRepository.saveEditedCopy(item, params) }
                .onSuccess { copy ->
                    refreshStorageStats()
                    _events.tryEmit(UiEvent.ShowMessage("Saved copy \"${copy.title}\" to Creations"))
                }
                .onFailure { err ->
                    emitThrowableError(
                        err,
                        "Couldn't save edited copy. Please try again.",
                        ErrorContext.MEDIA_IO,
                    )
                }
            _isSavingCopy.value = false
        }
    }

    fun applyWallpaper(
        item: WallpaperItem,
        target: WallpaperTarget,
        editParams: WallpaperEditParams = WallpaperEditParams(),
    ) {
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            val resolvedItem = persistTransientWallpaperIfNeeded(item)
            val result = deviceHelper.setDeviceWallpaper(resolvedItem, target, editParams)
            _isApplying.value = false
            result.fold(
                onSuccess = { msg ->
                    runCatching {
                        wallpaperRepository.recordAppliedWallpaper(resolvedItem, target)
                        TintaWidgetProvider.refreshAllWidgets(appContext)
                    }
                    _events.tryEmit(UiEvent.ShowMessage(msg))
                },
                onFailure = { err ->
                    if (err is WallpaperBlockedBySystemException) {
                        openSystemWallpaperPicker(resolvedItem, editParams)
                    } else {
                        emitThrowableError(err, "Couldn't set wallpaper. Try the system picker.")
                    }
                },
            )
        }
    }

    fun openSystemWallpaperPicker(
        item: WallpaperItem,
        editParams: WallpaperEditParams = WallpaperEditParams(),
    ) {
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            val resolvedItem = persistTransientWallpaperIfNeeded(item)
            val intentResult = deviceHelper.buildSystemWallpaperIntent(resolvedItem, editParams)
            _isApplying.value = false
            intentResult.fold(
                onSuccess = { intent ->
                    _events.tryEmit(UiEvent.LaunchSystemWallpaperPicker(intent))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't open the system wallpaper picker.")
                },
            )
        }
    }

    private suspend fun persistTransientWallpaperIfNeeded(item: WallpaperItem): WallpaperItem {
        if (!isTransientWallpaper(item)) return item
        return runCatching { wallpaperRepository.ensureWallpaperSaved(item) }.getOrDefault(item)
    }

    fun saveGeneratedWallpaperToLibrary(items: List<WallpaperItem>) {
        val uniqueItems = items.distinctBy { it.id }
        if (uniqueItems.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                var newlySaved = 0
                uniqueItems.forEach { item ->
                    if (!wallpaperRepository.isWallpaperSaved(item.id)) {
                        wallpaperRepository.ensureWallpaperSaved(item)
                        newlySaved += 1
                    }
                }
                newlySaved
            }.onSuccess { savedCount ->
                refreshStorageStats()
                val message = when {
                    savedCount == 0 -> "Already in Library"
                    savedCount == 1 -> "Saved to Library"
                    else -> "Saved $savedCount wallpapers to Library"
                }
                _events.tryEmit(UiEvent.ShowMessage(message))
            }.onFailure { err ->
                emitThrowableError(
                    throwable = err,
                    fallback = "Couldn't save to Library. Please try again.",
                    context = ErrorContext.MEDIA_IO,
                )
            }
        }
    }

    fun previewLiveDesign(calmHomeVariant: Boolean = false) {
        val current = _studioState.value
        if (current.isPreparingLivePreview) return
        viewModelScope.launch {
            _studioState.update { it.copy(isPreparingLivePreview = true) }
            runCatching {
                renderLiveDesignItem(
                    current = current,
                    calmHomeVariant = calmHomeVariant,
                    persistInLibrary = false,
                )
            }.onSuccess { item ->
                _studioState.update { it.copy(isPreparingLivePreview = false) }
                openPreview(item)
            }.onFailure { err ->
                _studioState.update { it.copy(isPreparingLivePreview = false) }
                emitThrowableError(err, "Couldn't open design preview. Please try again.")
            }
        }
    }

    fun saveLiveDesignToLibrary() {
        if (_isDownloading.value) return
        val current = _studioState.value
        viewModelScope.launch {
            _isDownloading.value = true
            val result = runCatching {
                renderAndSaveLiveDesign(current, calmHomeVariant = false)
            }
            _isDownloading.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(UiEvent.ShowMessage("Saved to Library"))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't save your design to Library. Please try again.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun downloadLiveDesign() {
        if (_isDownloading.value) return
        val current = _studioState.value
        viewModelScope.launch {
            _isDownloading.value = true
            val result = runCatching {
                val bitmap = renderLiveDesignBitmap(current, calmHomeVariant = false)
                try {
                    deviceHelper.downloadBitmapToGallery(
                        bitmap = bitmap,
                        title = current.procedural.deriveTitle(),
                    ).getOrThrow()
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            _isDownloading.value = false
            result.fold(
                onSuccess = { msg -> _events.tryEmit(UiEvent.ShowMessage(msg)) },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't download your design. Please try again.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun applyLiveDesign(target: WallpaperTarget) {
        if (_isApplying.value) return
        val current = _studioState.value
        viewModelScope.launch {
            _isApplying.value = true
            var renderedHero: WallpaperItem? = null
            val result = runCatching {
                val hero = renderAndSaveLiveDesign(current, calmHomeVariant = false)
                renderedHero = hero
                val msg = deviceHelper.setDeviceWallpaper(hero, target, WallpaperEditParams()).getOrThrow()
                hero to msg
            }
            _isApplying.value = false
            result.fold(
                onSuccess = { (hero, msg) ->
                    runCatching {
                        wallpaperRepository.recordAppliedWallpaper(hero, target)
                        TintaWidgetProvider.refreshAllWidgets(appContext)
                    }
                    _events.tryEmit(UiEvent.ShowMessage(msg))
                },
                onFailure = { err ->
                    val hero = renderedHero
                    if (err is WallpaperBlockedBySystemException && hero != null) {
                        openSystemWallpaperPicker(hero, WallpaperEditParams())
                    } else {
                        emitThrowableError(err, "Couldn't set wallpaper. Try the system picker.")
                    }
                },
            )
        }
    }

    fun applyLiveDesignPair() {
        if (_isApplying.value) return
        val current = _studioState.value
        viewModelScope.launch {
            _isApplying.value = true
            val result = runCatching {
                val lockItem = renderAndSaveLiveDesign(current, calmHomeVariant = false)
                val homeItem = renderAndSaveLiveDesign(current, calmHomeVariant = true)
                val msg = deviceHelper.setPairedWallpapers(lockItem, homeItem).getOrThrow()
                Triple(lockItem, homeItem, msg)
            }
            _isApplying.value = false
            result.fold(
                onSuccess = { (lockItem, homeItem, msg) ->
                    runCatching {
                        wallpaperRepository.recordAppliedWallpaper(lockItem, WallpaperTarget.LOCK)
                        wallpaperRepository.recordAppliedWallpaper(homeItem, WallpaperTarget.HOME)
                        TintaWidgetProvider.refreshAllWidgets(appContext)
                    }
                    _events.tryEmit(UiEvent.ShowMessage(msg))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't apply the Lock & Home pair.")
                },
            )
        }
    }

    private suspend fun renderLiveDesignBitmap(
        current: StudioUiState,
        calmHomeVariant: Boolean,
    ) = ProceduralWallpaperEngine.generate(
        config = current.procedural,
        aspect = current.selectedAspect,
        resolution = current.selectedResolution,
        calmHomeVariant = calmHomeVariant,
        sourcePhoto = current.proceduralSourceBitmap,
    )

    private suspend fun renderAndSaveLiveDesign(
        current: StudioUiState,
        calmHomeVariant: Boolean,
    ): WallpaperItem = renderLiveDesignItem(
        current = current,
        calmHomeVariant = calmHomeVariant,
        persistInLibrary = true,
    )

    private suspend fun renderLiveDesignItem(
        current: StudioUiState,
        calmHomeVariant: Boolean,
        persistInLibrary: Boolean,
    ): WallpaperItem {
        val bitmap = renderLiveDesignBitmap(current, calmHomeVariant)
        return try {
            val styleTag = if (current.procedural.pattern == ProceduralPattern.AMOLED_DOT_GRID) {
                WallpaperStyle.OLED_DARK
            } else {
                WallpaperStyle.ABSTRACT_3D
            }
            val prompt = if (calmHomeVariant) {
                "${current.procedural.describePrompt()} (Calm Home companion)"
            } else {
                current.procedural.describePrompt()
            }
            val title = if (calmHomeVariant) {
                "${current.procedural.deriveTitle()} (Home)"
            } else {
                current.procedural.deriveTitle()
            }
            if (persistInLibrary) {
                wallpaperRepository.saveGeneratedWallpaper(
                    bitmap = bitmap,
                    prompt = prompt,
                    style = styleTag,
                    aspect = current.selectedAspect,
                    resolution = current.selectedResolution,
                    titleOverride = title,
                )
            } else {
                wallpaperRepository.createPreviewWallpaper(
                    bitmap = bitmap,
                    prompt = prompt,
                    style = styleTag,
                    aspect = current.selectedAspect,
                    resolution = current.selectedResolution,
                    titleOverride = title,
                )
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun applyWallpaperPair(lockItem: WallpaperItem, homeItem: WallpaperItem) {
        if (_isApplying.value) return
        viewModelScope.launch {
            _isApplying.value = true
            val resolvedLock = persistTransientWallpaperIfNeeded(lockItem)
            val resolvedHome = persistTransientWallpaperIfNeeded(homeItem)
            val result = deviceHelper.setPairedWallpapers(resolvedLock, resolvedHome)
            _isApplying.value = false
            result.fold(
                onSuccess = { msg ->
                    runCatching {
                        wallpaperRepository.recordAppliedWallpaper(resolvedLock, WallpaperTarget.LOCK)
                        wallpaperRepository.recordAppliedWallpaper(resolvedHome, WallpaperTarget.HOME)
                        TintaWidgetProvider.refreshAllWidgets(appContext)
                    }
                    _events.tryEmit(UiEvent.ShowMessage(msg))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't apply the wallpaper pair.")
                },
            )
        }
    }

    fun expandWallpaperToFit(item: WallpaperItem) {
        if (_isExpandingToFit.value) return
        viewModelScope.launch {
            _isExpandingToFit.value = true
            val activeConfig = aiProviderPreferences.getConfig()
            val outpaintCanvas = runCatching {
                deviceHelper.prepareOutpaintCanvas(item, WallpaperAspect.PORTRAIT_9_16)
            }.getOrNull()

            if (outpaintCanvas == null) {
                _isExpandingToFit.value = false
                _events.tryEmit(UiEvent.ShowMessage("Could not prepare image for expansion.", isError = true))
                return@launch
            }

            val instruction =
                "AI outpainting expansion into a seamless 9:16 portrait phone wallpaper. Keep the sharp center artwork intact and naturally extend the sky, ceiling, or atmosphere upward into the top area and extend the ground, surface, or foreground downward into the bottom area with completely consistent lighting, texture, and color palette. Zero borders, zero seams, zero text."
            val result = aiRepository.remixWallpaper(
                config = activeConfig,
                sourceBitmap = outpaintCanvas,
                instruction = instruction,
                aspect = WallpaperAspect.PORTRAIT_9_16,
                resolution = WallpaperResolution.RES_2K,
                negativePrompt = "borders, blurry horizontal seam line, split frame, text",
            )
            outpaintCanvas.recycle()
            _isExpandingToFit.value = false

            when (result) {
                is ImageGenerationResult.Success -> {
                    val matchedStyle = WallpaperStyle.entries.firstOrNull { it.displayName == item.style }
                        ?: WallpaperStyle.ABSTRACT_3D
                    val saved = wallpaperRepository.saveGeneratedWallpaper(
                        bitmap = result.bitmap,
                        prompt = "${item.prompt} (Expanded 9:16)",
                        style = matchedStyle,
                        aspect = WallpaperAspect.PORTRAIT_9_16,
                        resolution = WallpaperResolution.RES_2K,
                        titleOverride = "${item.title} (9:16)",
                    )
                    refreshStorageStats()
                    openPreview(saved)
                    _events.tryEmit(UiEvent.ShowMessage("Expanded to 9:16 portrait"))
                }
                is ImageGenerationResult.Error -> {
                    emitFriendlyError(result.message, result.actionLabel, result.action)
                }
            }
        }
    }

    fun generateVariations(item: WallpaperItem, count: Int = 2) {
        if (_variationsState.value.isGenerating) return
        variationsJob?.cancel()
        val matchedStyle = WallpaperStyle.entries.firstOrNull { it.displayName == item.style }
            ?: WallpaperStyle.ABSTRACT_3D
        val matchedAspect = WallpaperAspect.entries.firstOrNull { it.label == item.aspectRatio }
            ?: WallpaperAspect.PORTRAIT_9_16
        val matchedRes = WallpaperResolution.entries.firstOrNull { it.label == item.resolution }
            ?: WallpaperResolution.RES_2K

        val suffixes = listOf(
            "Alternate camera angle and subtly shifted atmospheric lighting.",
            "Fresh compositional balance with richer midtone contrast.",
            "Minimalist zoomed framing with softer luminous gradients.",
            "Dramatic moody rim-light interpretation of the same concept.",
        )

        _variationsState.value = VariationsState(
            isVisible = true,
            sourceTitle = item.title,
            targetCount = count.coerceIn(1, 4),
            completedCount = 0,
            isGenerating = true,
            items = emptyList(),
            error = null,
        )

        variationsJob = viewModelScope.launch {
            try {
                val activeConfig = aiProviderPreferences.getConfig()
                for (i in 0 until count.coerceIn(1, 4)) {
                    val variationPrompt = "${item.prompt}. ${suffixes[i % suffixes.size]}"
                    val result = aiRepository.generateWallpaper(
                        config = activeConfig,
                        userPrompt = variationPrompt,
                        style = matchedStyle,
                        aspect = matchedAspect,
                        resolution = matchedRes,
                    )
                    when (result) {
                        is ImageGenerationResult.Success -> {
                            val saved = wallpaperRepository.saveGeneratedWallpaper(
                                bitmap = result.bitmap,
                                prompt = variationPrompt,
                                style = matchedStyle,
                                aspect = matchedAspect,
                                resolution = matchedRes,
                            )
                            _variationsState.update { state ->
                                state.copy(
                                    completedCount = state.completedCount + 1,
                                    items = state.items + saved,
                                )
                            }
                        }
                        is ImageGenerationResult.Error -> {
                            _variationsState.update { state ->
                                state.copy(
                                    isGenerating = false,
                                    error = result.message,
                                )
                            }
                            emitFriendlyError(result.message, result.actionLabel, result.action)
                            return@launch
                        }
                    }
                }
                _variationsState.update { it.copy(isGenerating = false) }
                refreshStorageStats()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val friendly = UserFriendlyErrorMapper.fromThrowable(
                    throwable = e,
                    context = ErrorContext.IMAGE_GENERATION,
                    fallback = "Couldn't generate variations. Please try again.",
                )
                _variationsState.update {
                    it.copy(
                        isGenerating = false,
                        error = friendly.message,
                    )
                }
                emitFriendlyError(friendly.message, friendly.actionLabel, friendly.action)
            } finally {
                variationsJob = null
            }
        }
    }

    fun cancelVariations() {
        variationsJob?.cancel()
        variationsJob = null
        _variationsState.update { it.copy(isGenerating = false) }
    }

    fun dismissVariations() {
        variationsJob?.cancel()
        variationsJob = null
        _variationsState.value = VariationsState()
    }

    fun clearVariationsError() {
        _variationsState.update { it.copy(error = null) }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = deviceHelper.computeStorageStats()
        }
    }

    fun clearShareCache() {
        if (_isStorageBusy.value) return
        viewModelScope.launch {
            _isStorageBusy.value = true
            val freed = deviceHelper.clearShareCache()
            _storageStats.value = deviceHelper.computeStorageStats()
            _isStorageBusy.value = false
            _events.tryEmit(
                UiEvent.ShowMessage("Cleared ${if (freed >= 1_000_000L) "${"%.1f".format(freed / 1_000_000.0)} MB" else "${freed / 1_000L} KB"} of cache"),
            )
        }
    }

    fun bulkDeleteUnfavorited() {
        if (_isStorageBusy.value) return
        viewModelScope.launch {
            _isStorageBusy.value = true
            runCatching { wallpaperRepository.deleteUnfavoritedGenerated() }
                .onSuccess { count ->
                    _storageStats.value = deviceHelper.computeStorageStats()
                    _events.tryEmit(UiEvent.ShowMessage("Removed $count unfavorited draft${if (count == 1) "" else "s"}"))
                }
                .onFailure { err ->
                    emitThrowableError(err, "Couldn't remove drafts. Please try again.")
                }
            _isStorageBusy.value = false
        }
    }

    fun exportLocalBackup(uri: Uri) {
        if (_isStorageBusy.value) return
        viewModelScope.launch {
            _isStorageBusy.value = true
            val result = LocalBackupManager.exportBackupZip(appContext, uri, database, deviceHelper)
            _isStorageBusy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit(UiEvent.ShowMessage("Exported local backup ($count image${if (count == 1) "" else "s"})"))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Backup export failed. Check storage and try again.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun importLocalBackup(uri: Uri) {
        if (_isStorageBusy.value) return
        viewModelScope.launch {
            _isStorageBusy.value = true
            val result = LocalBackupManager.importBackupZip(appContext, uri, database, deviceHelper)
            _storageStats.value = deviceHelper.computeStorageStats()
            _isStorageBusy.value = false
            result.fold(
                onSuccess = { summary ->
                    _events.tryEmit(
                        UiEvent.ShowMessage(
                            "Restored ${summary.wallpapersRestored} wallpapers, ${summary.collectionsRestored} collections & ${summary.editConfigsRestored} edits",
                        ),
                    )
                },
                onFailure = { err ->
                    emitThrowableError(err, "Backup import failed. Select a valid Tinta backup file.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun restorePreviousWallpaper() {
        val entry = previousAppliedEntry.value ?: return
        applyWallpaper(entry.wallpaper, entry.target)
    }

    fun clearAppliedHistory() {
        viewModelScope.launch {
            runCatching {
                wallpaperRepository.clearAppliedHistory()
            }.onSuccess {
                _events.tryEmit(UiEvent.ShowMessage("Applied history cleared"))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't clear history. Please try again.")
            }
        }
    }

    fun shareWallpaper(item: WallpaperItem) {
        if (_isSharing.value) return
        viewModelScope.launch {
            _isSharing.value = true
            val result = deviceHelper.buildShareIntent(item)
            _isSharing.value = false
            result.fold(
                onSuccess = { intent -> _events.tryEmit(UiEvent.ShareWallpaper(intent)) },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't share wallpaper. Please try again.", ErrorContext.MEDIA_IO)
                },
            )
        }
    }

    fun saveAutoRotateConfig(config: AutoRotateConfig) {
        viewModelScope.launch {
            runCatching {
                autoRotatePreferences.saveConfig(config)
                WallpaperRotationScheduler.syncSchedule(appContext, config)
            }.onSuccess {
                val msg = if (config.enabled) {
                    "Auto-rotate enabled (every ${config.intervalHours}h)"
                } else {
                    "Auto-rotate paused"
                }
                _events.tryEmit(UiEvent.ShowMessage(msg))
            }.onFailure { err ->
                emitThrowableError(err, "Couldn't update the rotation schedule.")
            }
        }
    }

    fun rotateWallpaperNow(configOverride: AutoRotateConfig? = null) {
        if (_isRotatingNow.value) return
        viewModelScope.launch {
            _isRotatingNow.value = true
            val result = WallpaperRotationScheduler.rotateNow(appContext, configOverride)
            _isRotatingNow.value = false
            result.fold(
                onSuccess = { item ->
                    _events.tryEmit(UiEvent.ShowMessage("Rotated to \"${item.title}\""))
                },
                onFailure = { err ->
                    emitThrowableError(err, "Couldn't rotate wallpaper right now.")
                },
            )
        }
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            database: PrismWallDatabase,
            aiRepository: WallpaperAiRepository,
            wallpaperRepository: WallpaperRepository,
            deviceHelper: WallpaperDeviceHelper,
            themePreferences: ThemePreferencesRepository,
            aiProviderPreferences: AiProviderPreferencesRepository,
            autoRotatePreferences: AutoRotatePreferencesRepository,
            explorePreferences: ExplorePreferencesRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PrismWallViewModel(
                    appContext = appContext,
                    database = database,
                    aiRepository = aiRepository,
                    wallpaperRepository = wallpaperRepository,
                    deviceHelper = deviceHelper,
                    themePreferences = themePreferences,
                    aiProviderPreferences = aiProviderPreferences,
                    autoRotatePreferences = autoRotatePreferences,
                    explorePreferences = explorePreferences,
                )
            }
        }
    }
}
