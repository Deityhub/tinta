package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.LiveWallpaperConfig
import com.example.data.LiveWallpaperMode
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPresets
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveWallpaperSheet(
    currentConfig: LiveWallpaperConfig,
    studioHexStops: List<String>,
    onSaveAndApply: (LiveWallpaperConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember(currentConfig) { mutableStateOf(currentConfig.mode) }
    var parallaxEnabled by remember(currentConfig) { mutableStateOf(currentConfig.parallaxEnabled) }
    var parallaxStrength by remember(currentConfig) { mutableFloatStateOf(currentConfig.parallaxStrength) }
    var animationSpeed by remember(currentConfig) { mutableFloatStateOf(currentConfig.animationSpeed) }
    var hexStops by remember(currentConfig) { mutableStateOf(currentConfig.hexStops) }
    var pauseOnBatterySaver by remember(currentConfig) { mutableStateOf(currentConfig.pauseOnBatterySaver) }
    var subtleOffsetScroll by remember(currentConfig) { mutableStateOf(currentConfig.subtleOffsetScroll) }

    val previewColors = remember(hexStops) {
        val parsed = hexStops.mapNotNull { ProceduralConfig.parseHexOrNull(it) }.map { Color(it) }
        if (parsed.size >= 2) parsed else listOf(Color(0xFF0E0D18), Color(0xFF5642E6), Color(0xFF12A89D))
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.MotionPhotosOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live & Parallax",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Lightweight gyroscope depth & ambient motion.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Mode chips
            Text(
                text = "MODE",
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
                LiveWallpaperMode.entries.forEach { entry ->
                    KromellFilterPill(
                        selected = mode == entry,
                        label = entry.label,
                        onClick = { mode = entry },
                        modifier = Modifier.testTag("live_mode_${entry.name.lowercase()}"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (mode == LiveWallpaperMode.PARALLAX_PHOTO && !currentConfig.photoTitle.isNullOrBlank()) {
                    "Photo: ${currentConfig.photoTitle}"
                } else {
                    mode.subtitle
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (mode != LiveWallpaperMode.PARALLAX_PHOTO) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "PALETTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(previewColors)),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (studioHexStops.size >= 2) {
                        KromellFilterPill(
                            selected = hexStops == studioHexStops,
                            label = "Design Studio",
                            onClick = { hexStops = studioHexStops.take(4) },
                            modifier = Modifier.testTag("live_palette_studio"),
                        )
                    }
                    ProceduralPresets.palettes.forEach { preset ->
                        KromellFilterPill(
                            selected = hexStops == preset.hexColors,
                            label = preset.label,
                            onClick = { hexStops = preset.hexColors },
                            modifier = Modifier.testTag("live_palette_${preset.id}"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { parallaxEnabled = !parallaxEnabled }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ScreenRotation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gyroscope Parallax",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Subtle tilt depth that sleeps when resting",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = parallaxEnabled,
                            onCheckedChange = { parallaxEnabled = it },
                            modifier = Modifier.testTag("live_parallax_switch"),
                        )
                    }

                    if (parallaxEnabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Depth",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(56.dp),
                            )
                            Slider(
                                value = parallaxStrength,
                                onValueChange = { parallaxStrength = it },
                                valueRange = 0.1f..1f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_depth_slider"),
                            )
                            Text(
                                text = "${(parallaxStrength * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(38.dp),
                            )
                        }
                    }

                    if (mode != LiveWallpaperMode.PARALLAX_PHOTO) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Speed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(56.dp),
                            )
                            Slider(
                                value = animationSpeed,
                                onValueChange = { animationSpeed = it },
                                valueRange = 0.25f..1.4f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_speed_slider"),
                            )
                            Text(
                                text = when {
                                    animationSpeed < 0.55f -> "Calm"
                                    animationSpeed < 0.95f -> "Soft"
                                    else -> "Lively"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(42.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pauseOnBatterySaver = !pauseOnBatterySaver }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BatterySaver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pause on Battery Saver",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Stops motion & sensors when low power is on",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = pauseOnBatterySaver,
                            onCheckedChange = { pauseOnBatterySaver = it },
                            modifier = Modifier.testTag("live_battery_saver_switch"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Runs on a dedicated low-CPU background thread capped under 30 FPS and automatically pauses when your screen is off or covered.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val updated = currentConfig.copy(
                        mode = mode,
                        parallaxEnabled = parallaxEnabled,
                        parallaxStrength = parallaxStrength,
                        animationSpeed = animationSpeed,
                        hexStops = hexStops,
                        pauseOnBatterySaver = pauseOnBatterySaver,
                        subtleOffsetScroll = subtleOffsetScroll,
                    )
                    onSaveAndApply(updated)
                    onDismiss()
                },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_live_wallpaper_button"),
            ) {
                Text(
                    text = "Preview & Apply Live Wallpaper",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
