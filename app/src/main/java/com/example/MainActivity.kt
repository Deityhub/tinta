package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.WallpaperAiRepository
import com.example.data.AiProviderConfig
import com.example.data.AiProviderPreferencesRepository
import com.example.data.AutoRotatePreferencesRepository
import com.example.data.ExplorePreferencesRepository
import com.example.data.PrismWallDatabase
import com.example.data.SharedImageIntentParser
import com.example.data.SnackbarActionType
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.ThemeSettings
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperEditParams
import com.example.data.WallpaperRepository
import com.example.ui.AppTab
import com.example.ui.PrismWallViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AiProviderSettingsSheet
import com.example.ui.components.AppliedHistorySheet
import com.example.ui.components.AutoRotateSettingsSheet
import com.example.ui.components.TintaControlHubSheet
import com.example.ui.components.TintaPopupDialog
import com.example.ui.components.TintaSnackbarHost
import com.example.ui.components.TintaSplashScreen
import com.example.ui.components.LocalDialogStyle
import com.example.ui.components.LocalWallpaperEditConfigs
import com.example.ui.components.PrismLogoMark
import com.example.ui.components.StorageManagerSheet
import com.example.ui.components.ThemePickerSheet
import com.example.ui.components.VariationsSheet
import com.example.ui.components.rememberExactAlarmAccess
import com.example.ui.components.resolveDialogStyle
import com.example.work.openExactAlarmSettings
import com.example.work.shouldRequestExactAlarmPermission
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.WallpaperPreviewScreen
import com.example.ui.theme.PrismWallTheme
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

class MainActivity : ComponentActivity() {

    private var pendingShortcutAction by mutableStateOf<String?>(null)
    private var pendingSharedUris by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pendingShortcutAction = intent?.action
        pendingSharedUris = SharedImageIntentParser.extractUris(intent)

        enableEdgeToEdge()

        val db = PrismWallDatabase.getInstance(applicationContext)
        val deviceHelper = WallpaperDeviceHelper(applicationContext)
        val wallpaperRepository = WallpaperRepository(
            dao = db.wallpaperDao(),
            appliedDao = db.appliedWallpaperDao(),
            collectionDao = db.collectionDao(),
            editConfigDao = db.editConfigDao(),
            promptRecipeDao = db.promptRecipeDao(),
            customEditorLookDao = db.customEditorLookDao(),
            deviceHelper = deviceHelper,
        )
        val themePreferences = ThemePreferencesRepository(applicationContext)
        val aiProviderPreferences = AiProviderPreferencesRepository(applicationContext)
        val autoRotatePreferences = AutoRotatePreferencesRepository(applicationContext)
        val explorePreferences = ExplorePreferencesRepository(applicationContext)
        val aiRepository = WallpaperAiRepository()

