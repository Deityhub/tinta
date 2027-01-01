package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CollectionSortOrder
import com.example.data.CollectionSummary
import com.example.data.WallpaperItem
import com.example.data.WallpaperSortOrder

@Composable
fun SearchAndSortBar(
    query: String,
    onQueryChange: (String) -> Unit,
    sortOrder: WallpaperSortOrder,
    onSortChange: (WallpaperSortOrder) -> Unit,
    placeholder: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    SearchAndSortBarLayout(
        query = query,
        onQueryChange = onQueryChange,
        selectedSort = sortOrder,
        sortOptions = WallpaperSortOrder.entries,
        sortLabel = { it.label },
        sortTag = { "${testTagPrefix}_sort_${it.name.lowercase()}" },
        onSortSelect = onSortChange,
        placeholder = placeholder,
        testTagPrefix = testTagPrefix,
        modifier = modifier,
    )
}

@Composable
fun CollectionSearchAndSortBar(
    query: String,
    onQueryChange: (String) -> Unit,
    sortOrder: CollectionSortOrder,
    onSortChange: (CollectionSortOrder) -> Unit,
    placeholder: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    SearchAndSortBarLayout(
        query = query,
        onQueryChange = onQueryChange,
        selectedSort = sortOrder,
        sortOptions = CollectionSortOrder.entries,
        sortLabel = { it.label },
        sortTag = { "${testTagPrefix}_sort_${it.name.lowercase()}" },
        onSortSelect = onSortChange,
        placeholder = placeholder,
        testTagPrefix = testTagPrefix,
        modifier = modifier,
    )
}

@Composable
private fun <T> SearchAndSortBarLayout(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedSort: T,
    sortOptions: List<T>,
    sortLabel: (T) -> String,
    sortTag: (T) -> String,
    onSortSelect: (T) -> Unit,
    placeholder: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .testTag("${testTagPrefix}_search_bar"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_search_input"),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("${testTagPrefix}_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }
            }
        }

        Box {
            Surface(
                onClick = { sortMenuExpanded = true },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .testTag("${testTagPrefix}_sort_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.cd_sort_wallpapers),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = sortLabel(selectedSort),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
            ) {
                sortOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(sortLabel(option)) },
                        trailingIcon = {
                            if (option == selectedSort) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected sort order",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = {
                            onSortSelect(option)
                            sortMenuExpanded = false
                        },
                        modifier = Modifier.testTag(sortTag(option)),
                    )
                }
            }
        }
    }
}

@Composable
fun CollectionPickerSheet(
    item: WallpaperItem,
    collections: List<CollectionSummary>,
    onToggleInCollection: (collectionId: String) -> Unit,
    onCreateCollection: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    CollectionPickerSheet(
        items = listOf(item),
        collections = collections,
        onToggleInCollection = { collectionId, _ -> onToggleInCollection(collectionId) },
        onCreateCollection = { name, _ -> onCreateCollection(name) },
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionPickerSheet(
    items: List<WallpaperItem>,
    collections: List<CollectionSummary>,
    onToggleInCollection: (collectionId: String, items: List<WallpaperItem>) -> Unit,
    onCreateCollection: (name: String, items: List<WallpaperItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    TintaModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Save to Collection",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (items.size == 1) {
                            items.first().title
                        } else {
                            "${items.size} selected wallpapers"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    shape = CircleShape,
                    modifier = Modifier
                        .testTag("picker_new_collection_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (collections.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = "No collections yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Create folders like Minimal Dark, Morning Light, or Travel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = CircleShape,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Collection")
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    items(items = collections, key = { it.id }) { collection ->
                        val isMember = items.isNotEmpty() && items.all { it.id in collection.wallpaperIds }
                        val isPartial = !isMember && items.any { it.id in collection.wallpaperIds }
                        Surface(
                            onClick = { onToggleInCollection(collection.id, items) },
                            shape = RoundedCornerShape(20.dp),
                            color = when {
                                isMember -> MaterialTheme.colorScheme.primaryContainer
                                isPartial -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collection_picker_row_${collection.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (collection.coverItem != null) {
                                    WallpaperImage(
                                        item = collection.coverItem,
                                        contentDescription = collection.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    val contentColor = when {
                                        isMember -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isPartial -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Text(
                                        text = collection.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${collection.itemCount} ${if (collection.itemCount == 1) "wallpaper" else "wallpapers"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMember || isPartial) {
                                            contentColor.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                if (isMember || isPartial) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isMember) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = if (isMember) {
                                                    "In collection"
                                                } else {
                                                    "Some selected wallpapers are in this collection"
                                                },
                                                tint = if (isMember) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondary
                                                },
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

    if (showCreateDialog) {
        CreateEditCollectionDialog(
            title = "New Collection",
            initialName = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                onCreateCollection(name, items)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false },
        )
    }
}

@Composable
fun CreateEditCollectionDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val valid = name.trim().isNotEmpty()

    TintaPopupDialog(
        onDismissRequest = onDismiss,
        title = title,
        icon = if (initialName.isEmpty()) Icons.Outlined.CreateNewFolder else Icons.Outlined.Edit,
        confirmLabel = confirmLabel,
        confirmEnabled = valid,
        confirmTestTag = "collection_dialog_confirm",
        onConfirm = { onConfirm(name.trim()) },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 40) name = it },
            singleLine = true,
            label = { Text("Collection name") },
            placeholder = { Text("e.g. OLED Dark, Travel") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("collection_name_input"),
        )
    }
}
