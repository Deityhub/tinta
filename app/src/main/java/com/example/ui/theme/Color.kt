package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.data.AccentPalette

// Shared neutral tonal surface hierarchy (Light — warm gallery alabaster)
private val LightBg = Color(0xFFF6F4EF)
private val LightOnBg = Color(0xFF14131A)
private val LightSurfaceLowest = Color(0xFFFFFFFF)
private val LightSurfaceLow = Color(0xFFFAF8F4)
private val LightSurfaceContainer = Color(0xFFF1EEE8)
private val LightSurfaceHigh = Color(0xFFEAE6DE)
private val LightSurfaceHighest = Color(0xFFE2DDD4)
private val LightOnSurfaceVar = Color(0xFF5D5B69)
private val LightOutline = Color(0xFFCFCAC0)
private val LightOutlineVar = Color(0xFFE4E0D8)

private val LightErr = Color(0xFFBA1A32)
private val LightOnErr = Color(0xFFFFFFFF)
private val LightErrContainer = Color(0xFFFFDAD9)
private val LightOnErrContainer = Color(0xFF41000B)

// Shared neutral tonal surface hierarchy (Dark — smoked obsidian slate)
private val DarkBg = Color(0xFF0E0E14)
private val DarkOnBg = Color(0xFFF3F1EB)
private val DarkSurfaceLowest = Color(0xFF09090D)
private val DarkSurfaceLow = Color(0xFF14141C)
private val DarkSurfaceContainer = Color(0xFF1B1B24)
private val DarkSurfaceHigh = Color(0xFF23232F)
private val DarkSurfaceHighest = Color(0xFF2C2C3A)
private val DarkOnSurfaceVar = Color(0xFFA7A5B5)
private val DarkOutline = Color(0xFF3A3A4A)
private val DarkOutlineVar = Color(0xFF272734)

private val DarkErr = Color(0xFFFFB3B6)
private val DarkOnErr = Color(0xFF680016)
private val DarkErrContainer = Color(0xFF8C142B)
private val DarkOnErrContainer = Color(0xFFFFDAD9)

fun lightPaletteFor(palette: AccentPalette): ColorScheme = when (palette) {
    AccentPalette.IRIS -> lightColorScheme(
        primary = Color(0xFF5440E5),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE6E0FF),
        onPrimaryContainer = Color(0xFF1A0B6E),
        secondary = Color(0xFFCC5236),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFE1D8),
        onSecondaryContainer = Color(0xFF541404),
        tertiary = Color(0xFF007A74),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBDF2EE),
        onTertiaryContainer = Color(0xFF00201E),
    )
    AccentPalette.CORAL -> lightColorScheme(
        primary = Color(0xFFC04229),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDDD4),
        onPrimaryContainer = Color(0xFF410D00),
        secondary = Color(0xFF6E4DB8),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFEDE0FF),
        onSecondaryContainer = Color(0xFF250B5E),
        tertiary = Color(0xFF1D7466),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFC2F0E5),
        onTertiaryContainer = Color(0xFF00211B),
    )
    AccentPalette.JADE -> lightColorScheme(
        primary = Color(0xFF0B7257),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB7F2DC),
        onPrimaryContainer = Color(0xFF002117),
        secondary = Color(0xFFBF6426),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFE2CF),
        onSecondaryContainer = Color(0xFF3E1900),
        tertiary = Color(0xFF315CB3),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD9E3FF),
        onTertiaryContainer = Color(0xFF001947),
    )
    AccentPalette.OCEAN -> lightColorScheme(
        primary = Color(0xFF135EB0),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD3E4FF),
        onPrimaryContainer = Color(0xFF001C3D),
        secondary = Color(0xFFBE4367),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDAE2),
        onSecondaryContainer = Color(0xFF3F0019),
        tertiary = Color(0xFF007677),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFBCEFEF),
        onTertiaryContainer = Color(0xFF002020),
    )
}.copy(
    background = LightBg,
    onBackground = LightOnBg,
    surface = LightBg,
    onSurface = LightOnBg,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightOnSurfaceVar,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVar,
    error = LightErr,
    onError = LightOnErr,
    errorContainer = LightErrContainer,
    onErrorContainer = LightOnErrContainer,
)

