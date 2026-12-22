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
import com.example.data.WallpaperItem
import com.example.data.WallpaperMood
import com.example.data.WallpaperSortOrder
import com.example.data.WallpaperStyle
import com.example.ui.components.KromellFilterPill
import com.example.ui.components.SearchAndSortBar
import com.example.ui.components.WallpaperGridCard
import com.example.ui.components.WallpaperImage

@Composable
fun ExploreScreen(
    items: List<WallpaperItem>,
    selectedFilter: WallpaperStyle,
    selectedColorFilter: ColorFamily,
    selectedMoodFilter: WallpaperMood = WallpaperMood.ALL,
    searchQuery: String,
    sortOrder: WallpaperSortOrder,
    activeWallpapers: ActiveWallpapersState,
    onSelectFilter: (WallpaperStyle) -> Unit,
    onSelectColorFilter: (ColorFamily) -> Unit,
    onSelectMoodFilter: (WallpaperMood) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (WallpaperSortOrder) -> Unit,
    onOpenPreview: (WallpaperItem) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onNavigateToStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val bottomDockClearance = if (maxWidth >= 600.dp) 24.dp else 104.dp

        val spotlight = CuratedCatalog.starterWallpapers.getOrNull(1)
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
                            .clickable { onOpenPreview(spotlight) }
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
                            KromellFilterPill(
                                selected = selected,
                                label = style.displayName,
                                onClick = { onSelectFilter(style) },
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("explore_filter_${style.name.lowercase()}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ColorFamily.entries.forEach { family ->
                            val selected = family == selectedColorFilter
                            KromellFilterPill(
                                selected = selected,
                                label = family.label,
                                leadingDotColor = Color(family.swatchHex),
                                onClick = { onSelectColorFilter(family) },
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.testTag("explore_color_${family.name.lowercase()}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperMood.entries.forEach { mood ->
                            val selected = mood == selectedMoodFilter
                            KromellFilterPill(
                                selected = selected,
                                label = mood.label,
                                onClick = { onSelectMoodFilter(mood) },
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.testTag("explore_mood_${mood.name.lowercase()}"),
                            )
                        }
                        if (searchQuery.isNotBlank() ||
                            selectedFilter != WallpaperStyle.ALL ||
                            selectedColorFilter != ColorFamily.ALL ||
                            selectedMoodFilter != WallpaperMood.ALL
                        ) {
                            KromellFilterPill(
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
                                    selectedMoodFilter != WallpaperMood.ALL -> "No ${selectedMoodFilter.label} pieces yet"
                                    selectedColorFilter != ColorFamily.ALL -> "No ${selectedColorFilter.label} pieces yet"
                                    else -> "No ${selectedFilter.displayName} pieces yet"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = when {
                                    searchQuery.isNotBlank() ||
                                        selectedColorFilter != ColorFamily.ALL ||
                                        selectedMoodFilter != WallpaperMood.ALL -> {
                                        "Try a different keyword or reset the style, color, and mood filters."
                                    }
                                    else -> "Create one in the Studio to add it here automatically."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (searchQuery.isNotBlank() ||
                                    selectedFilter != WallpaperStyle.ALL ||
                                    selectedColorFilter != ColorFamily.ALL ||
                                    selectedMoodFilter != WallpaperMood.ALL
                                ) {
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
                        onClick = { onOpenPreview(wallpaper) },
                        onToggleFavorite = { onToggleFavorite(wallpaper) },
                    )
                }
            }
        }
    }
}
