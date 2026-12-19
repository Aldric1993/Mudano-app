package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Splitscreen
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppDestination
import com.example.ui.MainViewModel
import com.example.ui.UiMessage
import com.example.ui.components.AddCustomAppSheet
import com.example.ui.components.SavePresetDialog
import com.example.ui.screens.AppsDirectoryScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpacesScreen
import com.example.ui.theme.UnifyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            UnifyTheme(themeMode = uiState.preferences.themeMode) {
                UnifyAppShell(viewModel = viewModel)
            }
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val PrimaryNavItems = listOf(
    NavItem(
        destination = AppDestination.HUB,
        labelRes = R.string.nav_hub,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_hub",
    ),
    NavItem(
        destination = AppDestination.SPACES,
        labelRes = R.string.nav_spaces,
        selectedIcon = Icons.Rounded.Splitscreen,
        unselectedIcon = Icons.Outlined.Splitscreen,
        testTag = "nav_spaces",
    ),
    NavItem(
        destination = AppDestination.APPS,
        labelRes = R.string.nav_apps,
        selectedIcon = Icons.Rounded.Apps,
        unselectedIcon = Icons.Outlined.Apps,
        testTag = "nav_apps",
    ),
    NavItem(
        destination = AppDestination.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
    ),
)

@Composable
private fun UnifyAppShell(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddCustomSheet by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            when (message) {
                is UiMessage.Info -> {
                    snackbarHostState.showSnackbar(
                        message = message.text,
                        duration = SnackbarDuration.Short,
                    )
                }
                is UiMessage.DeletedCustomApp -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Removed ${message.app.name}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreApp(message.app)
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val showBottomBar = !useNavRail &&
            !(uiState.currentDestination == AppDestination.SPACES && !uiState.isChromeVisible)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        PrimaryNavItems.forEach { item ->
                            val selected = uiState.currentDestination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail && !(uiState.currentDestination == AppDestination.SPACES && !uiState.isChromeVisible)) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        PrimaryNavItems.forEach { item ->
                            val selected = uiState.currentDestination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (uiState.currentDestination) {
                        AppDestination.HUB -> HubScreen(
                            uiState = uiState,
                            hasWarmSession = { viewModel.webViewPool.hasWarmSession(it) },
                            onLaunchTogether = { viewModel.launchTogether() },
                            onLaunchSingle = { viewModel.launchSingleApp(it) },
                            onAddToSplit = { viewModel.addAppToSplit(it) },
                            onLaunchPreset = { viewModel.launchPreset(it) },
                            onDeletePreset = { viewModel.deletePreset(it) },
                            onManageApps = { viewModel.navigateTo(AppDestination.APPS) },
                        )

                        AppDestination.SPACES -> SpacesScreen(
                            uiState = uiState,
                            webViewPool = viewModel.webViewPool,
                            isEffectiveDesktopMode = { viewModel.isEffectiveDesktopMode(it) },
                            onSelectAppChip = { viewModel.selectActiveAppChip(it) },
                            onLayoutModeChange = { viewModel.setLayoutMode(it) },
                            onSplitRatioChange = { viewModel.setSplitRatio(it) },
                            onSplitRatioPersist = { viewModel.persistSplitRatio() },
                            onSwapPanes = { viewModel.swapPanes() },
                            onReplacePaneApp = { index, appId -> viewModel.replacePaneApp(index, appId) },
                            onFocusPane = { viewModel.focusPane(it) },
                            onToggleDesktopMode = { viewModel.togglePaneDesktopMode(it) },
                            onToggleChrome = { viewModel.toggleChromeVisible() },
                            onShowChrome = { viewModel.showChrome() },
                            onOpenSavePreset = { showSavePresetDialog = true },
                            onOpenExternal = { viewModel.openUrlExternally(it) },
                            onNavigateToApps = { viewModel.navigateTo(AppDestination.APPS) },
                            onNavigateBackToHub = { viewModel.navigateTo(AppDestination.HUB) },
                        )

                        AppDestination.APPS -> AppsDirectoryScreen(
                            uiState = uiState,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onCategorySelect = { viewModel.setCategory(it) },
                            onToggleApp = { viewModel.toggleAppSelection(it) },
                            onMoveSelected = { id, dir -> viewModel.moveSelectedApp(id, dir) },
                            onDeleteCustomApp = { viewModel.deleteCustomApp(it) },
                            onOpenAddCustomSheet = { showAddCustomSheet = true },
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            activeSessionCount = viewModel.webViewPool.activeSessionCount(),
                            onThemeModeChange = { viewModel.setThemeMode(it) },
                            onDefaultLayoutChange = { viewModel.setDefaultLayoutMode(it) },
                            onGlobalDesktopChange = { viewModel.setGlobalDesktopMode(it) },
                            onKeepAliveChange = { viewModel.setKeepSessionsAlive(it) },
                            onOpenExternalChange = { viewModel.setOpenExternalLinks(it) },
                            onClearCookies = { viewModel.clearAllBrowserData() },
                            onResetDefaults = { viewModel.resetAllDefaults() },
                        )
                    }
                }
            }
        }
    }

    if (showAddCustomSheet) {
        AddCustomAppSheet(
            onDismiss = { showAddCustomSheet = false },
            onAddApp = { name, url, category, colorHex, description, onComplete ->
                viewModel.addCustomApp(name, url, category, colorHex, description, onComplete)
            },
        )
    }

    if (showSavePresetDialog) {
        SavePresetDialog(
            activeApps = uiState.activePaneApps(),
            onDismiss = { showSavePresetDialog = false },
            onSave = { name, onComplete ->
                viewModel.saveCurrentAsPreset(name, onComplete)
            },
        )
    }
}