fun darkPaletteFor(palette: AccentPalette): ColorScheme = when (palette) {
    AccentPalette.IRIS -> darkColorScheme(
        primary = Color(0xFFB5A9FF),
        onPrimary = Color(0xFF211178),
        primaryContainer = Color(0xFF362780),
        onPrimaryContainer = Color(0xFFE8E3FF),
        secondary = Color(0xFFFFB49F),
        onSecondary = Color(0xFF561808),
        secondaryContainer = Color(0xFF6B2A1A),
        onSecondaryContainer = Color(0xFFFFE0D6),
        tertiary = Color(0xFF7CE6DD),
        onTertiary = Color(0xFF003734),
        tertiaryContainer = Color(0xFF0A4F4B),
        onTertiaryContainer = Color(0xFFBDF2EE),
    )
    AccentPalette.CORAL -> darkColorScheme(
        primary = Color(0xFFFFB4A0),
        onPrimary = Color(0xFF5C1504),
        primaryContainer = Color(0xFF7A2815),
        onPrimaryContainer = Color(0xFFFFDDD4),
        secondary = Color(0xFFCBB6FF),
        onSecondary = Color(0xFF331870),
        secondaryContainer = Color(0xFF4A2E8A),
        onSecondaryContainer = Color(0xFFEDE0FF),
        tertiary = Color(0xFF83DEC9),
        onTertiary = Color(0xFF00382E),
        tertiaryContainer = Color(0xFF0F5145),
        onTertiaryContainer = Color(0xFFC2F0E5),
    )
    AccentPalette.JADE -> darkColorScheme(
        primary = Color(0xFF80E2BF),
        onPrimary = Color(0xFF003829),
        primaryContainer = Color(0xFF00513D),
        onPrimaryContainer = Color(0xFFB7F2DC),
        secondary = Color(0xFFFFB98C),
        onSecondary = Color(0xFF4E2300),
        secondaryContainer = Color(0xFF6E350B),
        onSecondaryContainer = Color(0xFFFFE2CF),
        tertiary = Color(0xFFADC7FF),
        onTertiary = Color(0xFF002E6E),
        tertiaryContainer = Color(0xFF1A438A),
        onTertiaryContainer = Color(0xFFD9E3FF),
    )
    AccentPalette.OCEAN -> darkColorScheme(
        primary = Color(0xFFA2C9FF),
        onPrimary = Color(0xFF00315F),
        primaryContainer = Color(0xFF004788),
        onPrimaryContainer = Color(0xFFD3E4FF),
        secondary = Color(0xFFFFB1C4),
        onSecondary = Color(0xFF5C0C2A),
        secondaryContainer = Color(0xFF7B2142),
        onSecondaryContainer = Color(0xFFFFDAE2),
        tertiary = Color(0xFF82DCDF),
        onTertiary = Color(0xFF003738),
        tertiaryContainer = Color(0xFF0D4E50),
        onTertiaryContainer = Color(0xFFBCEFEF),
    )
}.copy(
    background = DarkBg,
    onBackground = DarkOnBg,
    surface = DarkBg,
    onSurface = DarkOnBg,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceVar,
    surfaceContainerLowest = DarkSurfaceLowest,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVar,
    error = DarkErr,
    onError = DarkOnErr,
    errorContainer = DarkErrContainer,
    onErrorContainer = DarkOnErrContainer,
)

fun ColorScheme.withAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E13),
    surfaceContainer = Color(0xFF15151C),
    surfaceContainerHigh = Color(0xFF1E1E28),
    surfaceContainerHighest = Color(0xFF282834),
    surfaceVariant = Color(0xFF1E1E28),
    outlineVariant = Color(0xFF23232E),
)
