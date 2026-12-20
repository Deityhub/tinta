package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.WallpaperAiRepository
import com.example.ai.configureAppCheck
import com.example.data.AiProviderPreferencesRepository
import com.example.data.PrismWallDatabase
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesRepository
import com.example.data.WallpaperDeviceHelper
import com.example.data.WallpaperRepository
import com.example.ui.AppTab
import com.example.ui.PrismWallViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AiProviderSettingsSheet
import com.example.ui.components.PrismLogoMark
import com.example.ui.components.ThemePickerSheet
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.WallpaperPreviewScreen
import com.example.ui.theme.PrismWallTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val db = PrismWallDatabase.getInstance(applicationContext)
        val deviceHelper = WallpaperDeviceHelper(applicationContext)
        val wallpaperRepository = WallpaperRepository(db.wallpaperDao(), deviceHelper)
        val themePreferences = ThemePreferencesRepository(applicationContext)
        val aiProviderPreferences = AiProviderPreferencesRepository(applicationContext)
        val aiRepository = WallpaperAiRepository()

        setContent {
            val viewModel: PrismWallViewModel = viewModel(
                factory = PrismWallViewModel.provideFactory(
                    aiRepository = aiRepository,
                    wallpaperRepository = wallpaperRepository,
                    deviceHelper = deviceHelper,
                    themePreferences = themePreferences,
                    aiProviderPreferences = aiProviderPreferences,
                ),
            )
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            PrismWallTheme(themeMode = themeMode) {
                PrismWallApp(viewModel = viewModel, themeMode = themeMode)
            }
        }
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
private fun PrismWallApp(
    viewModel: PrismWallViewModel,
    themeMode: ThemeMode,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showAiSettingsSheet by remember { mutableStateOf(false) }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val aiProviderConfig by viewModel.aiProviderConfig.collectAsStateWithLifecycle()
    val exploreCatalog by viewModel.exploreCatalog.collectAsStateWithLifecycle()
    val exploreFilter by viewModel.exploreFilter.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val creations by viewModel.creations.collectAsStateWithLifecycle()
    val previewItem by viewModel.previewItem.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()
    val isApplying by viewModel.isApplying.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareWallpaper -> {
                    val chooser = Intent.createChooser(event.intent, "Share wallpaper")
                    runCatching { context.startActivity(chooser) }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    PrismTopBar(
                        themeMode = themeMode,
                        onOpenThemeSheet = { showThemeSheet = true },
                        onOpenAiSettings = { showAiSettingsSheet = true },
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                        ) {
                            Destinations.forEach { dest ->
                                val selected = dest.tab == selectedTab
                                NavigationBarItem(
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
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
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
                                aiProviderConfig = aiProviderConfig,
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
                                onRandomizeBuilder = viewModel::randomizeBuilder,
                                onEditBuilderAsCustomPrompt = viewModel::editBuilderAsCustomPrompt,
                                onPromptChange = viewModel::updatePrompt,
                                onEnhancePrompt = viewModel::enhancePrompt,
                                onSelectStyle = viewModel::selectStyle,
                                onSelectAspect = viewModel::selectAspect,
                                onSelectResolution = viewModel::selectResolution,
                                onGenerate = viewModel::generateWallpaper,
                                onOpenPreview = viewModel::openPreview,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownload = viewModel::downloadWallpaper,
                                onApplyWallpaper = viewModel::applyWallpaper,
                            )
                            AppTab.EXPLORE -> ExploreScreen(
                                items = exploreCatalog,
                                selectedFilter = exploreFilter,
                                onSelectFilter = viewModel::setExploreFilter,
                                onOpenPreview = viewModel::openPreview,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onNavigateToStudio = { viewModel.selectTab(AppTab.CREATE) },
                            )
                            AppTab.FAVORITES -> FavoritesScreen(
                                favorites = favorites,
                                creations = creations,
                                onOpenPreview = viewModel::openPreview,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDeleteWallpaper = viewModel::deleteWallpaper,
                                onNavigateToCreate = { viewModel.selectTab(AppTab.CREATE) },
                                onNavigateToExplore = { viewModel.selectTab(AppTab.EXPLORE) },
                            )
                        }
                    }
                }
            }
        }

        // Full-screen immersive wallpaper preview overlay
        previewItem?.let { item ->
            WallpaperPreviewScreen(
                item = item,
                isDownloading = isDownloading,
                isApplying = isApplying,
                onBack = viewModel::closePreview,
                onToggleFavorite = { viewModel.toggleFavorite(item) },
                onDownload = { viewModel.downloadWallpaper(item) },
                onApplyWallpaper = { target -> viewModel.applyWallpaper(item, target) },
                onShare = { viewModel.shareWallpaper(item) },
                onUsePrompt = { viewModel.usePromptInStudio(item) },
                onRemixImage = { viewModel.loadWallpaperForRemix(item) },
            )
            // Keep snackbar visible above preview overlay
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp),
            )
        }
    }

    if (showThemeSheet) {
        ThemePickerSheet(
            currentMode = themeMode,
            onSelectMode = viewModel::setThemeMode,
            onDismiss = { showThemeSheet = false },
        )
    }

    if (showAiSettingsSheet) {
        AiProviderSettingsSheet(
            currentConfig = aiProviderConfig,
            onSaveConfig = viewModel::saveAiProviderConfig,
            onClearKey = viewModel::clearAiProviderKey,
            onDismiss = { showAiSettingsSheet = false },
        )
    }
}

@Composable
private fun PrismTopBar(
    themeMode: ThemeMode,
    onOpenThemeSheet: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrismLogoMark(size = 26.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onOpenAiSettings,
                modifier = Modifier.testTag("ai_settings_button"),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = "AI provider and API key settings",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Surface(
                onClick = onOpenThemeSheet,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("theme_toggle_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val icon = when (themeMode) {
                        ThemeMode.DARK -> Icons.Filled.DarkMode
                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(R.string.cd_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = themeMode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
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
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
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
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
