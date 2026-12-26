package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppColorPalettes
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.TerminalPalettes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "shellvault_settings")

data class AppSettings(
    val terminalThemeId: String = TerminalPalettes.TermiusObsidian.id,
    val terminalFontSizeSp: Float = 13f,
    val keepScreenOn: Boolean = true,
    val hapticBell: Boolean = true,
    val showHiddenSftpFiles: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val appPaletteId: String = AppColorPalettes.Emerald.id,
    val dynamicColor: Boolean = false,
    val amoledBlack: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val TERMINAL_THEME_ID = stringPreferencesKey("terminal_theme_id")
        val TERMINAL_FONT_SIZE = floatPreferencesKey("terminal_font_size")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val HAPTIC_BELL = booleanPreferencesKey("haptic_bell")
        val SHOW_HIDDEN_SFTP = booleanPreferencesKey("show_hidden_sftp")
        val DARK_THEME = booleanPreferencesKey("dark_theme") // legacy fallback
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val APP_PALETTE_ID = stringPreferencesKey("app_palette_id")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val SNIPPETS_SEEDED = booleanPreferencesKey("snippets_seeded")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawMode = prefs[Keys.APP_THEME_MODE]
        val resolvedMode = if (rawMode != null) {
            AppThemeMode.fromId(rawMode)
        } else {
            val legacyDark = prefs[Keys.DARK_THEME] ?: true
            if (legacyDark) AppThemeMode.DARK else AppThemeMode.LIGHT
        }
        AppSettings(
            terminalThemeId = prefs[Keys.TERMINAL_THEME_ID] ?: TerminalPalettes.TermiusObsidian.id,
            terminalFontSizeSp = prefs[Keys.TERMINAL_FONT_SIZE] ?: 13f,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            hapticBell = prefs[Keys.HAPTIC_BELL] ?: true,
            showHiddenSftpFiles = prefs[Keys.SHOW_HIDDEN_SFTP] ?: false,
            themeMode = resolvedMode,
            appPaletteId = prefs[Keys.APP_PALETTE_ID] ?: AppColorPalettes.Emerald.id,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            amoledBlack = prefs[Keys.AMOLED_BLACK] ?: false
        )
    }

    val isSnippetsSeeded: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SNIPPETS_SEEDED] ?: false
    }

    suspend fun setTerminalTheme(themeId: String) {
        context.dataStore.edit { it[Keys.TERMINAL_THEME_ID] = themeId }
    }

    suspend fun setTerminalFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.TERMINAL_FONT_SIZE] = sizeSp.coerceIn(10f, 22f) }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setHapticBell(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_BELL] = enabled }
    }

    suspend fun setShowHiddenSftpFiles(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HIDDEN_SFTP] = show }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit {
            it[Keys.APP_THEME_MODE] = mode.id
            it[Keys.DARK_THEME] = (mode == AppThemeMode.DARK)
        }
    }

    suspend fun setAppPalette(paletteId: String) {
        context.dataStore.edit { it[Keys.APP_PALETTE_ID] = paletteId }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun markSnippetsSeeded() {
        context.dataStore.edit { it[Keys.SNIPPETS_SEEDED] = true }
    }
}
