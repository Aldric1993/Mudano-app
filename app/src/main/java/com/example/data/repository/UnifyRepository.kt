package com.example.data.repository

import android.net.Uri
import com.example.data.local.DefaultSocialCatalog
import com.example.data.local.PreferencesRepository
import com.example.data.local.UnifyDao
import com.example.data.local.UserPreferences
import com.example.data.model.LayoutMode
import com.example.data.model.SocialAppEntity
import com.example.data.model.SocialCategory
import com.example.data.model.WorkspacePresetEntity
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import java.util.UUID

class UnifyRepository(
    private val dao: UnifyDao,
    private val prefs: PreferencesRepository,
) {
    val allApps: Flow<List<SocialAppEntity>> = dao.observeAllApps()
    val presets: Flow<List<WorkspacePresetEntity>> = dao.observePresets()
    val userPreferences: Flow<UserPreferences> = prefs.preferences

    suspend fun ensureSeeded() {
        val existingIds = dao.getExistingAppIds().toSet()
        if (existingIds.isEmpty()) {
            dao.insertApps(DefaultSocialCatalog.defaultApps)
        } else {
            val missingDefaults = DefaultSocialCatalog.defaultApps.filter { it.id !in existingIds }
            if (missingDefaults.isNotEmpty()) {
                dao.insertApps(missingDefaults)
            }
        }
        if (dao.getPresetCount() == 0) {
            dao.insertPresets(DefaultSocialCatalog.defaultPresets)
        }
    }

    suspend fun setAppSelected(id: String, selected: Boolean) {
        dao.setAppSelected(id, selected)
    }

    suspend fun setAppPreferDesktop(id: String, preferDesktop: Boolean) {
        dao.setAppPreferDesktop(id, preferDesktop)
    }

    suspend fun updateAppOrder(orderedApps: List<SocialAppEntity>) {
        val updated = orderedApps.mapIndexed { index, app ->
            app.copy(sortOrder = index)
        }
        dao.updateApps(updated)
    }

    suspend fun addCustomApp(
        name: String,
        rawUrl: String,
        category: SocialCategory,
        accentColorHex: Long,
        description: String,
    ): Result<SocialAppEntity> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter an app name."))
        }
        val normalized = normalizeSecureUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Please enter a valid web address (https://...)."))

        val badge = buildBadgeLabel(trimmedName)
        val newApp = SocialAppEntity(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = trimmedName,
            url = normalized,
            category = category.name,
            accentColorHex = accentColorHex,
            badgeLabel = badge,
            description = description.trim().ifEmpty { Uri.parse(normalized).host ?: normalized },
            isSelected = true,
            isCustom = true,
            sortOrder = 999,
        )
        dao.insertApp(newApp)
        return Result.success(newApp)
    }

    suspend fun restoreApp(app: SocialAppEntity) {
        dao.insertApp(app)
    }

    suspend fun deleteCustomApp(id: String) {
        dao.deleteAppById(id)
    }

    suspend fun savePreset(name: String, layoutMode: LayoutMode, appIds: List<String>): Result<WorkspacePresetEntity> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a name for this preset."))
        }
        if (appIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one app first."))
        }
        val preset = WorkspacePresetEntity(
            id = "preset_${UUID.randomUUID().toString().take(8)}",
            name = trimmed,
            layoutMode = layoutMode.name,
            appIdsCsv = appIds.distinct().take(4).joinToString(","),
            isDefault = false,
        )
        dao.insertPreset(preset)
        return Result.success(preset)
    }

    suspend fun deletePreset(id: String) {
        dao.deletePresetById(id)
    }

    suspend fun resetDefaults() {
        dao.clearAllApps()
        dao.clearAllPresets()
        dao.insertApps(DefaultSocialCatalog.defaultApps)
        dao.insertPresets(DefaultSocialCatalog.defaultPresets)
        prefs.resetAll()
    }

    suspend fun setThemeMode(mode: AppThemeMode) = prefs.setThemeMode(mode)
    suspend fun setDefaultLayoutMode(mode: LayoutMode) = prefs.setDefaultLayoutMode(mode)
    suspend fun setGlobalDesktopMode(enabled: Boolean) = prefs.setGlobalDesktopMode(enabled)
    suspend fun setKeepSessionsAlive(enabled: Boolean) = prefs.setKeepSessionsAlive(enabled)
    suspend fun setOpenExternalLinks(enabled: Boolean) = prefs.setOpenExternalLinks(enabled)
    suspend fun setActivePaneIds(ids: List<String>) = prefs.setActivePaneIds(ids)
    suspend fun setSplitRatio(ratio: Float) = prefs.setSplitRatio(ratio)

    companion object {
        fun normalizeSecureUrl(raw: String): String? {
            val cleaned = raw.trim()
            if (cleaned.isEmpty()) return null
            val lower = cleaned.lowercase(Locale.US)
            if (lower.startsWith("javascript:") ||
                lower.startsWith("file:") ||
                lower.startsWith("data:") ||
                lower.startsWith("content:")
            ) {
                return null
            }
            val withScheme = when {
                lower.startsWith("https://") -> cleaned
                lower.startsWith("http://") -> "https://" + cleaned.removePrefix("http://").removePrefix("HTTP://")
                else -> "https://$cleaned"
            }
            val parsed = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
            val host = parsed.host ?: return null
            if (!host.contains(".") || host.contains(" ")) return null
            return withScheme
        }

        fun buildBadgeLabel(name: String): String {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.US)
                name.length >= 2 -> name.take(2).uppercase(Locale.US)
                else -> name.uppercase(Locale.US)
            }
        }
    }
}
