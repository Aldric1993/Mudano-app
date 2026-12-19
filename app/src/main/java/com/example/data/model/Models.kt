package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SocialCategory(val label: String) {
    ALL("All"),
    VISUAL("Visual"),
    MICROBLOG("Microblog"),
    VIDEO("Video"),
    COMMUNITY("Community"),
    MESSAGING("Messaging"),
    PROFESSIONAL("Work"),
    CUSTOM("Custom"),
}

enum class LayoutMode(val label: String, val maxPanes: Int) {
    SINGLE("Single", 1),
    SPLIT_VERTICAL("Stack", 2),
    SPLIT_HORIZONTAL("Side", 2),
    QUAD("Quad", 4),
}

enum class AppDestination {
    HUB,
    SPACES,
    APPS,
    SETTINGS,
}

@Entity(tableName = "social_apps")
data class SocialAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val category: String,
    val accentColorHex: Long,
    val badgeLabel: String,
    val description: String,
    val isSelected: Boolean,
    val isCustom: Boolean = false,
    val sortOrder: Int,
    val preferDesktop: Boolean = false,
) {
    fun categoryEnum(): SocialCategory =
        runCatching { SocialCategory.valueOf(category) }.getOrDefault(SocialCategory.CUSTOM)
}

@Entity(tableName = "workspace_presets")
data class WorkspacePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val layoutMode: String,
    val appIdsCsv: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun layoutModeEnum(): LayoutMode =
        runCatching { LayoutMode.valueOf(layoutMode) }.getOrDefault(LayoutMode.SPLIT_VERTICAL)

    fun appIds(): List<String> =
        appIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
