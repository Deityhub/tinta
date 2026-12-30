package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AutoRotateConfig
import com.example.data.AutoRotateSource
import com.example.data.CollectionSummary
import com.example.data.DAILY_FRESH_KEEP_LATEST
import com.example.data.SolarLatitudeBand
import com.example.data.SolarScheduleHelper
import com.example.data.WallpaperStyle
import com.example.data.WallpaperTarget
import com.example.data.nextAiRotationRunAtMillis
import com.example.work.openExactAlarmSettings
import com.example.work.shouldRequestExactAlarmPermission

private val RotationIntervals = listOf(1, 6, 12, 24)
private val DayStartHours = listOf(6, 7, 8, 9)
private val NightStartHours = listOf(18, 19, 20, 21)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoRotateSettingsSheet(
    currentConfig: AutoRotateConfig,
    collections: List<CollectionSummary>,
    isRotatingNow: Boolean,
    onSaveConfig: (AutoRotateConfig) -> Unit,
    onRotateNow: (AutoRotateConfig) -> Unit,
    onSkipCurrent: () -> Unit = {},
    onClearSkipped: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val canScheduleExactAlarms = rememberExactAlarmAccess()
    var enabled by remember(currentConfig) { mutableStateOf(currentConfig.enabled) }
    var intervalHours by remember(currentConfig) { mutableIntStateOf(currentConfig.intervalHours) }
    var source by remember(currentConfig) { mutableStateOf(currentConfig.source) }
    var selectedCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.collectionId ?: collections.firstOrNull()?.id)
    }
    var target by remember(currentConfig) { mutableStateOf(currentConfig.target) }

    var rotateOnUnlock by remember(currentConfig) { mutableStateOf(currentConfig.rotateOnUnlock) }
    var separateScreenTargets by remember(currentConfig) { mutableStateOf(currentConfig.separateScreenTargets) }
    var homeSource by remember(currentConfig) { mutableStateOf(currentConfig.homeSource) }
    var homeCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.homeCollectionId ?: collections.firstOrNull()?.id)
    }
    var lockSource by remember(currentConfig) { mutableStateOf(currentConfig.lockSource) }
    var lockCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.lockCollectionId ?: collections.firstOrNull()?.id)
    }

    var dayNightEnabled by remember(currentConfig) { mutableStateOf(currentConfig.dayNightEnabled) }
    var useSolarSchedule by remember(currentConfig) { mutableStateOf(currentConfig.useSolarSchedule) }
    var solarBand by remember(currentConfig) { mutableStateOf(currentConfig.solarBand) }
    var dayStartHour by remember(currentConfig) { mutableIntStateOf(currentConfig.dayStartHour) }
    var nightStartHour by remember(currentConfig) { mutableIntStateOf(currentConfig.nightStartHour) }
    var daySource by remember(currentConfig) { mutableStateOf(currentConfig.daySource) }
    var dayCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.dayCollectionId ?: collections.firstOrNull()?.id)
    }
    var nightSource by remember(currentConfig) { mutableStateOf(currentConfig.nightSource) }
    var nightCollectionId by remember(currentConfig, collections) {
        mutableStateOf(currentConfig.nightCollectionId ?: collections.firstOrNull()?.id)
    }

    var dailyFreshEnabled by remember(currentConfig) { mutableStateOf(currentConfig.dailyFreshEnabled) }
    var dailyFreshStyle by remember(currentConfig) { mutableStateOf(currentConfig.dailyFreshStyle) }
    var aiRotationWifiOnly by remember(currentConfig) {
        mutableStateOf(currentConfig.aiRotationWifiOnly)
    }
    var aiRotationRequireCharging by remember(currentConfig) {
        mutableStateOf(currentConfig.aiRotationRequireCharging)
    }
    var aiRotationRequireBatteryNotLow by remember(currentConfig) {
        mutableStateOf(currentConfig.aiRotationRequireBatteryNotLow)
    }
    var aiRotationStylePlaylistEnabled by remember(currentConfig) {
        mutableStateOf(currentConfig.aiRotationStylePlaylistEnabled)
    }
    var aiRotationStylePlaylist by remember(currentConfig) {
        mutableStateOf(currentConfig.aiRotationStylePlaylist.ifEmpty { listOf(currentConfig.dailyFreshStyle) })
    }
    var dailyFreshAutoCleanEnabled by remember(currentConfig) {
        mutableStateOf(currentConfig.dailyFreshAutoCleanEnabled)
    }

    val solarTimes = remember(solarBand) {
        SolarScheduleHelper.computeSolarTimes(solarBand)
    }

    val draftConfig = AutoRotateConfig(
        enabled = enabled,
        intervalHours = intervalHours,
        source = source,
        collectionId = if (source == AutoRotateSource.COLLECTION) selectedCollectionId else null,
        target = target,
        dayNightEnabled = dayNightEnabled,
        useSolarSchedule = useSolarSchedule,
        solarBand = solarBand,
        dayStartHour = dayStartHour,
        nightStartHour = nightStartHour,
        daySource = daySource,
        dayCollectionId = if (daySource == AutoRotateSource.COLLECTION) dayCollectionId else null,
        nightSource = nightSource,
        nightCollectionId = if (nightSource == AutoRotateSource.COLLECTION) nightCollectionId else null,
        separateScreenTargets = separateScreenTargets,
        homeSource = homeSource,
        homeCollectionId = if (homeSource == AutoRotateSource.COLLECTION) homeCollectionId else null,
        lockSource = lockSource,
        lockCollectionId = if (lockSource == AutoRotateSource.COLLECTION) lockCollectionId else null,
        rotateOnUnlock = rotateOnUnlock,
        skippedWallpaperIds = currentConfig.skippedWallpaperIds,
        dailyFreshEnabled = dailyFreshEnabled,
        dailyFreshStyle = dailyFreshStyle,
        dailyFreshAutoCleanEnabled = dailyFreshAutoCleanEnabled,
        dailyFreshLastGeneratedAt = currentConfig.dailyFreshLastGeneratedAt,
        aiRotationWifiOnly = aiRotationWifiOnly,
        aiRotationRequireCharging = aiRotationRequireCharging,
        aiRotationRequireBatteryNotLow = aiRotationRequireBatteryNotLow,
        aiRotationStylePlaylistEnabled = aiRotationStylePlaylistEnabled,
        aiRotationStylePlaylist = aiRotationStylePlaylist
            .ifEmpty { listOf(dailyFreshStyle) }
            .distinct()
            .sortedBy { it.ordinal },
        lastRotationAttemptAt = currentConfig.lastRotationAttemptAt,
        lastRotationSucceeded = currentConfig.lastRotationSucceeded,
        lastRotationMessage = currentConfig.lastRotationMessage,
        lastRotatedAt = currentConfig.lastRotatedAt,
        lastRotatedTitle = currentConfig.lastRotatedTitle,
        lastRotatedWallpaperId = currentConfig.lastRotatedWallpaperId,
    )

    val canSave = when {
        dailyFreshEnabled -> true
        separateScreenTargets ->
            (homeSource != AutoRotateSource.COLLECTION || !homeCollectionId.isNullOrBlank()) &&
                (lockSource != AutoRotateSource.COLLECTION || !lockCollectionId.isNullOrBlank())
        !dayNightEnabled ->
            source != AutoRotateSource.COLLECTION || !selectedCollectionId.isNullOrBlank()
        else ->
            (daySource != AutoRotateSource.COLLECTION || !dayCollectionId.isNullOrBlank()) &&
                (nightSource != AutoRotateSource.COLLECTION || !nightCollectionId.isNullOrBlank())
    }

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
                text = "Auto-Rotate & Day/Night",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Refresh wallpapers automatically or switch between Day and OLED Night pools.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Enable toggle card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { enabled = !enabled }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Autorenew,
                                    contentDescription = null,
                                    tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scheduled Rotation", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    !enabled -> "Paused"
                                    dayNightEnabled && dailyFreshEnabled ->
                                        "AI generates at ${dayStartHour}:00 & ${nightStartHour}:00"
                                    dayNightEnabled -> "Switches at ${dayStartHour}:00 & ${nightStartHour}:00"
                                    dailyFreshEnabled -> "AI generates every ${intervalHours}h"
                                    else -> "Every ${intervalHours}h automatically"
                                },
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

                    if (shouldRequestExactAlarmPermission(draftConfig, canScheduleExactAlarms)) {
                        ExactAlarmTimingNotice(
                            onOpenSettings = { openExactAlarmSettings(context) },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("autorotate_exact_alarm_notice"),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dayNightEnabled = !dayNightEnabled }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (dayNightEnabled) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (dayNightEnabled) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                    contentDescription = null,
                                    tint = if (dayNightEnabled) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Day / Night Switching", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    !dayNightEnabled && dailyFreshEnabled -> "Generate on the rotation interval"
                                    !dayNightEnabled -> "Use one source pool all day"
                                    dailyFreshEnabled -> "Generate at day & night transitions"
                                    else -> "Day ${dayStartHour}:00 · Night ${nightStartHour}:00"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = dayNightEnabled,
                            onCheckedChange = { dayNightEnabled = it },
                            modifier = Modifier.testTag("day_night_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { rotateOnUnlock = !rotateOnUnlock }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (rotateOnUnlock) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.LockOpen,
                                    contentDescription = null,
                                    tint = if (rotateOnUnlock) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Rotate on Unlock", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    !rotateOnUnlock -> "Only rotate on schedule"
                                    dailyFreshEnabled -> "Generates on unlock (15m cooldown)"
                                    else -> "Refreshes when due (15m cooldown)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rotateOnUnlock,
                            onCheckedChange = { rotateOnUnlock = it },
                            modifier = Modifier.testTag("rotate_on_unlock_switch"),
                        )
                    }

                    if (!dailyFreshEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { separateScreenTargets = !separateScreenTargets }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (separateScreenTargets) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.WbTwilight,
                                        contentDescription = null,
                                        tint = if (separateScreenTargets) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Separate Home & Lock Pools", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (separateScreenTargets) "Independent pools per screen" else "Shared pool for chosen target",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = separateScreenTargets,
                                onCheckedChange = { separateScreenTargets = it },
                                modifier = Modifier.testTag("separate_screen_pools_switch"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dailyFreshEnabled = !dailyFreshEnabled }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (dailyFreshEnabled) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (dailyFreshEnabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI Rotation", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (dailyFreshEnabled) {
                                    "Generate a new AI wallpaper on every rotation"
                                } else {
                                    "Rotate from existing library only"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = dailyFreshEnabled,
                            onCheckedChange = { dailyFreshEnabled = it },
                            modifier = Modifier.testTag("daily_fresh_switch"),
                        )
                    }
                }
            }

            if (dailyFreshEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "AI ROTATION STYLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (aiRotationStylePlaylistEnabled) {
                                "Cycle through your selected styles, using a fresh prompt for each AI wallpaper."
                            } else {
                                "A fresh prompt is planned automatically for each AI wallpaper in this style."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (!aiRotationStylePlaylistEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WallpaperStyle.entries.filter { it != WallpaperStyle.ALL }.forEach { style ->
                                    TintaFilterPill(
                                        selected = dailyFreshStyle == style,
                                        label = style.displayName,
                                        onClick = { dailyFreshStyle = style },
                                        modifier = Modifier.testTag("daily_fresh_style_${style.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    aiRotationStylePlaylistEnabled = !aiRotationStylePlaylistEnabled
                                    if (aiRotationStylePlaylistEnabled && aiRotationStylePlaylist.isEmpty()) {
                                        aiRotationStylePlaylist = listOf(dailyFreshStyle)
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Style Playlist", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (aiRotationStylePlaylistEnabled) {
                                        "${aiRotationStylePlaylist.size} styles · rotates in order each generation"
                                    } else {
                                        "Optional: rotate across multiple styles"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = aiRotationStylePlaylistEnabled,
                                onCheckedChange = { checked ->
                                    aiRotationStylePlaylistEnabled = checked
                                    if (checked && aiRotationStylePlaylist.isEmpty()) {
                                        aiRotationStylePlaylist = listOf(dailyFreshStyle)
                                    }
                                },
                                modifier = Modifier.testTag("ai_rotation_playlist_switch"),
                            )
                        }
                        if (aiRotationStylePlaylistEnabled) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WallpaperStyle.entries.filter { it != WallpaperStyle.ALL }.forEach { style ->
                                    val selected = style in aiRotationStylePlaylist
                                    TintaFilterPill(
                                        selected = selected,
                                        label = style.displayName,
                                        onClick = {
                                            aiRotationStylePlaylist = if (selected) {
                                                if (aiRotationStylePlaylist.size > 1) {
                                                    aiRotationStylePlaylist - style
                                                } else {
                                                    aiRotationStylePlaylist
                                                }
                                            } else {
                                                (aiRotationStylePlaylist + style).sortedBy { it.ordinal }
                                            }
                                        },
                                        modifier = Modifier.testTag(
                                            "ai_rotation_playlist_style_${style.name.lowercase()}",
                                        ),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Keep at least one style selected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { dailyFreshAutoCleanEnabled = !dailyFreshAutoCleanEnabled }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-clean old AI wallpapers", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Keep latest $DAILY_FRESH_KEEP_LATEST · favorites stay forever",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = dailyFreshAutoCleanEnabled,
                                onCheckedChange = { dailyFreshAutoCleanEnabled = it },
                                modifier = Modifier.testTag("daily_fresh_auto_clean_switch"),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Favorite an AI wallpaper to keep it permanently. Currently applied and collection wallpapers are also protected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "GUARDRAILS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "AI Rotation waits for these conditions before a scheduled run. Provider credits are your responsibility.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AiGuardrailToggle(
                            title = "Wi-Fi only",
                            subtitle = "Wait for an unmetered Wi-Fi connection",
                            checked = aiRotationWifiOnly,
                            tag = "ai_rotation_wifi_only_switch",
                            onCheckedChange = { aiRotationWifiOnly = it },
                        )
                        AiGuardrailToggle(
                            title = "Require charging",
                            subtitle = "Only generate while the device is charging",
                            checked = aiRotationRequireCharging,
                            tag = "ai_rotation_charging_switch",
                            onCheckedChange = { aiRotationRequireCharging = it },
                        )
                        AiGuardrailToggle(
                            title = "Battery not low",
                            subtitle = "Pause scheduled runs when battery is low",
                            checked = aiRotationRequireBatteryNotLow,
                            tag = "ai_rotation_battery_switch",
                            onCheckedChange = { aiRotationRequireBatteryNotLow = it },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                val nowMs = System.currentTimeMillis()
                val nextRunAt = remember(draftConfig) { nextAiRotationRunAtMillis(draftConfig, nowMs) }
                val lastAttempt = currentConfig.lastRotationAttemptAt
                val lastSuccess = currentConfig.lastRotationSucceeded
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .testTag("ai_rotation_status_card"),
                    ) {
                        Text(
                            text = "AI ROTATION STATUS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (lastSuccess) {
                                true -> "Last run succeeded"
                                false -> "Last run failed"
                                null -> "No runs recorded yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (lastAttempt > 0L) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = buildString {
                                    append(
                                        DateUtils.getRelativeTimeSpanString(
                                            lastAttempt,
                                            nowMs,
                                            DateUtils.MINUTE_IN_MILLIS,
                                        ).toString(),
                                    )
                                    currentConfig.lastRotationMessage?.let { msg ->
                                        append(" · $msg")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (lastSuccess == false) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (!enabled) {
                                "Next run: paused"
                            } else if (nextRunAt != null) {
                                "Next run: ${
                                    DateUtils.getRelativeTimeSpanString(
                                        nextRunAt,
                                        nowMs,
                                        DateUtils.MINUTE_IN_MILLIS,
                                    )
                                }"
                            } else {
                                "Next run: after the first scheduled run"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !dayNightEnabled) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("INTERVAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    TintaPillSegmentedRow(
                        options = RotationIntervals,
                        selected = intervalHours,
                        label = { "${it}h" },
                        tagFor = { "autorotate_interval_${it}h" },
                        onSelect = { intervalHours = it },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (!dailyFreshEnabled && separateScreenTargets) {
                SourcePoolPicker(
                    title = "HOME SCREEN POOL",
                    selectedSource = homeSource,
                    selectedCollectionId = homeCollectionId,
                    collections = collections,
                    tagPrefix = "home_pool",
                    onSelectSource = { homeSource = it },
                    onSelectCollection = { homeCollectionId = it },
                )
                Spacer(modifier = Modifier.height(14.dp))
                SourcePoolPicker(
                    title = "LOCK SCREEN POOL",
                    selectedSource = lockSource,
                    selectedCollectionId = lockCollectionId,
                    collections = collections,
                    tagPrefix = "lock_pool",
                    onSelectSource = { lockSource = it },
                    onSelectCollection = { lockCollectionId = it },
                )
            } else if (!dailyFreshEnabled && !dayNightEnabled) {
                SourcePoolPicker(
                    title = "SOURCE POOL",
                    selectedSource = source,
                    selectedCollectionId = selectedCollectionId,
                    collections = collections,
                    tagPrefix = "autorotate",
                    onSelectSource = { source = it },
                    onSelectCollection = { selectedCollectionId = it },
                )
            } else if (dayNightEnabled) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { useSolarSchedule = !useSolarSchedule },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Solar Sunrise / Sunset", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (useSolarSchedule) {
                                        "Today: ${solarTimes.formatSunrise()} – ${solarTimes.formatSunset()} (no GPS)"
                                    } else {
                                        "Use fixed hours instead"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = useSolarSchedule,
                                onCheckedChange = { useSolarSchedule = it },
                                modifier = Modifier.testTag("use_solar_schedule_switch"),
                            )
                        }
                        if (useSolarSchedule) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SolarLatitudeBand.entries.forEach { band ->
                                    TintaFilterPill(
                                        selected = solarBand == band,
                                        label = band.label,
                                        onClick = { solarBand = band },
                                        modifier = Modifier.testTag("solar_band_${band.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                if (!useSolarSchedule) {
                    Text("DAY STARTS AT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DayStartHours.forEach { h ->
                            TintaFilterPill(
                                selected = dayStartHour == h,
                                label = "$h:00 AM",
                                onClick = { dayStartHour = h },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (!dailyFreshEnabled) {
                    SourcePoolPicker(
                        title = "DAY POOL",
                        selectedSource = daySource,
                        selectedCollectionId = dayCollectionId,
                        collections = collections,
                        tagPrefix = "day",
                        onSelectSource = { daySource = it },
                        onSelectCollection = { dayCollectionId = it },
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                if (!useSolarSchedule) {
                    Text("NIGHT STARTS AT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NightStartHours.forEach { h ->
                            TintaFilterPill(
                                selected = nightStartHour == h,
                                label = "${h - 12}:00 PM",
                                onClick = { nightStartHour = h },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (!dailyFreshEnabled) {
                    SourcePoolPicker(
                        title = "NIGHT POOL",
                        selectedSource = nightSource,
                        selectedCollectionId = nightCollectionId,
                        collections = collections,
                        tagPrefix = "night",
                        onSelectSource = { nightSource = it },
                        onSelectCollection = { nightCollectionId = it },
                    )
                }
            }

            if (dailyFreshEnabled || !separateScreenTargets) {
                Spacer(modifier = Modifier.height(16.dp))

                Text("APPLY TO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                TintaPillSegmentedRow(
                    options = WallpaperTarget.entries,
                    selected = target,
                    label = {
                        when (it) {
                            WallpaperTarget.HOME -> "Home"
                            WallpaperTarget.LOCK -> "Lock"
                            WallpaperTarget.BOTH -> "Both"
                            WallpaperTarget.PAIRED -> "Paired"
                        }
                    },
                    tagFor = { "autorotate_target_${it.name.lowercase()}" },
                    onSelect = { target = it },
                )
            }

            if (!dailyFreshEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onSkipCurrent,
                        enabled = !isRotatingNow,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).testTag("autorotate_skip_current_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SkipNext,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Skip Current")
                    }
                    if (currentConfig.skippedWallpaperIds.isNotEmpty()) {
                        TextButton(
                            onClick = onClearSkipped,
                            modifier = Modifier.testTag("autorotate_clear_skipped_button"),
                        ) {
                            Text("Reset Skipped (${currentConfig.skippedWallpaperIds.size})")
                        }
                    }
                }
            }

            if (currentConfig.lastRotatedAt > 0L) {
                Spacer(modifier = Modifier.height(14.dp))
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

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { onRotateNow(draftConfig) },
                    enabled = !isRotatingNow && canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).testTag("autorotate_run_now_button"),
                ) {
                    if (isRotatingNow) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(imageVector = Icons.Outlined.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRotatingNow) "Rotating…" else "Rotate Now")
                }

                Button(
                    onClick = {
                        onSaveConfig(draftConfig)
                        onDismiss()
                    },
                    enabled = canSave,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).testTag("autorotate_save_button"),
                ) {
                    Text("Save Schedule")
                }
            }
        }
    }
}

@Composable
private fun ExactAlarmTimingNotice(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Timing may be delayed",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = "Allow Alarms & reminders for precise rotation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.82f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onOpenSettings,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("autorotate_exact_alarm_button"),
            ) {
                Text("Fix timing")
            }
        }
    }
}

@Composable
private fun AiGuardrailToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun SourcePoolPicker(
    title: String,
    selectedSource: AutoRotateSource,
    selectedCollectionId: String?,
    collections: List<CollectionSummary>,
    tagPrefix: String,
    onSelectSource: (AutoRotateSource) -> Unit,
    onSelectCollection: (String) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AutoRotateSource.entries.forEach { option ->
            val selected = selectedSource == option
            TintaFilterPill(
                selected = selected,
                label = option.label,
                onClick = { onSelectSource(option) },
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("${tagPrefix}_source_${option.name.lowercase()}"),
            )
        }
    }
    if (selectedSource == AutoRotateSource.COLLECTION && collections.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            collections.forEach { col ->
                TintaFilterPill(
                    selected = selectedCollectionId == col.id,
                    label = "${col.name} (${col.itemCount})",
                    onClick = { onSelectCollection(col.id) },
                )
            }
        }
    }
}
