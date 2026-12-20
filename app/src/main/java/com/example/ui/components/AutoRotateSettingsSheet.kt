package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotateSource
import com.example.data.CollectionSummary
import com.example.data.WallpaperTarget

private val RotationIntervals = listOf(1, 6, 12, 24)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoRotateSettingsSheet(
    currentConfig: AutoRotateConfig,
    collections: List<CollectionSummary>,
    isRotatingNow: Boolean,
    onSaveConfig: (AutoRotateConfig) -> Unit,
    onRotateNow: (AutoRotateConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var enabled by remember(currentConfig) { mutableStateOf(currentConfig.enabled) }
    var intervalHours by remember(currentConfig) { mutableIntStateOf(currentConfig.intervalHours) }
    var source by remember(currentConfig) { mutableStateOf(currentConfig.source) }
    var selectedCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.collectionId ?: collections.firstOrNull()?.id)
    }
    var target by remember(currentConfig) { mutableStateOf(currentConfig.target) }

    val draftConfig = AutoRotateConfig(
        enabled = enabled,
        intervalHours = intervalHours,
        source = source,
        collectionId = if (source == AutoRotateSource.COLLECTION) selectedCollectionId else null,
        target = target,
        lastRotatedAt = currentConfig.lastRotatedAt,
        lastRotatedTitle = currentConfig.lastRotatedTitle,
        lastRotatedWallpaperId = currentConfig.lastRotatedWallpaperId,
    )

    val canSaveCollection = source != AutoRotateSource.COLLECTION || !selectedCollectionId.isNullOrBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Auto-Rotate",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Refresh your wallpaper automatically in the background.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Enable toggle card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { enabled = !enabled }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Autorenew,
                                contentDescription = null,
                                tint = if (enabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scheduled Rotation",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (enabled) "Every ${intervalHours}h automatically" else "Paused",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("autorotate_enable_switch"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Interval selector
            Text(
                text = "INTERVAL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RotationIntervals.forEachIndexed { index, hours ->
                    SegmentedButton(
                        selected = intervalHours == hours,
                        onClick = { intervalHours = hours },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = RotationIntervals.size,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("autorotate_interval_${hours}h"),
                    ) {
                        Text(text = "${hours}h", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Source pool selector
            Text(
                text = "SOURCE POOL",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AutoRotateSource.entries.forEach { option ->
                    val selected = source == option
                    FilterChip(
                        selected = selected,
                        onClick = { source = option },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        shape = CircleShape,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("autorotate_source_${option.name.lowercase()}"),
                    )
                }
            }

            if (source == AutoRotateSource.COLLECTION) {
                Spacer(modifier = Modifier.height(10.dp))
                if (collections.isEmpty()) {
                    Text(
                        text = "No collections yet. Create one in Library -> Collections.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        collections.forEach { col ->
                            val isSelected = selectedCollectionId == col.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCollectionId = col.id },
                                label = { Text("${col.name} (${col.itemCount})") },
                                shape = CircleShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("autorotate_collection_${col.id}"),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Screen target selector
            Text(
                text = "APPLY TO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val targets = listOf(
                    WallpaperTarget.HOME to "Home",
                    WallpaperTarget.LOCK to "Lock",
                    WallpaperTarget.BOTH to "Both",
                )
                targets.forEachIndexed { index, (t, label) ->
                    SegmentedButton(
                        selected = target == t,
                        onClick = { target = t },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = targets.size,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("autorotate_target_${t.name.lowercase()}"),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (currentConfig.lastRotatedAt > 0L) {
                Spacer(modifier = Modifier.height(16.dp))
                val rel = remember(currentConfig.lastRotatedAt) {
                    DateUtils.getRelativeTimeSpanString(
                        currentConfig.lastRotatedAt,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    ).toString()
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Last rotated: ${currentConfig.lastRotatedTitle ?: "Wallpaper"} · $rel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { onRotateNow(draftConfig) },
                    enabled = !isRotatingNow && canSaveCollection,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("autorotate_run_now_button"),
                ) {
                    if (isRotatingNow) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Autorenew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRotatingNow) "Rotating…" else "Rotate Now")
                }

                Button(
                    onClick = {
                        onSaveConfig(draftConfig)
                        onDismiss()
                    },
                    enabled = canSaveCollection,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("autorotate_save_button"),
                ) {
                    Text("Save Schedule")
                }
            }
        }
    }
}
