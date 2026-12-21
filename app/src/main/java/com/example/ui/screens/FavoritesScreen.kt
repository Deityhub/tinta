package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.CollectionSummary
import com.example.data.WallpaperItem
import com.example.data.WallpaperSortOrder
import com.example.ui.components.CreateEditCollectionDialog
import com.example.ui.components.SearchAndSortBar
import com.example.ui.components.WallpaperGridCard
import com.example.ui.components.WallpaperImage

private enum class LibraryFilter(val label: String) {
    FAVORITES("Favorites"),
    CREATIONS("Creations"),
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
    selectedCollectionId: String?,
    selectedCollectionItems: List<WallpaperItem>,
    searchQuery: String,
    sortOrder: WallpaperSortOrder,
    activeWallpapers: ActiveWallpapersState,
    deletingItemId: String?,
    onSearchQueryChange: (String) -> Unit,
    onSortOrderChange: (WallpaperSortOrder) -> Unit,
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String) -> Unit,
    onRenameCollection: (String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onOpenPreview: (WallpaperItem) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onDeleteWallpaper: (WallpaperItem) -> Unit,
    onNavigateToCreate: () -> Unit,
    onNavigateToExplore: () -> Unit,
    onOpenStorageManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeFilter by remember { mutableStateOf(LibraryFilter.FAVORITES) }
    var pendingDelete by remember { mutableStateOf<WallpaperItem?>(null) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    var pendingRenameCollection by remember { mutableStateOf<CollectionSummary?>(null) }
    var pendingDeleteCollection by remember { mutableStateOf<CollectionSummary?>(null) }

    val selectedCollection = collections.firstOrNull { it.id == selectedCollectionId }

    BackHandler(enabled = activeFilter == LibraryFilter.COLLECTIONS && selectedCollection != null) {
        onSelectCollection(null)
    }

    val activeItems = when (activeFilter) {
        LibraryFilter.FAVORITES -> favorites
        LibraryFilter.CREATIONS -> creations
        LibraryFilter.COLLECTIONS -> selectedCollectionItems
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
                                text = "$totalFavoritesCount liked · $totalCreationsCount created · ${collections.size} collections",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                                    .heightIn(min = 48.dp)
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
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            LibraryFilter.entries.forEachIndexed { index, tab ->
                                val selected = tab == activeFilter
                                SegmentedButton(
                                    selected = selected,
                                    onClick = {
                                        activeFilter = tab
                                        if (tab != LibraryFilter.COLLECTIONS) {
                                            onSelectCollection(null)
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = LibraryFilter.entries.size,
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("library_tab_${tab.name.lowercase()}"),
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (activeFilter == LibraryFilter.COLLECTIONS && selectedCollection == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "YOUR FOLDERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(
                                onClick = { showCreateCollectionDialog = true },
                                shape = CircleShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("new_collection_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Collection")
                            }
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
                } else {
                    items(items = collections, key = { it.id }) { collection ->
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
                        hasSearch = searchQuery.isNotBlank(),
                        onNavigateToCreate = onNavigateToCreate,
                        onNavigateToExplore = onNavigateToExplore,
                    )
                }
            } else {
                items(
                    items = activeItems,
                    key = { "${activeFilter.name}_${selectedCollectionId.orEmpty()}_${it.id}" },
                ) { wallpaper ->
                    Box {
                        WallpaperGridCard(
                            item = wallpaper,
                            activeBadge = activeWallpapers.badgeFor(wallpaper.id),
                            onClick = { onOpenPreview(wallpaper) },
                            onToggleFavorite = { onToggleFavorite(wallpaper) },
                        )
                        if (wallpaper.isUserGenerated && activeFilter == LibraryFilter.CREATIONS) {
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
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete wallpaper?") },
            text = { Text("This removes \"${item.title}\" from your local device storage.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteWallpaper(item)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_button"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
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
        AlertDialog(
            onDismissRequest = { pendingDeleteCollection = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete \"${col.name}\"?") },
            text = { Text("This removes the collection folder. Your saved wallpapers will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCollection(col.id)
                        pendingDeleteCollection = null
                    },
                    modifier = Modifier.testTag("confirm_delete_collection_button"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCollection = null }) {
                    Text("Cancel")
                }
            },
        )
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
                    .heightIn(min = 48.dp)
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
                    modifier = Modifier.heightIn(min = 48.dp),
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
                    modifier = Modifier.heightIn(min = 48.dp),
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
