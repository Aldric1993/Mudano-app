package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.LayoutMode
import com.example.ui.UnifyUiState
import com.example.ui.theme.AppThemeMode

@Composable
fun SettingsScreen(
    uiState: UnifyUiState,
    activeSessionCount: Int,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDefaultLayoutChange: (LayoutMode) -> Unit,
    onGlobalDesktopChange: (Boolean) -> Unit,
    onKeepAliveChange: (Boolean) -> Unit,
    onOpenExternalChange: (Boolean) -> Unit,
    onClearCookies: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClearCookies by remember { mutableStateOf(false) }
    var confirmResetDeck by remember { mutableStateOf(false) }
    val prefs = uiState.preferences

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Tune your multi-app workspace and privacy",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SettingsGroupCard(title = "Appearance", icon = Icons.Outlined.Palette) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = prefs.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = AppThemeMode.entries.size,
                                ),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                SettingsGroupCard(title = "Default split layout", icon = Icons.Outlined.Splitscreen) {
                    Text(
                        text = "Applied when launching Mudano Package Spaces",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LayoutMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = prefs.defaultLayoutMode == mode,
                                onClick = { onDefaultLayoutChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = LayoutMode.entries.size,
                                ),
                                modifier = Modifier.testTag("default_layout_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                SettingsGroupCard(title = "Browser & sessions", icon = Icons.Outlined.Memory) {
                    SettingsSwitchRow(
                        icon = Icons.Outlined.Memory,
                        title = "Keep sessions alive",
                        subtitle = if (activeSessionCount > 0) {
                            "$activeSessionCount social tabs currently warm in memory"
                        } else {
                            "Preserve scroll position and login state when switching tabs"
                        },
                        checked = prefs.keepSessionsAlive,
                        onCheckedChange = onKeepAliveChange,
                        testTag = "switch_keep_alive",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Outlined.DesktopWindows,
                        title = "Desktop site mode",
                        subtitle = "Request desktop layouts for every social pane",
                        checked = prefs.globalDesktopMode,
                        onCheckedChange = onGlobalDesktopChange,
                        testTag = "switch_global_desktop",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Outlined.OpenInBrowser,
                        title = "Open outside links externally",
                        subtitle = "Launch third-party links in your default browser",
                        checked = prefs.openExternalLinks,
                        onCheckedChange = onOpenExternalChange,
                        testTag = "switch_open_external",
                    )
                }
            }

            item {
                SettingsGroupCard(title = "Storage & privacy", icon = Icons.Outlined.Shield) {
                    SettingsActionRow(
                        icon = Icons.Outlined.CleaningServices,
                        title = "Clear cookies & cache",
                        subtitle = "Signs you out of embedded social sites and clears temp data",
                        onClick = { confirmClearCookies = true },
                        testTag = "action_clear_cookies",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Outlined.RestartAlt,
                        title = "Reset deck to defaults",
                        subtitle = "Restores default apps, presets, and layout preferences",
                        isDestructive = true,
                        onClick = { confirmResetDeck = true },
                        testTag = "action_reset_defaults",
                    )
                }
            }

            item {
                SettingsGroupCard(title = "About Mudano Package", icon = Icons.Outlined.Info) {
                    Text(
                        text = "Mudano Package keeps your selected social media apps, split presets, cookies, and web sessions strictly on your device. No external servers collect your browsing data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Version 1.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (confirmClearCookies) {
        AlertDialog(
            onDismissRequest = { confirmClearCookies = false },
            title = { Text("Clear cookies & cache?") },
            text = { Text("You will be signed out of social media sessions inside Mudano Package and cached pages will reload.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearCookies = false
                        onClearCookies()
                    },
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCookies = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmResetDeck) {
        AlertDialog(
            onDismissRequest = { confirmResetDeck = false },
            title = { Text("Reset deck to defaults?") },
            text = { Text("Custom apps, saved presets, and changed preferences will be reset to the starter setup.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetDeck = false
                        onResetDefaults()
                    },
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetDeck = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(4.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
