package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LayoutMode
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.unifyPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "unify_prefs")

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val defaultLayoutMode: LayoutMode = LayoutMode.SPLIT_VERTICAL,
    val globalDesktopMode: Boolean = false,
    val keepSessionsAlive: Boolean = true,
    val openExternalLinks: Boolean = false,
    val activePaneIds: List<String> = listOf("youtube", "instagram"),
    val splitRatio: Float = 0.5f,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LAYOUT = stringPreferencesKey("default_layout_mode")
        val GLOBAL_DESKTOP = booleanPreferencesKey("global_desktop_mode")
        val KEEP_ALIVE = booleanPreferencesKey("keep_sessions_alive")
        val OPEN_EXTERNAL = booleanPreferencesKey("open_external_links")
        val ACTIVE_PANES = stringPreferencesKey("active_pane_ids")
        val SPLIT_RATIO = floatPreferencesKey("split_ratio")
    }

    val preferences: Flow<UserPreferences> = context.unifyPrefsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { AppThemeMode.valueOf(it) }.getOrNull()
        } ?: AppThemeMode.SYSTEM

        val layout = prefs[Keys.DEFAULT_LAYOUT]?.let {
            runCatching { LayoutMode.valueOf(it) }.getOrNull()
        } ?: LayoutMode.SPLIT_VERTICAL

        val panes = prefs[Keys.ACTIVE_PANES]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: listOf("youtube", "instagram")

        UserPreferences(
            themeMode = theme,
            defaultLayoutMode = layout,
            globalDesktopMode = prefs[Keys.GLOBAL_DESKTOP] ?: false,
            keepSessionsAlive = prefs[Keys.KEEP_ALIVE] ?: true,
            openExternalLinks = prefs[Keys.OPEN_EXTERNAL] ?: false,
            activePaneIds = panes,
            splitRatio = (prefs[Keys.SPLIT_RATIO] ?: 0.5f).coerceIn(0.25f, 0.75f),
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.unifyPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultLayoutMode(mode: LayoutMode) {
        context.unifyPrefsDataStore.edit { it[Keys.DEFAULT_LAYOUT] = mode.name }
    }

    suspend fun setGlobalDesktopMode(enabled: Boolean) {
        context.unifyPrefsDataStore.edit { it[Keys.GLOBAL_DESKTOP] = enabled }
    }

    suspend fun setKeepSessionsAlive(enabled: Boolean) {
        context.unifyPrefsDataStore.edit { it[Keys.KEEP_ALIVE] = enabled }
    }

    suspend fun setOpenExternalLinks(enabled: Boolean) {
        context.unifyPrefsDataStore.edit { it[Keys.OPEN_EXTERNAL] = enabled }
    }

    suspend fun setActivePaneIds(ids: List<String>) {
        context.unifyPrefsDataStore.edit { it[Keys.ACTIVE_PANES] = ids.joinToString(",") }
    }

    suspend fun setSplitRatio(ratio: Float) {
        context.unifyPrefsDataStore.edit { it[Keys.SPLIT_RATIO] = ratio.coerceIn(0.25f, 0.75f) }
    }

    suspend fun resetAll() {
        context.unifyPrefsDataStore.edit { it.clear() }
    }
}
