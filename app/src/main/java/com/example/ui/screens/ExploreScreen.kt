package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ActiveWallpapersState
import com.example.data.ColorFamily
import com.example.data.CuratedCatalog
import com.example.data.FeaturedRotationState
import com.example.data.WallpaperItem
import com.example.data.WallpaperMood
import com.example.data.WallpaperSortOrder
import com.example.data.WallpaperStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.components.SearchAndSortBar
import com.example.ui.components.TintaFilterPill
import com.example.ui.components.WallpaperGridCard
import com.example.ui.components.WallpaperImage
import kotlinx.coroutines.delay

private const val FeaturedRotationDurationMillis = 60_000L
private const val FeaturedProgressPersistIntervalMillis = 5_000L

@Composable
fun ExploreScreen(
    items: List<WallpaperItem>,
    selectedFilter: WallpaperStyle,
    modifier: Modifier = Modifier,
    featuredItems: List<WallpaperItem>? = null,
    featuredRotation: FeaturedRotationState? = null,
    onFeaturedRotationChange: (String, Long) -> Unit = { _, _ -> },
    selectedColorFilter: ColorFamily = ColorFamily.ALL,
    selectedMoodFilter: WallpaperMood = WallpaperMood.ALL,
    searchQuery: String,
    sortOrder: WallpaperSortOrder,
    activeWallpapers: ActiveWallpapersState,
    onSelectFilter: (WallpaperStyle) -> Unit,
    onSelectColorFilter: (ColorFamily) -> Unit = {},
    onSelectMoodFilter: (WallpaperMood) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (WallpaperSortOrder) -> Unit,
    onOpenPreview: (WallpaperItem, List<WallpaperItem>) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onNavigateToStudio: () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val bottomDockClearance = if (maxWidth >= 600.dp) 24.dp else 104.dp

        val featuredWallpapers = remember(featuredItems) {
            featuredItems?.takeIf { it.isNotEmpty() } ?: CuratedCatalog.starterWallpapers
        }
        var spotlightId by remember { mutableStateOf<String?>(null) }
        var spotlightElapsedMillis by remember { mutableLongStateOf(0L) }
        var isSpotlightInitialized by remember { mutableStateOf(false) }
        val latestOnFeaturedRotationChange = rememberUpdatedState(onFeaturedRotationChange)
        val lifecycleOwner = LocalLifecycleOwner.current

        // Restore the persisted featured wallpaper and its elapsed rotation progress once
        // both saved wallpapers and the DataStore-backed rotation state are available.
        LaunchedEffect(featuredItems, featuredWallpapers, featuredRotation) {
            val loadedItems = featuredItems ?: return@LaunchedEffect
            val loadedRotation = featuredRotation ?: return@LaunchedEffect
            val validIds = featuredWallpapers.map { it.id }
            if (loadedItems.isEmpty() || validIds.isEmpty()) return@LaunchedEffect
            if (!isSpotlightInitialized) {
                val persistedId = loadedRotation.wallpaperId
                if (persistedId != null && persistedId in validIds) {
                    spotlightId = persistedId
                    spotlightElapsedMillis = loadedRotation.elapsedMillis
                        .coerceIn(0L, FeaturedRotationDurationMillis - 1L)
                } else {
                    val fallbackId = validIds.first()
                    spotlightId = fallbackId
                    spotlightElapsedMillis = 0L
                    latestOnFeaturedRotationChange.value(fallbackId, 0L)
                }
                isSpotlightInitialized = true
            } else if (spotlightId == null || spotlightId !in validIds) {
                val fallbackId = validIds.first()
                spotlightId = fallbackId
                spotlightElapsedMillis = 0L
                latestOnFeaturedRotationChange.value(fallbackId, 0L)
            }
        }

        val latestSpotlightId = rememberUpdatedState(spotlightId)
        val latestSpotlightElapsedMillis = rememberUpdatedState(spotlightElapsedMillis)
        val latestSpotlightInitialized = rememberUpdatedState(isSpotlightInitialized)
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE) {
                    val activeId = latestSpotlightId.value
                    if (latestSpotlightInitialized.value && activeId != null) {
                        latestOnFeaturedRotationChange.value(
                            activeId,
                            latestSpotlightElapsedMillis.value,
                        )
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                val activeId = latestSpotlightId.value
                if (latestSpotlightInitialized.value && activeId != null) {
                    latestOnFeaturedRotationChange.value(
                        activeId,
                        latestSpotlightElapsedMillis.value,
                    )
                }
            }
        }

        LaunchedEffect(isSpotlightInitialized, spotlightId, featuredWallpapers) {
            val activeId = spotlightId
            if (!isSpotlightInitialized || activeId == null) return@LaunchedEffect
            val rotationIds = featuredWallpapers.map { it.id }
            if (rotationIds.isEmpty() || activeId !in rotationIds) return@LaunchedEffect
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var persistedAtMillis = spotlightElapsedMillis
                while (true) {
                    delay(1_000L)
                    val currentId = spotlightId ?: break
                    if (currentId !in rotationIds) break
                    val nextElapsed = spotlightElapsedMillis + 1_000L
                    if (nextElapsed >= FeaturedRotationDurationMillis) {
                        val currentIndex = rotationIds.indexOf(currentId).coerceAtLeast(0)
                        val nextId = rotationIds[(currentIndex + 1) % rotationIds.size]
                        spotlightId = nextId
                        spotlightElapsedMillis = 0L
                        latestOnFeaturedRotationChange.value(nextId, 0L)
                        break
                    }
                    spotlightElapsedMillis = nextElapsed
                    if (nextElapsed - persistedAtMillis >= FeaturedProgressPersistIntervalMillis) {
                        persistedAtMillis = nextElapsed
                        latestOnFeaturedRotationChange.value(currentId, nextElapsed)
                    }
                }
            }
        }

        val spotlight = featuredWallpapers.firstOrNull { it.id == spotlightId }
            ?: featuredWallpapers.firstOrNull()
            ?: CuratedCatalog.starterWallpapers.first()

    LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = bottomDockClearance,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = "Explore",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${CuratedCatalog.starterWallpapers.size} curated editions & your studio prints.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(212.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable { onOpenPreview(spotlight, items) }
                        .testTag("explore_hero_banner"),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        WallpaperImage(
                            item = spotlight,
                            contentDescription = spotlight.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0xFF09090D).copy(alpha = 0.86f),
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
                                color = Color.White.copy(alpha = 0.20f),
                            ) {
                                Text(
                                    text = "FEATURED · ${spotlight.resolution}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = spotlight.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                            )
                            Text(
                                text = "${spotlight.style} · Tap to preview & set",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.84f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SearchAndSortBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    sortOrder = sortOrder,
                    onSortChange = onSortOrderChange,
                    placeholder = "Search titles, styles, prompts…",
                    testTagPrefix = "explore",
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WallpaperStyle.entries.forEach { style ->
                        val selected = style == selectedFilter
                        TintaFilterPill(
                            selected = selected,
                            label = style.displayName,
                            onClick = { onSelectFilter(style) },
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("explore_filter_${style.name.lowercase()}"),
                        )
                    }
                    if (searchQuery.isNotBlank() || selectedFilter != WallpaperStyle.ALL) {
                        TintaFilterPill(
                            selected = false,
                            label = "Clear filters",
                            onClick = onClearFilters,
                            unselectedContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            unselectedContentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("explore_clear_filters"),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        if (items.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Explore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matches for \"$searchQuery\""
                                else -> "No ${selectedFilter.displayName} pieces yet"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "Try a different keyword or reset the filters."
                                else -> "Create one in the Studio to add it here automatically."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (searchQuery.isNotBlank() || selectedFilter != WallpaperStyle.ALL) {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = onClearFilters,
                                    shape = CircleShape,
                                ) {
                                    Text("Clear filters")
                                }
                            }
                            Button(
                                onClick = onNavigateToStudio,
                                shape = CircleShape,
                                ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Studio")
                            }
                        }
                    }
                }
            }
        } else {
            items(items = items, key = { it.id }) { wallpaper ->
                WallpaperGridCard(
                    item = wallpaper,
                    activeBadge = activeWallpapers.badgeFor(wallpaper.id),
                    onClick = { onOpenPreview(wallpaper, items) },
                    onToggleFavorite = { onToggleFavorite(wallpaper) },
                )
            }
        }
    }
    }
}
