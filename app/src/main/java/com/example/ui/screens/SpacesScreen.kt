package com.example.ui.screens

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.WebAsset
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.LayoutMode
import com.example.data.model.SocialAppEntity
import com.example.ui.UnifyUiState
import com.example.ui.components.PaneAppPickerSheet
import com.example.ui.components.PlatformBadge
import com.example.ui.webview.WebPaneMeta
import com.example.ui.webview.WebViewPool

@Composable
fun SpacesScreen(
    uiState: UnifyUiState,
    webViewPool: WebViewPool,
    isEffectiveDesktopMode: (SocialAppEntity) -> Boolean,
    onSelectAppChip: (String) -> Unit,
    onLayoutModeChange: (LayoutMode) -> Unit,
    onSplitRatioChange: (Float) -> Unit,
    onSplitRatioPersist: () -> Unit,
    onSwapPanes: () -> Unit,
    onReplacePaneApp: (Int, String) -> Unit,
    onFocusPane: (String) -> Unit,
    onToggleDesktopMode: (SocialAppEntity) -> Unit,
    onToggleChrome: () -> Unit,
    onShowChrome: () -> Unit,
    onOpenSavePreset: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateBackToHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeApps = uiState.activePaneApps()
    var pickingPaneIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler {
        val focusedApp = activeApps.getOrNull(uiState.focusedPaneIndex) ?: activeApps.firstOrNull()
        val navigatedBackInWeb = focusedApp?.let { webViewPool.goBack(it.id) } ?: false
        if (!navigatedBackInWeb) {
            if (!uiState.isChromeVisible) {
                onShowChrome()
            } else {
                onNavigateBackToHub()
            }
        }
    }

    if (uiState.selectedApps.isEmpty()) {
        SpacesEmptyState(
            onChooseApps = onNavigateToApps,
            modifier = modifier,
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = uiState.isChromeVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                SpacesControlBar(
                    selectedApps = uiState.selectedApps,
                    activePaneIds = activeApps.map { it.id }.toSet(),
                    layoutMode = uiState.layoutMode,
                    canSwap = activeApps.size >= 2,
                    onSelectAppChip = onSelectAppChip,
                    onLayoutModeChange = onLayoutModeChange,
                    onSwapPanes = onSwapPanes,
                    onSavePreset = onOpenSavePreset,
                    onHideChrome = onToggleChrome,
                    onAddMoreApps = onNavigateToApps,
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val density = LocalDensity.current
                val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
                val totalWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                val isNarrowSideBySide = maxWidth < 600.dp

                when {
                    activeApps.size <= 1 || uiState.layoutMode == LayoutMode.SINGLE -> {
                        val app = activeApps.first()
                        key(app.id) {
                            SocialWebPane(
                                app = app,
                                meta = uiState.paneStates[app.id] ?: WebPaneMeta(currentUrl = app.url, pageTitle = app.name),
                                webViewPool = webViewPool,
                                isDesktopMode = isEffectiveDesktopMode(app),
                                showExpandButton = false,
                                isCompact = false,
                                onPickApp = { pickingPaneIndex = 0 },
                                onFocus = { onFocusPane(app.id) },
                                onToggleDesktop = { onToggleDesktopMode(app) },
                                onOpenExternal = onOpenExternal,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    uiState.layoutMode == LayoutMode.SPLIT_VERTICAL -> {
                        val firstApp = activeApps[0]
                        val secondApp = activeApps[1]
                        val dragState = rememberDraggableState { deltaPx ->
                            onSplitRatioChange(uiState.splitRatio + (deltaPx / totalHeightPx))
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(uiState.splitRatio),
                            ) {
                                key(firstApp.id) {
                                    SocialWebPane(
                                        app = firstApp,
                                        meta = uiState.paneStates[firstApp.id] ?: WebPaneMeta(currentUrl = firstApp.url, pageTitle = firstApp.name),
                                        webViewPool = webViewPool,
                                        isDesktopMode = isEffectiveDesktopMode(firstApp),
                                        showExpandButton = true,
                                        isCompact = false,
                                        onPickApp = { pickingPaneIndex = 0 },
                                        onFocus = { onFocusPane(firstApp.id) },
                                        onToggleDesktop = { onToggleDesktopMode(firstApp) },
                                        onOpenExternal = onOpenExternal,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            SplitDividerHandle(
                                isVerticalStack = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .draggable(
                                        orientation = Orientation.Vertical,
                                        state = dragState,
                                        onDragStopped = { onSplitRatioPersist() },
                                    )
                                    .testTag("split_divider_handle"),
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f - uiState.splitRatio),
                            ) {
                                key(secondApp.id) {
                                    SocialWebPane(
                                        app = secondApp,
                                        meta = uiState.paneStates[secondApp.id] ?: WebPaneMeta(currentUrl = secondApp.url, pageTitle = secondApp.name),
                                        webViewPool = webViewPool,
                                        isDesktopMode = isEffectiveDesktopMode(secondApp),
                                        showExpandButton = true,
                                        isCompact = false,
                                        onPickApp = { pickingPaneIndex = 1 },
                                        onFocus = { onFocusPane(secondApp.id) },
                                        onToggleDesktop = { onToggleDesktopMode(secondApp) },
                                        onOpenExternal = onOpenExternal,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }

                    uiState.layoutMode == LayoutMode.SPLIT_HORIZONTAL -> {
                        val firstApp = activeApps[0]
                        val secondApp = activeApps[1]
                        val dragState = rememberDraggableState { deltaPx ->
                            onSplitRatioChange(uiState.splitRatio + (deltaPx / totalWidthPx))
                        }

                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(uiState.splitRatio),
                            ) {
                                key(firstApp.id) {
                                    SocialWebPane(
                                        app = firstApp,
                                        meta = uiState.paneStates[firstApp.id] ?: WebPaneMeta(currentUrl = firstApp.url, pageTitle = firstApp.name),
                                        webViewPool = webViewPool,
                                        isDesktopMode = isEffectiveDesktopMode(firstApp),
                                        showExpandButton = true,
                                        isCompact = isNarrowSideBySide,
                                        onPickApp = { pickingPaneIndex = 0 },
                                        onFocus = { onFocusPane(firstApp.id) },
                                        onToggleDesktop = { onToggleDesktopMode(firstApp) },
                                        onOpenExternal = onOpenExternal,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            SplitDividerHandle(
                                isVerticalStack = false,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .draggable(
                                        orientation = Orientation.Horizontal,
                                        state = dragState,
                                        onDragStopped = { onSplitRatioPersist() },
                                    )
                                    .testTag("split_divider_handle"),
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f - uiState.splitRatio),
                            ) {
                                key(secondApp.id) {
                                    SocialWebPane(
                                        app = secondApp,
                                        meta = uiState.paneStates[secondApp.id] ?: WebPaneMeta(currentUrl = secondApp.url, pageTitle = secondApp.name),
                                        webViewPool = webViewPool,
                                        isDesktopMode = isEffectiveDesktopMode(secondApp),
                                        showExpandButton = true,
                                        isCompact = isNarrowSideBySide,
                                        onPickApp = { pickingPaneIndex = 1 },
                                        onFocus = { onFocusPane(secondApp.id) },
                                        onToggleDesktop = { onToggleDesktopMode(secondApp) },
                                        onOpenExternal = onOpenExternal,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }

                    uiState.layoutMode == LayoutMode.QUAD -> {
                        val topApps = activeApps.take(2)
                        val bottomApps = activeApps.drop(2).take(2)

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                topApps.forEachIndexed { idx, app ->
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        key(app.id) {
                                            SocialWebPane(
                                                app = app,
                                                meta = uiState.paneStates[app.id] ?: WebPaneMeta(currentUrl = app.url, pageTitle = app.name),
                                                webViewPool = webViewPool,
                                                isDesktopMode = isEffectiveDesktopMode(app),
                                                showExpandButton = true,
                                                isCompact = true,
                                                onPickApp = { pickingPaneIndex = idx },
                                                onFocus = { onFocusPane(app.id) },
                                                onToggleDesktop = { onToggleDesktopMode(app) },
                                                onOpenExternal = onOpenExternal,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }

                            if (bottomApps.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    bottomApps.forEachIndexed { idx, app ->
                                        val paneIdx = idx + 2
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            key(app.id) {
                                                SocialWebPane(
                                                    app = app,
                                                    meta = uiState.paneStates[app.id] ?: WebPaneMeta(currentUrl = app.url, pageTitle = app.name),
                                                    webViewPool = webViewPool,
                                                    isDesktopMode = isEffectiveDesktopMode(app),
                                                    showExpandButton = true,
                                                    isCompact = true,
                                                    onPickApp = { pickingPaneIndex = paneIdx },
                                                    onFocus = { onFocusPane(app.id) },
                                                    onToggleDesktop = { onToggleDesktopMode(app) },
                                                    onOpenExternal = onOpenExternal,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                        }
                                    }
                                    if (bottomApps.size == 1) {
                                        AddQuadSlotCard(
                                            onClick = onNavigateToApps,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!uiState.isChromeVisible) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .testTag("show_chrome_pill"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                IconButton(onClick = onShowChrome) {
                    Icon(
                        imageVector = Icons.Outlined.UnfoldMore,
                        contentDescription = stringResource(R.string.cd_show_chrome),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    val paneIdx = pickingPaneIndex
    if (paneIdx != null) {
        PaneAppPickerSheet(
            paneIndex = paneIdx,
            currentAppId = activeApps.getOrNull(paneIdx)?.id,
            selectedApps = uiState.selectedApps,
            onDismiss = { pickingPaneIndex = null },
            onPick = { appId -> onReplacePaneApp(paneIdx, appId) },
        )
    }
}

@Composable
private fun SpacesControlBar(
    selectedApps: List<SocialAppEntity>,
    activePaneIds: Set<String>,
    layoutMode: LayoutMode,
    canSwap: Boolean,
    onSelectAppChip: (String) -> Unit,
    onLayoutModeChange: (LayoutMode) -> Unit,
    onSwapPanes: () -> Unit,
    onSavePreset: () -> Unit,
    onHideChrome: () -> Unit,
    onAddMoreApps: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(selectedApps, key = { "chip_${it.id}" }) { app ->
                    val isActive = app.id in activePaneIds
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectAppChip(app.id) }
                            .testTag("space_chip_${app.id}"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.Transparent
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PlatformBadge(
                                badgeLabel = app.badgeLabel,
                                accentColorHex = app.accentColorHex,
                                size = 20.dp,
                            )
                            Text(
                                text = app.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
                item {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onAddMoreApps)
                            .testTag("space_add_app_chip"),
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LayoutToggleButton(
                        icon = Icons.Rounded.WebAsset,
                        contentDescription = "Single view",
                        selected = layoutMode == LayoutMode.SINGLE,
                        onClick = { onLayoutModeChange(LayoutMode.SINGLE) },
                        testTag = "layout_single_button",
                    )
                    LayoutToggleButton(
                        icon = Icons.Rounded.Splitscreen,
                        contentDescription = "Stacked split view",
                        selected = layoutMode == LayoutMode.SPLIT_VERTICAL,
                        onClick = { onLayoutModeChange(LayoutMode.SPLIT_VERTICAL) },
                        testTag = "layout_stack_button",
                    )
                    LayoutToggleButton(
                        icon = Icons.Rounded.ViewColumn,
                        contentDescription = "Side by side view",
                        selected = layoutMode == LayoutMode.SPLIT_HORIZONTAL,
                        onClick = { onLayoutModeChange(LayoutMode.SPLIT_HORIZONTAL) },
                        testTag = "layout_side_button",
                    )
                    LayoutToggleButton(
                        icon = Icons.Rounded.GridView,
                        contentDescription = "Quad grid view",
                        selected = layoutMode == LayoutMode.QUAD,
                        onClick = { onLayoutModeChange(LayoutMode.QUAD) },
                        testTag = "layout_quad_button",
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canSwap) {
                        IconButton(
                            onClick = onSwapPanes,
                            modifier = Modifier.testTag("swap_panes_button"),
                        ) {
                            Icon(
                                imageVector = if (layoutMode == LayoutMode.SPLIT_HORIZONTAL) {
                                    Icons.Outlined.SwapHoriz
                                } else {
                                    Icons.Outlined.SwapVert
                                },
                                contentDescription = stringResource(R.string.cd_swap_panes),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onSavePreset,
                        modifier = Modifier.testTag("save_preset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = stringResource(R.string.action_save_preset),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onHideChrome,
                        modifier = Modifier.testTag("hide_chrome_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UnfoldLess,
                            contentDescription = stringResource(R.string.cd_hide_chrome),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutToggleButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun SplitDividerHandle(
    isVerticalStack: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .then(
                if (isVerticalStack) Modifier.height(18.dp) else Modifier.width(18.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.outline)
                .then(
                    if (isVerticalStack) Modifier.size(width = 48.dp, height = 4.dp)
                    else Modifier.size(width = 4.dp, height = 48.dp),
                ),
        )
    }
}

@Composable
private fun SocialWebPane(
    app: SocialAppEntity,
    meta: WebPaneMeta,
    webViewPool: WebViewPool,
    isDesktopMode: Boolean,
    showExpandButton: Boolean,
    isCompact: Boolean,
    onPickApp: () -> Unit,
    onFocus: () -> Unit,
    onToggleDesktop: () -> Unit,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    DisposableEffect(app.id) {
        onDispose {
            // Detach cleanly so WebView stays alive in pool without "already has a parent" crashes
            webViewPool.detachById(app.id)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact pane chrome bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(start = 8.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onPickApp)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlatformBadge(
                        badgeLabel = app.badgeLabel,
                        accentColorHex = app.accentColorHex,
                        size = 24.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = app.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (meta.isSecure && !isCompact) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Secure connection",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        if (!isCompact) {
                            Text(
                                text = meta.pageTitle.ifBlank { app.url },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!isCompact) {
                    IconButton(
                        onClick = { webViewPool.goBack(app.id) },
                        enabled = meta.canGoBack,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { webViewPool.reload(app.id, app.url) }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More options for ${app.name}",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (isCompact) {
                            DropdownMenuItem(
                                text = { Text("Back") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) },
                                enabled = meta.canGoBack,
                                onClick = {
                                    menuExpanded = false
                                    webViewPool.goBack(app.id)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Reload") },
                                leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                                onClick = {
                                    menuExpanded = false
                                    webViewPool.reload(app.id, app.url)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Forward") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, null) },
                            enabled = meta.canGoForward,
                            onClick = {
                                menuExpanded = false
                                webViewPool.goForward(app.id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Home feed") },
                            leadingIcon = { Icon(Icons.Outlined.Home, null) },
                            onClick = {
                                menuExpanded = false
                                webViewPool.goHome(app)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (isDesktopMode) "Mobile site" else "Desktop site") },
                            leadingIcon = { Icon(Icons.Outlined.DesktopWindows, null) },
                            onClick = {
                                menuExpanded = false
                                onToggleDesktop()
                            },
                        )
                        if (showExpandButton) {
                            DropdownMenuItem(
                                text = { Text("Focus fullscreen") },
                                leadingIcon = { Icon(Icons.Outlined.Fullscreen, null) },
                                onClick = {
                                    menuExpanded = false
                                    onFocus()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Switch app") },
                            leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null) },
                            onClick = {
                                menuExpanded = false
                                onPickApp()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_open_external)) },
                            leadingIcon = { Icon(Icons.Outlined.OpenInBrowser, null) },
                            onClick = {
                                menuExpanded = false
                                onOpenExternal(meta.currentUrl.ifBlank { app.url })
                            },
                        )
                    }
                }
            }

            if (meta.isLoading) {
                LinearProgressIndicator(
                    progress = { (meta.progress / 100f).coerceIn(0.08f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = Color(app.accentColorHex).takeIf { app.accentColorHex != 0xFF111827L }
                        ?: MaterialTheme.colorScheme.primary,
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { context ->
                        webViewPool.getOrCreate(context, app, isDesktopMode)
                    },
                    update = { _: WebView ->
                        // Intentionally left lightweight to avoid disrupting scrolling or forms
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (meta.hasError) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Couldn't load ${app.name}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = meta.errorMessage ?: "Check your internet connection and try again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { webViewPool.reload(app.id, app.url) }) {
                                    Text(stringResource(R.string.action_retry))
                                }
                                OutlinedButton(onClick = { onOpenExternal(app.url) }) {
                                    Text("Browser")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddQuadSlotCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Add 4th app",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpacesEmptyState(
    onChooseApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_deck),
            contentDescription = "No social apps selected yet",
            modifier = Modifier
                .height(170.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)),
            contentScale = ContentScale.Fit,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_deck_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_deck_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onChooseApps,
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(stringResource(R.string.empty_deck_cta))
        }
    }
}