        setContent {
            val viewModel: PrismWallViewModel = viewModel(
                factory = PrismWallViewModel.provideFactory(
                    appContext = applicationContext,
                    database = db,
                    aiRepository = aiRepository,
                    wallpaperRepository = wallpaperRepository,
                    deviceHelper = deviceHelper,
                    themePreferences = themePreferences,
                    aiProviderPreferences = aiProviderPreferences,
                    autoRotatePreferences = autoRotatePreferences,
                    explorePreferences = explorePreferences,
                ),
            )
            val themeSettings by viewModel.themeSettings.collectAsStateWithLifecycle()
            val editConfigs by viewModel.editConfigs.collectAsStateWithLifecycle()
            var showSplash by rememberSaveable { mutableStateOf(true) }

            PrismWallTheme(settings = themeSettings) {
                CompositionLocalProvider(
                    LocalDialogStyle provides resolveDialogStyle(themeSettings.dialogStyle),
                    LocalWallpaperEditConfigs provides editConfigs,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TintaApp(
                            viewModel = viewModel,
                            themeSettings = themeSettings,
                            shortcutAction = pendingShortcutAction,
                            sharedUris = pendingSharedUris,
                            onShortcutConsumed = { pendingShortcutAction = null },
                            onSharedUrisConsumed = { pendingSharedUris = emptyList() },
                        )
                        if (showSplash) {
                            TintaSplashScreen(onFinished = { showSplash = false })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingShortcutAction = intent.action
        pendingSharedUris = SharedImageIntentParser.extractUris(intent)
    }

    companion object {
        const val ACTION_SHORTCUT_SHUFFLE = "com.example.action.SHORTCUT_SHUFFLE"
        const val ACTION_SHORTCUT_STUDIO = "com.example.action.SHORTCUT_STUDIO"
        const val ACTION_SHORTCUT_LIBRARY = "com.example.action.SHORTCUT_LIBRARY"
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(
        tab = AppTab.CREATE,
        labelRes = R.string.tab_create,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_create",
    ),
    NavDestination(
        tab = AppTab.EXPLORE,
        labelRes = R.string.tab_explore,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_explore",
    ),
    NavDestination(
        tab = AppTab.FAVORITES,
        labelRes = R.string.tab_favorites,
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
        testTag = "nav_favorites",
    ),
)

@Composable
private fun TintaApp(
    viewModel: PrismWallViewModel,
    themeSettings: ThemeSettings,
    shortcutAction: String?,
    sharedUris: List<Uri>,
    onShortcutConsumed: () -> Unit,
    onSharedUrisConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var snackbarIsError by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showControlHubSheet by remember { mutableStateOf(false) }
    var showAiSettingsSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showAutoRotateSheet by remember { mutableStateOf(false) }
    var showStorageSheet by remember { mutableStateOf(false) }
    var showExactAlarmPrompt by remember { mutableStateOf(false) }
    val canScheduleExactAlarms = rememberExactAlarmAccess()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val promptRecipes by viewModel.promptRecipes.collectAsStateWithLifecycle()
    val aiProviderConfig by viewModel.aiProviderConfig.collectAsStateWithLifecycle()
    val autoRotateConfig by viewModel.autoRotateConfig.collectAsStateWithLifecycle()
    val isRotatingNow by viewModel.isRotatingNow.collectAsStateWithLifecycle()
    val exploreCatalog by viewModel.exploreCatalog.collectAsStateWithLifecycle()
    val featuredCatalog by viewModel.featuredCatalog.collectAsStateWithLifecycle()
    val featuredRotation by viewModel.featuredRotation.collectAsStateWithLifecycle()
    val exploreFilter by viewModel.exploreFilter.collectAsStateWithLifecycle()
    val exploreColorFilter by viewModel.exploreColorFilter.collectAsStateWithLifecycle()
    val exploreMoodFilter by viewModel.exploreMoodFilter.collectAsStateWithLifecycle()
    val exploreSearchQuery by viewModel.exploreSearchQuery.collectAsStateWithLifecycle()
    val exploreSortOrder by viewModel.exploreSortOrder.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val creations by viewModel.creations.collectAsStateWithLifecycle()
    val filteredFavorites by viewModel.filteredFavorites.collectAsStateWithLifecycle()
    val filteredCreations by viewModel.filteredCreations.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val filteredCollections by viewModel.filteredCollections.collectAsStateWithLifecycle()
    val collectionsSearchQuery by viewModel.collectionsSearchQuery.collectAsStateWithLifecycle()
    val collectionsSortOrder by viewModel.collectionsSortOrder.collectAsStateWithLifecycle()
    val selectedCollectionId by viewModel.selectedCollectionId.collectAsStateWithLifecycle()
    val selectedCollectionItems by viewModel.selectedCollectionItems.collectAsStateWithLifecycle()
    val isCollectionPackBusy by viewModel.isCollectionPackBusy.collectAsStateWithLifecycle()
    val favoritesSearchQuery by viewModel.favoritesSearchQuery.collectAsStateWithLifecycle()
    val favoritesSortOrder by viewModel.favoritesSortOrder.collectAsStateWithLifecycle()
    val favoritesStyleFilter by viewModel.favoritesStyleFilter.collectAsStateWithLifecycle()
    val favoritesColorFilter by viewModel.favoritesColorFilter.collectAsStateWithLifecycle()
    val favoritesMoodFilter by viewModel.favoritesMoodFilter.collectAsStateWithLifecycle()
    val isImportingLibraryPhoto by viewModel.isImportingLibraryPhoto.collectAsStateWithLifecycle()
    val isExportingMultiSizes by viewModel.isExportingMultiSizes.collectAsStateWithLifecycle()
    val appliedHistory by viewModel.appliedHistory.collectAsStateWithLifecycle()
    val activeWallpapers by viewModel.activeWallpapers.collectAsStateWithLifecycle()
    val previousAppliedEntry by viewModel.previousAppliedEntry.collectAsStateWithLifecycle()
    val previewItem by viewModel.previewItem.collectAsStateWithLifecycle()
    val previewItems by viewModel.previewItems.collectAsStateWithLifecycle()
    val previewPalette by viewModel.previewPalette.collectAsStateWithLifecycle()
    val editConfigs by viewModel.editConfigs.collectAsStateWithLifecycle()
    val customEditorLooks by viewModel.customEditorLooks.collectAsStateWithLifecycle()
    val variationsState by viewModel.variationsState.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val isStorageBusy by viewModel.isStorageBusy.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()
    val isApplying by viewModel.isApplying.collectAsStateWithLifecycle()
    val isSharing by viewModel.isSharing.collectAsStateWithLifecycle()
    val isSavingCopy by viewModel.isSavingCopy.collectAsStateWithLifecycle()
    val isExpandingToFit by viewModel.isExpandingToFit.collectAsStateWithLifecycle()
    val deletingItemId by viewModel.deletingItemId.collectAsStateWithLifecycle()
    val isSavingAiConfig by viewModel.isSavingAiConfig.collectAsStateWithLifecycle()
    val aiConnectionStatuses by viewModel.aiConnectionStatuses.collectAsStateWithLifecycle()

    LaunchedEffect(shortcutAction) {
        when (shortcutAction) {
            MainActivity.ACTION_SHORTCUT_SHUFFLE -> {
                viewModel.rotateWallpaperNow(null)
                onShortcutConsumed()
            }
            MainActivity.ACTION_SHORTCUT_STUDIO -> {
                viewModel.closePreview()
                viewModel.selectTab(AppTab.CREATE)
                onShortcutConsumed()
            }
            MainActivity.ACTION_SHORTCUT_LIBRARY -> {
                viewModel.closePreview()
                viewModel.selectTab(AppTab.FAVORITES)
                onShortcutConsumed()
            }
            null -> Unit
            else -> onShortcutConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarIsError = event.isError
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = event.actionLabel,
                        duration = if (event.isError || event.actionLabel != null) {
                            SnackbarDuration.Long
                        } else {
                            SnackbarDuration.Short
                        },
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        when (event.action) {
                            SnackbarActionType.OPEN_AI_SETTINGS -> showAiSettingsSheet = true
                            SnackbarActionType.RETRY_GENERATION -> viewModel.generateWallpaper()
                            null -> Unit
                        }
                    }
                }
                is UiEvent.ShareWallpaper -> {
                    val chooser = Intent.createChooser(event.intent, "Share wallpaper")
                    runCatching { context.startActivity(chooser) }
                }
                is UiEvent.ShareFile -> {
                    val chooser = Intent.createChooser(event.intent, event.title)
                    runCatching { context.startActivity(chooser) }
                }
                is UiEvent.LaunchSystemWallpaperPicker -> {
                    runCatching {
                        context.startActivity(event.intent)
                    }.onFailure {
                        snackbarIsError = true
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Could not open system wallpaper picker.")
                    }
                }
            }
        }
    }

    LaunchedEffect(sharedUris) {
        if (sharedUris.isNotEmpty()) {
            viewModel.closePreview()
            viewModel.selectTab(AppTab.FAVORITES)
            viewModel.importSharedImages(sharedUris)
            onSharedUrisConsumed()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    if (previewItem == null) {
                        TintaSnackbarHost(
                            hostState = snackbarHostState,
                            isError = snackbarIsError,
                            modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 86.dp),
                        )
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TintaTopBar(
                        themeSettings = themeSettings,
                        aiProviderConfig = aiProviderConfig,
                        isAutoRotateEnabled = autoRotateConfig.enabled,
                        onOpenThemeSheet = { showThemeSheet = true },
                        onOpenControlHub = {
                            viewModel.refreshStorageStats()
                            showControlHubSheet = true
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                Destinations.forEach { dest ->
                                    val selected = dest.tab == selectedTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            DestinationIcon(
                                                dest = dest,
                                                selected = selected,
                                                favoritesCount = favorites.size,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_content",
                            modifier = Modifier.weight(1f),
                        ) { tab ->
                            when (tab) {
                                AppTab.CREATE -> CreateScreen(
                                    state = studioState,
                                    recipes = promptRecipes,
                                    aiProviderConfig = aiProviderConfig,
                                    availableWallpapers = (creations + favorites + exploreCatalog).distinctBy { it.id },
                                    isDownloading = isDownloading,
                                    isApplying = isApplying,
                                    onOpenAiSettings = { showAiSettingsSheet = true },
                                    onSetPromptMode = viewModel::setPromptMode,
                                    onSelectSubject = viewModel::selectBuilderSubject,
                                    onSelectPalette = viewModel::selectBuilderPalette,
                                    onSelectLighting = viewModel::selectBuilderLighting,
                                    onSelectComposition = viewModel::selectBuilderComposition,
                                    onBuilderCustomDetailChange = viewModel::updateBuilderCustomDetail,
                                    onSelectRemixPreset = viewModel::selectRemixPreset,
                                    onRemixCustomInstructionChange = viewModel::updateRemixCustomInstruction,
                                    onImportPhotoForRemix = viewModel::importPhotoForRemix,
                                    onClearRemixSource = viewModel::clearRemixSource,
                                    onSelectProceduralPattern = viewModel::selectProceduralPattern,
                                    onSelectProceduralPalettePreset = viewModel::selectProceduralPalettePreset,
                                    onProceduralHexStopChange = viewModel::updateProceduralHexStop,
                                    onRandomizeProceduralSeed = viewModel::randomizeProceduralSeed,
                                    onResetProceduralDesign = viewModel::resetProceduralDesign,
                                    onProceduralGrainChange = viewModel::updateProceduralGrain,
                                    onProceduralScaleChange = viewModel::updateProceduralScale,
                                    onImportPhotoForDesign = viewModel::importPhotoForDesign,
                                    onClearProceduralSource = viewModel::clearProceduralSource,
                                    onMatchProceduralPalette = viewModel::matchProceduralPaletteToPhoto,
                                    onGrabColorsFromWallpaper = viewModel::grabWallpaperColorsToDesign,
                                    onProceduralPhotoOverlayChange = viewModel::updateProceduralPhotoOverlay,
                                    onProceduralPhotoBlurChange = viewModel::updateProceduralPhotoBlur,
                                    onProceduralPhotoDimChange = viewModel::updateProceduralPhotoDim,
                                    onPreviewLiveDesign = viewModel::previewLiveDesign,
                                    onSaveLiveDesignToLibrary = viewModel::saveLiveDesignToLibrary,
                                    onDownloadLiveDesign = viewModel::downloadLiveDesign,
                                    onApplyLiveDesign = viewModel::applyLiveDesign,
                                    onApplyLiveDesignPair = viewModel::applyLiveDesignPair,
                                    onToggleNegativePreset = viewModel::toggleNegativePreset,
                                    onCustomNegativeChange = viewModel::updateCustomNegative,
                                    onToggleGeneratePairMode = viewModel::toggleGeneratePairMode,
                                    onSaveRecipe = viewModel::saveCurrentAsRecipe,
                                    onApplyRecipe = viewModel::applyRecipe,
                                    onDeleteRecipe = viewModel::deleteRecipe,
                                    onRandomizeBuilder = viewModel::randomizeBuilder,
                                    onResetStudio = viewModel::resetCurrentStudioMode,
                                    onEditBuilderAsCustomPrompt = viewModel::editBuilderAsCustomPrompt,
                                    onPromptChange = viewModel::updatePrompt,
                                    onEnhancePrompt = viewModel::enhancePrompt,
                                    onSelectStyle = viewModel::selectStyle,
                                    onSelectAspect = viewModel::selectAspect,
                                    onSelectResolution = viewModel::selectResolution,
                                    onGenerate = viewModel::generateWallpaper,
                                    onCancelGeneration = viewModel::cancelGeneration,
                                    onDismissGenerationError = viewModel::clearGenerationError,
                                    onDismissEnhanceError = viewModel::clearEnhanceError,
                                    onDismissRemixError = viewModel::clearRemixError,
                                    onOpenPreview = viewModel::openPreview,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDownload = viewModel::downloadWallpaper,
                                    onApplyWallpaper = viewModel::applyWallpaper,
                                    onApplyWallpaperPair = viewModel::applyWallpaperPair,
                                    isExportingMultiSizes = isExportingMultiSizes,
                                    onImportDesignPreset = viewModel::importDesignPreset,
                                    onExportDesignMultipleSizes = viewModel::exportDesignMultipleSizes,
                                    onShowToast = { msg, err -> viewModel.emitToast(msg, err) },
                                )
                                AppTab.EXPLORE -> ExploreScreen(
                                    items = exploreCatalog,
                                    featuredItems = featuredCatalog,
                                    featuredRotation = featuredRotation,
                                    onFeaturedRotationChange = viewModel::updateFeaturedRotation,
                                    selectedFilter = exploreFilter,
                                    selectedColorFilter = exploreColorFilter,
                                    selectedMoodFilter = exploreMoodFilter,
                                    searchQuery = exploreSearchQuery,
                                    sortOrder = exploreSortOrder,
                                    activeWallpapers = activeWallpapers,
                                    onSelectFilter = viewModel::setExploreFilter,
                                    onSelectColorFilter = viewModel::setExploreColorFilter,
                                    onSelectMoodFilter = viewModel::setExploreMoodFilter,
                                    onClearFilters = viewModel::clearExploreFilters,
                                    onSearchQueryChange = viewModel::setExploreSearchQuery,
                                    onSortOrderChange = viewModel::setExploreSortOrder,
                                    onOpenPreview = viewModel::openPreview,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onNavigateToStudio = { viewModel.selectTab(AppTab.CREATE) },
                                )
                                AppTab.FAVORITES -> FavoritesScreen(
                                    favorites = filteredFavorites,
                                    creations = filteredCreations,
                                    totalFavoritesCount = favorites.size,
                                    totalCreationsCount = creations.size,
                                    collections = collections,
                                    filteredCollections = filteredCollections,
                                    collectionsSearchQuery = collectionsSearchQuery,
                                    collectionsSortOrder = collectionsSortOrder,
                                    onCollectionsSearchQueryChange = viewModel::setCollectionsSearchQuery,
                                    onCollectionsSortOrderChange = viewModel::setCollectionsSortOrder,
                                    selectedCollectionId = selectedCollectionId,
                                    selectedCollectionItems = selectedCollectionItems,
                                    searchQuery = favoritesSearchQuery,
                                    sortOrder = favoritesSortOrder,
                                    selectedStyleFilter = favoritesStyleFilter,
                                    selectedColorFilter = favoritesColorFilter,
                                    selectedMoodFilter = favoritesMoodFilter,
                                    isImportingPhoto = isImportingLibraryPhoto,
                                    activeWallpapers = activeWallpapers,
                                    deletingItemId = deletingItemId,
                                    onSearchQueryChange = viewModel::setFavoritesSearchQuery,
                                    onSortOrderChange = viewModel::setFavoritesSortOrder,
                                    onStyleFilterChange = viewModel::setFavoritesStyleFilter,
                                    onColorFilterChange = viewModel::setFavoritesColorFilter,
                                    onMoodFilterChange = viewModel::setFavoritesMoodFilter,
                                    onClearFilters = viewModel::clearFavoritesFilters,
                                    onImportPhoto = viewModel::importPhotoToLibrary,
                                    onBatchFavorite = { items -> viewModel.batchSetFavorites(items, true) },
                                    onBatchAddToCollection = viewModel::batchAddToCollection,
                                    onRemoveFromCollection = { colId, items ->
                                        val name = collections.firstOrNull { it.id == colId }?.name
                                        viewModel.removeItemsFromCollection(colId, items, name)
                                    },
                                    onBatchDelete = viewModel::batchDeleteWallpapers,
                                    onSelectCollection = viewModel::selectCollection,
                                    onCreateCollection = { name -> viewModel.createCollection(name) },
                                    onRenameCollection = viewModel::renameCollection,
                                    onDeleteCollection = viewModel::deleteCollection,
                                    isCollectionPackBusy = isCollectionPackBusy,
                                    onExportCollectionPack = viewModel::exportCollectionPack,
                                    onShareCollectionPack = viewModel::shareCollectionPack,
                                    onImportCollectionPack = viewModel::importCollectionPack,
                                    onOpenPreview = viewModel::openPreview,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onDeleteWallpaper = viewModel::deleteWallpaper,
                                    onNavigateToCreate = { viewModel.selectTab(AppTab.CREATE) },
                                    onNavigateToExplore = { viewModel.selectTab(AppTab.EXPLORE) },
                                    onOpenStorageManager = {
                                        viewModel.refreshStorageStats()
                                        showStorageSheet = true
                                    },
                                )
                            }
                        }
                    }

                    // Expressive Material 3 Floating Pill Navigation Dock on handheld screens
                    if (!useNavRail) {
                        FloatingNavDock(
                            selectedTab = selectedTab,
                            favoritesCount = favorites.size,
                            onSelectTab = viewModel::selectTab,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 14.dp, start = 24.dp, end = 24.dp),
                        )
                    }
                }
            }
        }

        // Full-screen immersive wallpaper preview overlay
        previewItem?.let { item ->
            WallpaperPreviewScreen(
                item = item,
                items = previewItems,
                savedEditConfigs = editConfigs,
                extractedPalette = previewPalette,
                collections = collections,
                onPageChanged = viewModel::onPreviewPageChanged,
                customLooks = customEditorLooks,
                isDownloading = isDownloading,
                isApplying = isApplying,
                isSharing = isSharing,
                isSavingCopy = isSavingCopy,
                isPreparingRemix = studioState.isImportingRemixImage,
                isExpandingToFit = isExpandingToFit,
                onBack = viewModel::closePreview,
                onToggleFavorite = { viewModel.toggleFavorite(item) },
                onDownload = { params -> viewModel.downloadWallpaper(item, params) },
                onSaveEditConfig = { params -> viewModel.saveEditConfig(item.id, params) },
                onSaveEditedCopy = { params -> viewModel.saveEditedCopy(item, params) },
                onSaveCustomLook = { name, params -> viewModel.saveCustomEditorLook(name, params) },
                onDeleteCustomLook = viewModel::deleteCustomEditorLook,
                onApplyLookToCollection = viewModel::applyCustomLookToCollection,
                onApplyWallpaper = { target, editParams ->
                    viewModel.applyWallpaper(item, target, editParams)
                },
                onOpenSystemWallpaperPicker = { editParams ->
                    viewModel.openSystemWallpaperPicker(item, editParams)
                },
                isExportingMultiSizes = isExportingMultiSizes,
                onExportMultipleSizes = { sizes, editParams ->
                    viewModel.exportWallpaperMultipleSizes(item, editParams, sizes)
                },
                onGenerateVariations = { viewModel.generateVariations(item, count = 2) },
                onExpandToFit = { viewModel.expandWallpaperToFit(item) },
                onUsePaletteInStudio = viewModel::openProceduralWithPalette,
                onToggleInCollection = { colId -> viewModel.toggleItemInCollection(colId, item) },
                onRemoveFromCollection = { colId ->
                    val name = collections.firstOrNull { it.id == colId }?.name
                    viewModel.removeFromCollection(colId, item, name)
                },
                onCreateCollectionWithItem = { name -> viewModel.createCollection(name, addItem = item) },
                onShare = { viewModel.shareWallpaper(item) },
                onUsePrompt = { viewModel.usePromptInStudio(item) },
                onRemixImage = { viewModel.loadWallpaperForRemix(item) },
                onColorCopied = { hex ->
                    coroutineScope.launch {
                        snackbarIsError = false
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Copied $hex")
                    }
                },
            )
            TintaSnackbarHost(
                hostState = snackbarHostState,
                isError = snackbarIsError,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp),
            )
        }
    }

    if (showControlHubSheet) {
        TintaControlHubSheet(
            activeWallpapers = activeWallpapers,
            autoRotateConfig = autoRotateConfig,
            aiProviderConfig = aiProviderConfig,
            appliedHistoryCount = appliedHistory.size,
            storageStats = storageStats,
            onOpenAutoRotate = {
                showControlHubSheet = false
                showAutoRotateSheet = true
            },
            onOpenHistory = {
                showControlHubSheet = false
                showHistorySheet = true
            },
            onOpenAiSettings = {
                showControlHubSheet = false
                showAiSettingsSheet = true
            },
            onOpenStorage = {
                showControlHubSheet = false
                viewModel.refreshStorageStats()
                showStorageSheet = true
            },
            onDismiss = { showControlHubSheet = false },
        )
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            settings = themeSettings,
            onSelectMode = viewModel::setThemeMode,
            onSelectPalette = viewModel::setAccentPalette,
            onToggleDynamicColor = viewModel::setUseDynamicColor,
            onToggleAmoledBlack = viewModel::setUseAmoledBlack,
            onSelectDialogStyle = viewModel::setDialogStyle,
            onDismiss = { showThemeSheet = false },
        )
    }

    if (showAiSettingsSheet) {
        AiProviderSettingsSheet(
            currentConfig = aiProviderConfig,
            isSaving = isSavingAiConfig,
            connectionStatuses = aiConnectionStatuses,
            onTestAndFetchModels = viewModel::testAiProviderAndFetchModels,
            onSaveConfig = viewModel::saveAiProviderConfig,
            onClearKey = viewModel::clearAiProviderKey,
            onDismiss = { showAiSettingsSheet = false },
        )
    }

    if (showHistorySheet) {
        AppliedHistorySheet(
            history = appliedHistory,
            activeWallpapers = activeWallpapers,
            previousItem = previousAppliedEntry?.wallpaper,
            isApplying = isApplying,
            onRestorePrevious = viewModel::restorePreviousWallpaper,
            onApplyEntry = viewModel::applyWallpaper,
            onOpenPreview = viewModel::openPreview,
            onClearHistory = viewModel::clearAppliedHistory,
            onDismiss = { showHistorySheet = false },
        )
    }

    if (showAutoRotateSheet) {
        AutoRotateSettingsSheet(
            currentConfig = autoRotateConfig,
            collections = collections,
            isRotatingNow = isRotatingNow,
            onSaveConfig = { config ->
                if (config.dailyFreshEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.saveAutoRotateConfig(config)
                if (shouldRequestExactAlarmPermission(config, canScheduleExactAlarms)) {
                    showExactAlarmPrompt = true
                }
            },
            onRotateNow = viewModel::rotateWallpaperNow,
            onSkipCurrent = viewModel::skipCurrentRotatedWallpaper,
            onClearSkipped = viewModel::clearSkippedWallpapers,
            onDismiss = { showAutoRotateSheet = false },
        )
    }

    if (showExactAlarmPrompt) {
        TintaPopupDialog(
            onDismissRequest = { showExactAlarmPrompt = false },
            title = "Keep rotation on time",
            message = "Android may delay wallpaper changes unless Alarms & reminders is allowed for Tinta.",
            icon = Icons.Outlined.Schedule,
            confirmLabel = "Open settings",
            confirmTestTag = "exact_alarm_prompt_open_settings_button",
            dismissLabel = "Not now",
            onConfirm = {
                openExactAlarmSettings(context)
                showExactAlarmPrompt = false
            },
        )
    }

    if (showStorageSheet) {
        StorageManagerSheet(
            stats = storageStats,
            isBusy = isStorageBusy,
            onClearCache = viewModel::clearShareCache,
            onBulkDeleteUnfavorited = viewModel::bulkDeleteUnfavorited,
            onExportZip = viewModel::exportLocalBackup,
            onImportZip = viewModel::importLocalBackup,
            onDismiss = { showStorageSheet = false },
        )
    }

    if (variationsState.isVisible) {
        VariationsSheet(
            state = variationsState,
            onSelectItem = { chosen ->
                viewModel.dismissVariations()
                viewModel.openPreview(chosen)
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onCancel = viewModel::cancelVariations,
            onDismissError = viewModel::clearVariationsError,
            onDismiss = viewModel::dismissVariations,
        )
    }
}

@Composable
private fun FloatingNavDock(
    selectedTab: AppTab,
    favoritesCount: Int,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .height(50.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Destinations.forEach { dest ->
                val selected = dest.tab == selectedTab
                val containerColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_item_bg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "dock_item_fg",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "dock_icon_scale",
                )

                Surface(
                    onClick = { onSelectTab(dest.tab) },
                    shape = CircleShape,
                    color = containerColor,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag(dest.testTag),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    ) {
                        Box(modifier = Modifier.scale(iconScale)) {
                            DestinationIcon(
                                dest = dest,
                                selected = selected,
                                favoritesCount = favoritesCount,
                                tint = contentColor,
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TintaTopBar(
    themeSettings: ThemeSettings,
    aiProviderConfig: AiProviderConfig,
    isAutoRotateEnabled: Boolean,
    onOpenThemeSheet: () -> Unit,
    onOpenControlHub: () -> Unit,
) {
    val hasAiConfigured = aiProviderConfig.isActiveProviderConfigured
    val hasActiveAutomation = isAutoRotateEnabled || hasAiConfigured

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrismLogoMark(size = 24.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onOpenThemeSheet)
                    .testTag("theme_toggle_button"),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        val icon = when (themeSettings.mode) {
                            ThemeMode.DARK -> Icons.Filled.DarkMode
                            ThemeMode.LIGHT -> Icons.Filled.LightMode
                            ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (themeSettings.useAmoledBlack && themeSettings.mode == ThemeMode.DARK) {
                                "OLED"
                            } else {
                                themeSettings.mode.label
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenControlHub,
                modifier = Modifier.testTag("control_hub_button"),
            ) {
                Box {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.cd_control_hub),
                                tint = if (hasActiveAutomation) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (hasActiveAutomation) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: NavDestination,
    selected: Boolean,
    favoritesCount: Int,
    tint: androidx.compose.ui.graphics.Color? = null,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val iconModifier = Modifier.size(20.dp)
    if (dest.tab == AppTab.FAVORITES && favoritesCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) {
                    Text(text = if (favoritesCount > 99) "99+" else "$favoritesCount")
                }
            },
        ) {
            if (tint != null) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = iconModifier)
            } else {
                Icon(imageVector = icon, contentDescription = null, modifier = iconModifier)
            }
        }
    } else {
        if (tint != null) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = iconModifier)
        } else {
            Icon(imageVector = icon, contentDescription = null, modifier = iconModifier)
        }
    }
}
