package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveWallpapersState
import com.example.data.CollectionSortOrder
import com.example.data.CollectionSummary
import com.example.data.ColorFamily
import com.example.data.WallpaperItem
import com.example.data.WallpaperMood
import com.example.data.WallpaperSortOrder
import com.example.data.WallpaperStyle
import com.example.ui.components.CollectionSearchAndSortBar
import com.example.ui.components.CreateEditCollectionDialog
import com.example.ui.components.SearchAndSortBar
import com.example.ui.components.TintaFilterPill
import com.example.ui.components.TintaPillSegmentedRow
import com.example.ui.components.TintaPopupDialog
import com.example.ui.components.WallpaperGridCard
import com.example.ui.components.WallpaperImage

private enum class LibraryFilter(val label: String) {
    CREATIONS("Creations"),
    FAVORITES("Favorites"),
    COLLECTIONS("Collections"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    favorites: List<WallpaperItem>,
    creations: List<WallpaperItem>,
    totalFavoritesCount: Int,
    totalCreationsCount: Int,
    collections: List<CollectionSummary>,
    filteredCollections: List<CollectionSummary>,
    collectionsSearchQuery: String,
    collectionsSortOrder: CollectionSortOrder,
    onCollectionsSearchQueryChange: (String) -> Unit,
    onCollectionsSortOrderChange: (CollectionSortOrder) -> Unit,
    selectedCollectionId: String?,
    selectedCollectionItems: List<WallpaperItem>,
    searchQuery: String,
    sortOrder: WallpaperSortOrder,
    modifier: Modifier = Modifier,
    selectedStyleFilter: WallpaperStyle = WallpaperStyle.ALL,
    selectedColorFilter: ColorFamily = ColorFamily.ALL,
    selectedMoodFilter: WallpaperMood = WallpaperMood.ALL,
    isImportingPhoto: Boolean = false,
    activeWallpapers: ActiveWallpapersState,
    deletingItemId: String?,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (WallpaperSortOrder) -> Unit,
    onStyleFilterChange: (WallpaperStyle) -> Unit = {},
    onColorFilterChange: (ColorFamily) -> Unit = {},
    onMoodFilterChange: (WallpaperMood) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onImportPhoto: (Uri) -> Unit = {},
    onBatchFavorite: (List<WallpaperItem>) -> Unit = {},
    onBatchAddToCollection: (String, List<WallpaperItem>) -> Unit = { _, _ -> },
    onRemoveFromCollection: (String, List<WallpaperItem>) -> Unit = { _, _ -> },
    onBatchDelete: (List<WallpaperItem>) -> Unit = {},
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String) -> Unit,
    onRenameCollection: (String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    isCollectionPackBusy: Boolean = false,
    onExportCollectionPack: (String, Uri) -> Unit = { _, _ -> },
    onShareCollectionPack: (String) -> Unit = {},
    onImportCollectionPack: (Uri) -> Unit = {},
    onOpenPreview: (WallpaperItem, List<WallpaperItem>) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onDeleteWallpaper: (WallpaperItem) -> Unit,
    onNavigateToCreate: () -> Unit,
    onNavigateToExplore: () -> Unit,
    onOpenStorageManager: () -> Unit,
) {
    var activeFilter by remember { mutableStateOf(LibraryFilter.CREATIONS) }
    var pendingDelete by remember { mutableStateOf<WallpaperItem?>(null) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var pendingRenameCollection by remember { mutableStateOf<CollectionSummary?>(null) }
    var pendingDeleteCollection by remember { mutableStateOf<CollectionSummary?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var showBatchCollectionDialog by remember { mutableStateOf(false) }

    val importPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onImportPhoto(uri) },
    )

    var pendingExportCollectionId by remember { mutableStateOf<String?>(null) }

    val exportPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            val collectionId = pendingExportCollectionId
            pendingExportCollectionId = null
            if (uri != null && collectionId != null) {
                onExportCollectionPack(collectionId, uri)
            }
        },
    )

    val importPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onImportCollectionPack(uri) },
    )

    LaunchedEffect(selectedCollectionId) {
        if (selectedCollectionId != null) {
            activeFilter = LibraryFilter.COLLECTIONS
        }
    }

    val selectedCollection = collections.firstOrNull { it.id == selectedCollectionId }

    fun exitSelectionMode() {
        selectionMode = false
        selectedIds = emptySet()
    }

    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }

    BackHandler(enabled = !selectionMode && activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
        onSelectCollection(null)
    }

    val activeItems = when (activeFilter) {
        LibraryFilter.FAVORITES -> favorites
        LibraryFilter.CREATIONS -> creations
        LibraryFilter.COLLECTIONS -> selectedCollectionItems
    }
    val selectedItems = remember(activeItems, selectedIds) {
        activeItems.filter { it.id in selectedIds }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val bottomDockClearance = if (maxWidth >= 600.dp) 24.dp else 104.dp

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
                                    selectedCollection.name
                                } else {
                                    "Library"
                                },
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$totalCreationsCount created · $totalFavoritesCount liked · ${collections.size} collections",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                importPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !isImportingPhoto,
                            modifier = Modifier.testTag("library_import_photo_button"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isImportingPhoto) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.AddPhotoAlternate,
                                            contentDescription = stringResource(R.string.cd_import_photo),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (!(activeFilter == LibraryFilter.COLLECTIONS && selectedCollection == null) && activeItems.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    if (selectionMode) exitSelectionMode() else selectionMode = true
                                },
                                modifier = Modifier.testTag("library_multi_select_button"),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (selectionMode) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (selectionMode) Icons.Filled.Close else Icons.Outlined.SelectAll,
                                            contentDescription = stringResource(R.string.cd_multi_select),
                                            tint = if (selectionMode) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenStorageManager,
                            modifier = Modifier.testTag("open_storage_manager_button"),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storage,
                                        contentDescription = stringResource(R.string.cd_storage_manager),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilledTonalButton(
                                onClick = { onSelectCollection(null) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .testTag("collection_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("All Collections")
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = { onShareCollectionPack(selectedCollection.id) },
                                enabled = !isCollectionPackBusy,
                                modifier = Modifier.testTag("share_selected_collection"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share collection pack",
                                )
                            }
                            IconButton(
                                onClick = {
                                    pendingExportCollectionId = selectedCollection.id
                                    val safeName = selectedCollection.name
                                        .trim()
                                        .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                                        .trim('_')
                                        .ifEmpty { "collection" }
                                    exportPackLauncher.launch("$safeName.tinta-pack.zip")
                                },
                                enabled = !isCollectionPackBusy,
                                modifier = Modifier.testTag("export_selected_collection"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = "Export collection pack",
                                )
                            }
                            IconButton(
                                onClick = { pendingRenameCollection = selectedCollection },
                                modifier = Modifier.testTag("rename_selected_collection"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Rename collection",
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteCollection = selectedCollection },
                                modifier = Modifier.testTag("delete_selected_collection"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete collection",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    } else {
                        TintaPillSegmentedRow(
                            options = LibraryFilter.entries,
                            selected = activeFilter,
                            label = { it.label },
                            tagFor = { "library_tab_${it.name.lowercase()}" },
                            onSelect = { tab ->
                                activeFilter = tab
                                if (tab != LibraryFilter.COLLECTIONS) {
                                    onSelectCollection(null)
                                }
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection == null) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "YOUR FOLDERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        importPackLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                                    },
                                    enabled = !isCollectionPackBusy,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_collection_pack_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Upload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import")
                                }
                                FilledTonalButton(
                                    onClick = { showCreateCollectionDialog = true },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_collection_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("New Collection", maxLines = 1)
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            CollectionSearchAndSortBar(
                                query = collectionsSearchQuery,
                                onQueryChange = onCollectionsSearchQueryChange,
                                sortOrder = collectionsSortOrder,
                                onSortChange = onCollectionsSortOrderChange,
                                placeholder = "Search collections…",
                                testTagPrefix = "collections",
                            )
                        }
                    } else {
                        SearchAndSortBar(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            sortOrder = sortOrder,
                            onSortChange = onSortOrderChange,
                            placeholder = "Search saved wallpapers…",
                            testTagPrefix = "library",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WallpaperStyle.entries.forEach { style ->
                                val selected = style == selectedStyleFilter
                                TintaFilterPill(
                                    selected = selected,
                                    label = style.displayName,
                                    onClick = { onStyleFilterChange(style) },
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("library_filter_${style.name.lowercase()}"),
                                )
                            }
                            if (searchQuery.isNotBlank() || selectedStyleFilter != WallpaperStyle.ALL) {
                                TintaFilterPill(
                                    selected = false,
                                    label = "Clear filters",
                                    onClick = onClearFilters,
                                    unselectedContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                    unselectedContentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("library_clear_filters"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection == null) {
                if (collections.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        CollectionsEmptyState(
                            onCreateCollection = { showCreateCollectionDialog = true },
                        )
                    }
                } else if (filteredCollections.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Text(
                                    text = "No collections match \"${collectionsSearchQuery.trim()}\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                TextButton(
                                    onClick = { onCollectionsSearchQueryChange("") },
                                    modifier = Modifier.testTag("collections_clear_search"),
                                ) {
                                    Text("Clear search")
                                }
                            }
                        }
                    }
                } else {
                    items(items = filteredCollections, key = { it.id }) { collection ->
                        CollectionCard(
                            collection = collection,
                            onClick = { onSelectCollection(collection.id) },
                            onRename = { pendingRenameCollection = collection },
                            onDelete = { pendingDeleteCollection = collection },
                        )
                    }
                }
            } else if (activeItems.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FavoritesEmptyState(
                        filter = activeFilter,
                        isCollectionDetail = selectedCollection != null,
                        hasSearch = searchQuery.isNotBlank() ||
                            selectedColorFilter != ColorFamily.ALL ||
                            selectedMoodFilter != WallpaperMood.ALL,
                        onNavigateToCreate = onNavigateToCreate,
                        onNavigateToExplore = onNavigateToExplore,
                    )
                }
            } else {
                items(
                    items = activeItems,
                    key = { "${activeFilter.name}_${selectedCollectionId.orEmpty()}_${it.id}" },
                ) { wallpaper ->
                    val isSelected = wallpaper.id in selectedIds
                    Box {
                        WallpaperGridCard(
                            item = wallpaper,
                            activeBadge = activeWallpapers.badgeFor(wallpaper.id),
                            selectionMode = selectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (isSelected) {
                                        selectedIds - wallpaper.id
                                    } else {
                                        selectedIds + wallpaper.id
                                    }
                                } else {
                                    onOpenPreview(wallpaper, activeItems)
                                }
                            },
                            onLongClick = {
                                if (!selectionMode) {
                                    selectionMode = true
                                    selectedIds = setOf(wallpaper.id)
                                }
                            },
                            onToggleFavorite = { onToggleFavorite(wallpaper) },
                        )
                        if (!selectionMode && wallpaper.isUserGenerated && activeFilter == LibraryFilter.CREATIONS) {
                            val isDeletingThis = deletingItemId == wallpaper.id
                            IconButton(
                                onClick = { if (!isDeletingThis) pendingDelete = wallpaper },
                                enabled = deletingItemId == null,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = 34.dp)
                                    .testTag("delete_card_${wallpaper.id}"),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f),
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isDeletingThis) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_wallpaper),
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (!selectionMode && activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
                            IconButton(
                                onClick = { onRemoveFromCollection(selectedCollection.id, listOf(wallpaper)) },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = 34.dp)
                                    .testTag("remove_from_collection_card_${wallpaper.id}"),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.56f),
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.BookmarkRemove,
                                            contentDescription = "Remove from ${selectedCollection.name}",
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectionMode) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (maxWidth >= 600.dp) 18.dp else 82.dp)
                    .testTag("library_batch_action_bar"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${selectedIds.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == activeItems.size) {
                                emptySet()
                            } else {
                                activeItems.map { it.id }.toSet()
                            }
                        },
                        modifier = Modifier.testTag("batch_select_all_button"),
                    ) {
                        Text(if (selectedIds.size == activeItems.size) "None" else "All")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            if (selectedItems.isNotEmpty()) {
                                onBatchFavorite(selectedItems)
                                exitSelectionMode()
                            }
                        },
                        enabled = selectedItems.isNotEmpty(),
                        modifier = Modifier.testTag("batch_favorite_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorite selected",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (selectedItems.isNotEmpty()) showBatchCollectionDialog = true
                        },
                        enabled = selectedItems.isNotEmpty(),
                        modifier = Modifier.testTag("batch_add_collection_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = "Add selected to collection",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
                        IconButton(
                            onClick = {
                                if (selectedItems.isNotEmpty()) {
                                    onRemoveFromCollection(selectedCollection.id, selectedItems)
                                    exitSelectionMode()
                                }
                            },
                            enabled = selectedItems.isNotEmpty(),
                            modifier = Modifier.testTag("batch_remove_collection_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkRemove,
                                contentDescription = "Remove selected from ${selectedCollection.name}",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (selectedItems.any { it.isUserGenerated }) showBatchDeleteConfirm = true
                        },
                        enabled = selectedItems.any { it.isUserGenerated },
                        modifier = Modifier.testTag("batch_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete selected",
                            tint = if (selectedItems.any { it.isUserGenerated }) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        TintaPopupDialog(
            onDismissRequest = { pendingDelete = null },
            title = "Delete wallpaper?",
            message = "This removes \"${item.title}\" from your local device storage.",
            icon = Icons.Filled.DeleteOutline,
            isDestructive = true,
            confirmLabel = "Delete",
            confirmTestTag = "confirm_delete_button",
            onConfirm = {
                onDeleteWallpaper(item)
                pendingDelete = null
            },
        )
    }

    if (showCreateCollectionDialog) {
        CreateEditCollectionDialog(
            title = "New Collection",
            initialName = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                onCreateCollection(name)
                showCreateCollectionDialog = false
            },
            onDismiss = { showCreateCollectionDialog = false },
        )
    }

    pendingRenameCollection?.let { col ->
        CreateEditCollectionDialog(
            title = "Rename Collection",
            initialName = col.name,
            confirmLabel = "Save",
            onConfirm = { newName ->
                onRenameCollection(col.id, newName)
                pendingRenameCollection = null
            },
            onDismiss = { pendingRenameCollection = null },
        )
    }

    pendingDeleteCollection?.let { col ->
        TintaPopupDialog(
            onDismissRequest = { pendingDeleteCollection = null },
            title = "Delete \"${col.name}\"?",
            message = "This removes the collection folder. Your saved wallpapers will not be deleted.",
            icon = Icons.Filled.DeleteOutline,
            isDestructive = true,
            confirmLabel = "Delete",
            confirmTestTag = "confirm_delete_collection_button",
            onConfirm = {
                onDeleteCollection(col.id)
                pendingDeleteCollection = null
            },
        )
    }

    if (showBatchDeleteConfirm) {
        val deletable = selectedItems.filter { it.isUserGenerated }
        TintaPopupDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = "Delete ${deletable.size} wallpapers?",
            message = "Only saved creations and imported photos will be removed from local storage.",
            icon = Icons.Filled.DeleteOutline,
            isDestructive = true,
            confirmLabel = "Delete",
            confirmTestTag = "confirm_batch_delete_button",
            onConfirm = {
                onBatchDelete(deletable)
                showBatchDeleteConfirm = false
                exitSelectionMode()
            },
        )
    }

    if (showBatchCollectionDialog) {
        TintaPopupDialog(
            onDismissRequest = { showBatchCollectionDialog = false },
            title = "Add to Collection",
            message = if (collections.isEmpty()) {
                "Create a collection folder first to organize your selection."
            } else {
                "Add ${selectedItems.size} selected wallpaper(s) to a folder."
            },
            icon = Icons.Outlined.CreateNewFolder,
            confirmLabel = if (collections.isEmpty()) "New Folder" else "Done",
            onConfirm = {
                showBatchCollectionDialog = false
                if (collections.isEmpty()) {
                    showCreateCollectionDialog = true
                }
            },
        ) {
            if (collections.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    collections.forEach { col ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onBatchAddToCollection(col.id, selectedItems)
                                    showBatchCollectionDialog = false
                                    exitSelectionMode()
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = col.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${col.itemCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun CollectionCard(
    collection: CollectionSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collection_card_${collection.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) {
            if (collection.coverItem != null) {
                WallpaperImage(
                    item = collection.coverItem,
                    contentDescription = collection.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                        ),
                    ),
            )

            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("collection_menu_${collection.id}"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.44f),
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Collection options",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp),
            ) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${collection.itemCount} ${if (collection.itemCount == 1) "item" else "items"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
        }
    }
}

@Composable
private fun CollectionsEmptyState(
    onCreateCollection: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Organize your favorites",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Group wallpapers into themes like OLED Dark, Calm Nature, or Morning Rotation.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onCreateCollection,
                shape = CircleShape,
                modifier = Modifier
                    .testTag("empty_create_collection_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create First Collection")
            }
        }
    }
}

