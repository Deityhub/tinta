package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.summaryLabel
import com.example.data.ActiveWallpapersState
import com.example.data.AiProviderConfig
import com.example.data.AutoRotateConfig
import com.example.data.StorageStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TintaControlHubSheet(
    activeWallpapers: ActiveWallpapersState,
    autoRotateConfig: AutoRotateConfig,
    aiProviderConfig: AiProviderConfig,
    appliedHistoryCount: Int,
    storageStats: StorageStats,
    canScheduleExactAlarms: Boolean,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenAutoRotate: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenStorage: () -> Unit,
    onDismiss: () -> Unit,
) {
    TintaModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Control Hub",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Manage automation, AI engine, applied screens, and local archive.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Active Screens Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HubScreenBadge(
                    label = "Home Screen",
                    title = activeWallpapers.homeTitle ?: "Not tracked yet",
                    icon = Icons.Outlined.Home,
                    isActive = activeWallpapers.homeWallpaperId != null,
                    modifier = Modifier.weight(1f),
                )
                HubScreenBadge(
                    label = "Lock Screen",
                    title = activeWallpapers.lockTitle ?: "Not tracked yet",
                    icon = Icons.Outlined.Lock,
                    isActive = activeWallpapers.lockWallpaperId != null,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Auto-Rotate card
            Surface(
                onClick = onOpenAutoRotate,
                shape = RoundedCornerShape(22.dp),
                color = if (autoRotateConfig.enabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_rotate_button"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (autoRotateConfig.enabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Autorenew,
                                contentDescription = null,
                                tint = if (autoRotateConfig.enabled) {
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
                            text = "Auto-Rotate & Day/Night",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val statusText = when {
                            autoRotateConfig.enabled && autoRotateConfig.dayNightEnabled ->
                                if (autoRotateConfig.dailyFreshEnabled) {
                                    "AI · Day ${autoRotateConfig.dayStartHour}:00 · Night ${autoRotateConfig.nightStartHour}:00"
                                } else {
                                    "Day ${autoRotateConfig.dayStartHour}:00 · Night ${autoRotateConfig.nightStartHour}:00"
                                }
                            autoRotateConfig.enabled ->
                                if (autoRotateConfig.dailyFreshEnabled) {
                                    val styleSummary = if (autoRotateConfig.aiRotationStylePlaylistEnabled) {
                                        "Playlist (${autoRotateConfig.aiRotationStylePlaylist.size} styles)"
                                    } else {
                                        autoRotateConfig.dailyFreshStyle.displayName
                                    }
                                    "Every ${autoRotateConfig.intervalHours}h · AI · $styleSummary"
                                } else {
                                    "Every ${autoRotateConfig.intervalHours}h · ${autoRotateConfig.source.label}"
                                }
                            else -> "Paused · Tap to schedule"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (autoRotateConfig.enabled) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                text = "On",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (autoRotateConfig.enabled && !canScheduleExactAlarms) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("control_hub_exact_alarm_warning"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Timing may be delayed",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = "Allow Alarms & reminders for precise rotation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        TextButton(
                            onClick = onOpenExactAlarmSettings,
                            modifier = Modifier.testTag("control_hub_exact_alarm_button"),
                        ) {
                            Text("Fix timing")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            ControlHubRow(
                icon = Icons.Outlined.History,
                title = "Applied History",
                subtitle = if (appliedHistoryCount > 0) {
                    "$appliedHistoryCount applied · Restore previous anytime"
                } else {
                    "No applied wallpapers logged yet"
                },
                badge = if (appliedHistoryCount > 0) "$appliedHistoryCount" else null,
                onClick = onOpenHistory,
                testTag = "applied_history_button",
            )

            Spacer(modifier = Modifier.height(10.dp))

            val isAiConfigured = aiProviderConfig.isActiveProviderConfigured
            ControlHubRow(
                icon = Icons.Filled.Key,
                title = "AI Engine & BYOK",
                subtitle = aiProviderConfig.summaryLabel(),
                badge = if (isAiConfigured) "Ready" else "Setup",
                highlightIcon = isAiConfigured,
                onClick = onOpenAiSettings,
                testTag = "ai_settings_button",
            )

            Spacer(modifier = Modifier.height(10.dp))

            ControlHubRow(
                icon = Icons.Outlined.Storage,
                title = "Storage & Local Backup",
                subtitle = "${storageStats.generatedCount} saved creations · ZIP export & import",
                onClick = onOpenStorage,
                testTag = "hub_storage_button",
            )
        }
    }
}

@Composable
private fun ControlHubRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    badge: String? = null,
    highlightIcon: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (highlightIcon) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (highlightIcon) {
                            MaterialTheme.colorScheme.onTertiaryContainer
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badge != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun HubScreenBadge(
    label: String,
    title: String,
    icon: ImageVector,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
