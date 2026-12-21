package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "prismwall_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val accentPaletteKey = stringPreferencesKey("accent_palette")
    private val useDynamicColorKey = booleanPreferencesKey("use_dynamic_color")
    private val useAmoledBlackKey = booleanPreferencesKey("use_amoled_black")
    private val dialogStyleKey = stringPreferencesKey("dialog_style")

    val themeSettings: Flow<ThemeSettings> = context.themeDataStore.data.map { prefs ->
        val mode = runCatching {
            ThemeMode.valueOf(prefs[themeModeKey] ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)

        val palette = runCatching {
            AccentPalette.valueOf(prefs[accentPaletteKey] ?: AccentPalette.IRIS.name)
        }.getOrDefault(AccentPalette.IRIS)

        val dynamicColor = prefs[useDynamicColorKey] ?: true
        val amoledBlack = prefs[useAmoledBlackKey] ?: false
        val dialogStyle = when (prefs[dialogStyleKey]) {
            DialogStyle.MATERIAL_YOU.name -> DialogStyle.MATERIAL_YOU
            else -> DialogStyle.DEFAULT
        }

        ThemeSettings(
            mode = mode,
            accentPalette = palette,
            useDynamicColor = dynamicColor,
            useAmoledBlack = amoledBlack,
            dialogStyle = dialogStyle,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.themeDataStore.edit { prefs ->
            prefs[accentPaletteKey] = palette.name
            prefs[useDynamicColorKey] = false
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[useDynamicColorKey] = enabled
        }
    }

    suspend fun setUseAmoledBlack(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[useAmoledBlackKey] = enabled
        }
    }

    suspend fun setDialogStyle(style: DialogStyle) {
        context.themeDataStore.edit { prefs ->
            prefs[dialogStyleKey] = style.name
        }
    }
}