@Composable
private fun FavoritesEmptyState(
    filter: LibraryFilter,
    isCollectionDetail: Boolean,
    hasSearch: Boolean,
    onNavigateToCreate: () -> Unit,
    onNavigateToExplore: () -> Unit,
) {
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
                .padding(horizontal = 24.dp, vertical = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (filter == LibraryFilter.CREATIONS) {
                            Icons.Filled.AutoAwesome
                        } else if (isCollectionDetail) {
                            Icons.Outlined.Folder
                        } else {
                            Icons.Outlined.FavoriteBorder
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = when {
                    hasSearch -> "No matching wallpapers"
                    isCollectionDetail -> "This collection is empty"
                    filter == LibraryFilter.CREATIONS -> "No studio creations yet"
                    else -> "Your favorites gallery is empty"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    hasSearch -> "Try clearing your search term to see all items."
                    isCollectionDetail -> "Open any wallpaper, tap Info, and choose Save to Collection."
                    filter == LibraryFilter.CREATIONS -> "Every wallpaper you generate is stored locally on your device for instant download and setting."
                    else -> "Tap the heart on any curated or generated wallpaper to save it here for quick switching."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(
                    onClick = onNavigateToExplore,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Explore")
                }
                Button(
                    onClick = onNavigateToCreate,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create")
                }
            }
        }
    }
}
