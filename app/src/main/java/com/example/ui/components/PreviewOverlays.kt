package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ColorPaletteExtractor
import com.example.data.ExtractedPalette

@Composable
fun SafeZoneGuidesOverlay(
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("safe_zone_guides_overlay"),
    ) {
        val w = size.width
        val h = size.height
        val guideStroke = Stroke(
            width = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
        )
        val lineColor = Color.White.copy(alpha = 0.72f)
        val scrimZoneColor = Color.Cyan.copy(alpha = 0.10f)
        val edgeColor = Color.White.copy(alpha = 0.45f)

        // Status bar band
        val statusBarBottom = h * 0.055f
        drawRect(
            color = scrimZoneColor,
            topLeft = Offset.Zero,
            size = Size(w, statusBarBottom),
        )
        drawLine(
            color = edgeColor,
            start = Offset(0f, statusBarBottom),
            end = Offset(w, statusBarBottom),
            strokeWidth = 1.dp.toPx(),
        )

        // Center camera punch-hole cutout guide (Samsung / Pixel / Android flagships)
        val punchRadius = 11.dp.toPx()
        val punchCenterY = statusBarBottom * 0.56f
        drawCircle(
            color = Color.Black.copy(alpha = 0.65f),
            radius = punchRadius,
            center = Offset(w / 2f, punchCenterY),
        )
        drawCircle(
            color = Color.Cyan.copy(alpha = 0.85f),
            radius = punchRadius,
            center = Offset(w / 2f, punchCenterY),
            style = Stroke(width = 1.6.dp.toPx()),
        )

        // Lock Screen clock & date safe zone (upper third)
        val clockLeft = w * 0.16f
        val clockTop = h * 0.11f
        val clockWidth = w * 0.68f
        val clockHeight = h * 0.19f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset(clockLeft, clockTop),
            size = Size(clockWidth, clockHeight),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
        )
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(clockLeft, clockTop),
            size = Size(clockWidth, clockHeight),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            style = guideStroke,
        )

        // Side safe margin hairlines
        val marginX = 20.dp.toPx()
        drawLine(
            color = edgeColor,
            start = Offset(marginX, statusBarBottom),
            end = Offset(marginX, h * 0.90f),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = edgeColor,
            start = Offset(w - marginX, statusBarBottom),
            end = Offset(w - marginX, h * 0.90f),
            strokeWidth = 1.dp.toPx(),
        )

        // Home dock & gesture navigation pill zone at bottom
        val navPillW = w * 0.34f
        val navPillH = 5.dp.toPx()
        drawRoundRect(
            color = Color.Cyan.copy(alpha = 0.78f),
            topLeft = Offset((w - navPillW) / 2f, h - 22.dp.toPx()),
            size = Size(navPillW, navPillH),
            cornerRadius = CornerRadius(navPillH / 2f, navPillH / 2f),
        )
    }

    // Subtle labels anchored in the safe zones
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.62f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 56.dp),
        ) {
            Text(
                text = "Cutout + Lock Clock Safe Zone",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun MaterialYouSystemPreviewOverlay(
    palette: ExtractedPalette,
    modifier: Modifier = Modifier,
) {
    var darkSchemePreview by remember { mutableStateOf(true) }
    var sampleSwitchOn by remember { mutableStateOf(true) }
    var brightnessLevel by remember { mutableFloatStateOf(0.72f) }

    val sim = remember(palette, darkSchemePreview) {
        ColorPaletteExtractor.deriveSystemColors(palette, isDark = darkSchemePreview)
    }

    val surfaceColor = Color(sim.surface)
    val surfaceHigh = Color(sim.surfaceContainerHigh)
    val primary = Color(sim.primary)
    val onPrimary = Color(sim.onPrimary)
    val primaryContainer = Color(sim.primaryContainer)
    val onPrimaryContainer = Color(sim.onPrimaryContainer)
    val secondaryContainer = Color(sim.secondaryContainer)
    val onSecondaryContainer = Color(sim.onSecondaryContainer)
    val tertiaryContainer = Color(sim.tertiaryContainer)
    val onTertiaryContainer = Color(sim.onTertiaryContainer)
    val onSurface = Color(sim.onSurface)
    val onSurfaceVariant = Color(sim.onSurfaceVariant)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.34f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 66.dp, bottom = 148.dp)
            .testTag("system_colors_preview_overlay"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header pill showing extracted seed & Dark/Light M3 toggle
        Surface(
            shape = CircleShape,
            color = surfaceColor.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, onSurface.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(sim.seedColor))
                        .border(1.dp, onSurface.copy(alpha = 0.3f), CircleShape),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Dynamic Material You Tokens",
                    style = MaterialTheme.typography.labelLarge,
                    color = onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = { darkSchemePreview = !darkSchemePreview },
                    shape = CircleShape,
                    color = primaryContainer,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("system_preview_tone_toggle"),
                ) {
                    Text(
                        text = if (darkSchemePreview) "Dark" else "Light",
                        style = MaterialTheme.typography.labelMedium,
                        color = onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Mock Android Quick Settings shade
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = surfaceColor.copy(alpha = 0.94f),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "QUICK SETTINGS SHADE",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                )

                // Brightness slider
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.BrightnessHigh,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Slider(
                        value = brightnessLevel,
                        onValueChange = { brightnessLevel = it },
                        colors = SliderDefaults.colors(
                            thumbColor = primary,
                            activeTrackColor = primary,
                            inactiveTrackColor = surfaceHigh,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                // 2x2 Quick Settings Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MockQsTile(
                        icon = Icons.Filled.Wifi,
                        title = "Internet",
                        subtitle = "5GHz Wi-Fi",
                        containerColor = primaryContainer,
                        contentColor = onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MockQsTile(
                        icon = Icons.Filled.Bluetooth,
                        title = "Bluetooth",
                        subtitle = "Connected",
                        containerColor = primaryContainer,
                        contentColor = onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MockQsTile(
                        icon = Icons.Filled.DarkMode,
                        title = "Theme",
                        subtitle = if (darkSchemePreview) "Dark" else "Light",
                        containerColor = secondaryContainer,
                        contentColor = onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MockQsTile(
                        icon = Icons.Filled.ScreenRotation,
                        title = "Auto-rotate",
                        subtitle = "Off",
                        containerColor = surfaceHigh,
                        contentColor = onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Mock Material 3 Controls & Accents card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceColor.copy(alpha = 0.94f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = primary,
                    modifier = Modifier.height(40.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Primary",
                            style = MaterialTheme.typography.labelLarge,
                            color = onPrimary,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = tertiaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = onTertiaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Switch(
                    checked = sampleSwitchOn,
                    onCheckedChange = { sampleSwitchOn = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onPrimary,
                        checkedTrackColor = primary,
                        uncheckedThumbColor = onSurfaceVariant,
                        uncheckedTrackColor = surfaceHigh,
                    ),
                )
            }
        }
    }
}

@Composable
private fun MockQsTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier.height(62.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                )
            }
        }
    }
}
