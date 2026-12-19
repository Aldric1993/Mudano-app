package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesRepository
import com.example.data.local.UnifyDatabase
import com.example.data.local.UserPreferences
import com.example.data.model.AppDestination
import com.example.data.model.LayoutMode
import com.example.data.model.SocialAppEntity
import com.example.data.model.SocialCategory
import com.example.data.model.WorkspacePresetEntity
import com.example.data.repository.UnifyRepository
import com.example.ui.theme.AppThemeMode
import com.example.ui.webview.WebPaneMeta
import com.example.ui.webview.WebViewPool
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiMessage {
    data class Info(val text: String) : UiMessage
    data class DeletedCustomApp(val app: SocialAppEntity) : UiMessage
}

data class UnifyUiState(
    val allApps: List<SocialAppEntity> = emptyList(),
    val selectedApps: List<SocialAppEntity> = emptyList(),
    val presets: List<WorkspacePresetEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val currentDestination: AppDestination = AppDestination.HUB,
    val layoutMode: LayoutMode = LayoutMode.SPLIT_VERTICAL,
    val activePaneIds: List<String> = emptyList(),
    val focusedPaneIndex: Int = 0,
    val splitRatio: Float = 0.5f,
    val isChromeVisible: Boolean = true,
    val searchQuery: String = "",
    val selectedCategory: SocialCategory = SocialCategory.ALL,
    val paneStates: Map<String, WebPaneMeta> = emptyMap(),
    val isLoaded: Boolean = false,
) {
    fun appById(id: String): SocialAppEntity? = allApps.firstOrNull { it.id == id }

    fun activePaneApps(): List<SocialAppEntity> {
        val maxPanes = layoutMode.maxPanes
        val resolved = activePaneIds.mapNotNull { id -> selectedApps.firstOrNull { it.id == id } }
        val fallback = if (resolved.isEmpty()) selectedApps else resolved + selectedApps.filter { s -> resolved.none { it.id == s.id } }
        return fallback.take(maxPanes)
    }

    fun filteredDirectoryApps(): List<SocialAppEntity> {
        return allApps.filter { app ->
            val matchesCategory = when (selectedCategory) {
                SocialCategory.ALL -> true
                SocialCategory.CUSTOM -> app.isCustom || app.categoryEnum() == SocialCategory.CUSTOM
                else -> app.categoryEnum() == selectedCategory
            }
            val query = searchQuery.trim().lowercase()
            val matchesQuery = query.isEmpty() ||
                app.name.lowercase().contains(query) ||
                app.description.lowercase().contains(query) ||
                app.url.lowercase().contains(query)
            matchesCategory && matchesQuery
        }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = UnifyRepository(
        dao = UnifyDatabase.getInstance(application).unifyDao(),
        prefs = PreferencesRepository(application),
    )

    val webViewPool = WebViewPool()

    private val localNavState = MutableStateFlow(LocalNavState())
    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMessage> = _messages.asSharedFlow()

    private var didApplyInitialPrefs = false

    val uiState: StateFlow<UnifyUiState> = combine(
        repository.allApps,
        repository.presets,
        repository.userPreferences,
        localNavState,
        webViewPool.paneStates,
    ) { apps, presets, prefs, local, paneStates ->
        webViewPool.openExternalLinksAutomatically = prefs.openExternalLinks

        if (!didApplyInitialPrefs && apps.isNotEmpty()) {
            didApplyInitialPrefs = true
            localNavState.update {
                it.copy(
                    layoutMode = prefs.defaultLayoutMode,
                    activePaneIds = prefs.activePaneIds,
                    splitRatio = prefs.splitRatio,
                )
            }
        }

        val selected = apps.filter { it.isSelected }
        val chosenPaneIds = local.activePaneIds.ifEmpty { prefs.activePaneIds }
            .filter { id -> selected.any { it.id == id } }
            .ifEmpty { selected.take(4).map { it.id } }

        UnifyUiState(
            allApps = apps,
            selectedApps = selected,
            presets = presets,
            preferences = prefs,
            currentDestination = local.destination,
            layoutMode = local.layoutMode,
            activePaneIds = chosenPaneIds,
            focusedPaneIndex = local.focusedPaneIndex.coerceIn(0, (chosenPaneIds.size - 1).coerceAtLeast(0)),
            splitRatio = local.splitRatio,
            isChromeVisible = local.isChromeVisible,
            searchQuery = local.searchQuery,
            selectedCategory = local.selectedCategory,
            paneStates = paneStates,
            isLoaded = apps.isNotEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UnifyUiState(),
    )

    init {
        webViewPool.onExternalLinkBlocked = { host ->
            _messages.tryEmit(UiMessage.Info("Could not open external link ($host)"))
        }
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    override fun onCleared() {
        webViewPool.destroyAll()
        super.onCleared()
    }

    fun navigateTo(destination: AppDestination) {
        localNavState.update {
            it.copy(
                destination = destination,
                isChromeVisible = true,
            )
        }
    }

    fun setSearchQuery(query: String) {
        localNavState.update { it.copy(searchQuery = query) }
    }

    fun setCategory(category: SocialCategory) {
        localNavState.update { it.copy(selectedCategory = category) }
    }

    fun setLayoutMode(mode: LayoutMode) {
        val currentState = uiState.value
        val expandedPanes = currentState.activePaneIds.toMutableList()
        if (mode.maxPanes > expandedPanes.size) {
            currentState.selectedApps.forEach { app ->
                if (app.id !in expandedPanes && expandedPanes.size < mode.maxPanes) {
                    expandedPanes.add(app.id)
                }
            }
        }
        localNavState.update {
            it.copy(
                layoutMode = mode,
                activePaneIds = expandedPanes,
            )
        }
        viewModelScope.launch {
            repository.setActivePaneIds(expandedPanes)
        }
    }

    fun setSplitRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.25f, 0.75f)
        localNavState.update { it.copy(splitRatio = clamped) }
    }

    fun persistSplitRatio() {
        val ratio = localNavState.value.splitRatio
        viewModelScope.launch {
            repository.setSplitRatio(ratio)
        }
    }

    fun toggleChromeVisible() {
        localNavState.update { it.copy(isChromeVisible = !it.isChromeVisible) }
    }

    fun showChrome() {
        localNavState.update { it.copy(isChromeVisible = true) }
    }

    fun toggleAppSelection(app: SocialAppEntity) {
        viewModelScope.launch {
            val newSelected = !app.isSelected
            repository.setAppSelected(app.id, newSelected)
            if (!newSelected && !uiState.value.preferences.keepSessionsAlive) {
                webViewPool.evict(app.id)
            }
            if (!newSelected) {
                val updatedPanes = uiState.value.activePaneIds.filterNot { it == app.id }
                localNavState.update { it.copy(activePaneIds = updatedPanes) }
                repository.setActivePaneIds(updatedPanes)
            } else {
                _messages.tryEmit(UiMessage.Info("Added ${app.name} to your deck"))
            }
        }
    }

    fun moveSelectedApp(appId: String, direction: Int) {
        viewModelScope.launch {
            val current = uiState.value.allApps
            val selected = current.filter { it.isSelected }.toMutableList()
            val unselected = current.filter { !it.isSelected }
            val index = selected.indexOfFirst { it.id == appId }
            val targetIndex = index + direction
            if (index == -1 || targetIndex !in selected.indices) return@launch
            val item = selected.removeAt(index)
            selected.add(targetIndex, item)
            repository.updateAppOrder(selected + unselected)
        }
    }

    fun launchSingleApp(appId: String) {
        val current = uiState.value.activePaneIds.toMutableList()
        current.remove(appId)
        current.add(0, appId)
        localNavState.update {
            it.copy(
                destination = AppDestination.SPACES,
                layoutMode = LayoutMode.SINGLE,
                activePaneIds = current,
                focusedPaneIndex = 0,
                isChromeVisible = true,
            )
        }
        viewModelScope.launch {
            repository.setActivePaneIds(current)
        }
    }

    fun launchTogether(preferredLayout: LayoutMode? = null) {
        val selected = uiState.value.selectedApps
        if (selected.isEmpty()) {
            navigateTo(AppDestination.APPS)
            _messages.tryEmit(UiMessage.Info("Select at least one app first"))
            return
        }
        val targetLayout = preferredLayout ?: when {
            selected.size == 1 -> LayoutMode.SINGLE
            uiState.value.layoutMode == LayoutMode.SINGLE -> LayoutMode.SPLIT_VERTICAL
            else -> uiState.value.layoutMode
        }
        val current = uiState.value.activePaneIds.toMutableList()
        selected.forEach { app ->
            if (app.id !in current) current.add(app.id)
        }
        localNavState.update {
            it.copy(
                destination = AppDestination.SPACES,
                layoutMode = targetLayout,
                activePaneIds = current,
                isChromeVisible = true,
            )
        }
        viewModelScope.launch {
            repository.setActivePaneIds(current)
        }
    }

    fun addAppToSplit(appId: String) {
        val current = uiState.value.activePaneIds.toMutableList()
        if (current.contains(appId)) {
            current.remove(appId)
        }
        if (current.isEmpty()) {
            current.add(appId)
        } else if (current.size == 1) {
            current.add(appId)
        } else {
            current[1] = appId
        }
        val newLayout = if (current.size >= 2) {
            if (uiState.value.layoutMode == LayoutMode.SINGLE) LayoutMode.SPLIT_VERTICAL else uiState.value.layoutMode
        } else {
            LayoutMode.SINGLE
        }
        localNavState.update {
            it.copy(
                destination = AppDestination.SPACES,
                layoutMode = newLayout,
                activePaneIds = current,
                isChromeVisible = true,
            )
        }
        viewModelScope.launch {
            repository.setActivePaneIds(current)
        }
    }

    fun launchPreset(preset: WorkspacePresetEntity) {
        val allIds = uiState.value.allApps.map { it.id }.toSet()
        val validIds = preset.appIds().filter { it in allIds }
        if (validIds.isEmpty()) {
            _messages.tryEmit(UiMessage.Info("Apps for this preset are no longer available"))
            return
        }
        viewModelScope.launch {
            // Ensure preset apps are selected in the deck
            validIds.forEach { id ->
                repository.setAppSelected(id, true)
            }
            val layout = if (validIds.size == 1) LayoutMode.SINGLE else preset.layoutModeEnum()
            localNavState.update {
                it.copy(
                    destination = AppDestination.SPACES,
                    layoutMode = layout,
                    activePaneIds = validIds,
                    isChromeVisible = true,
                )
            }
            repository.setActivePaneIds(validIds)
        }
    }

    fun swapPanes(firstIndex: Int = 0, secondIndex: Int = 1) {
        val panes = uiState.value.activePaneIds.toMutableList()
        if (firstIndex !in panes.indices || secondIndex !in panes.indices) return
        val temp = panes[firstIndex]
        panes[firstIndex] = panes[secondIndex]
        panes[secondIndex] = temp
        localNavState.update { it.copy(activePaneIds = panes) }
        viewModelScope.launch {
            repository.setActivePaneIds(panes)
        }
    }

    fun replacePaneApp(paneIndex: Int, newAppId: String) {
        val panes = uiState.value.activePaneIds.toMutableList()
        val existingIdx = panes.indexOf(newAppId)
        if (existingIdx != -1 && paneIndex in panes.indices && existingIdx != paneIndex) {
            // Swap positions so no duplicate pane appears
            val temp = panes[paneIndex]
            panes[paneIndex] = newAppId
            panes[existingIdx] = temp
        } else if (paneIndex in panes.indices) {
            panes[paneIndex] = newAppId
        } else {
            panes.add(newAppId)
        }
        localNavState.update { it.copy(activePaneIds = panes, focusedPaneIndex = paneIndex) }
        viewModelScope.launch {
            repository.setActivePaneIds(panes)
        }
    }

    fun focusPane(appId: String) {
        val panes = uiState.value.activePaneIds.toMutableList()
        panes.remove(appId)
        panes.add(0, appId)
        localNavState.update {
            it.copy(
                layoutMode = LayoutMode.SINGLE,
                activePaneIds = panes,
                focusedPaneIndex = 0,
            )
        }
        viewModelScope.launch { repository.setActivePaneIds(panes) }
    }

    fun selectActiveAppChip(appId: String) {
        val state = uiState.value
        if (state.layoutMode == LayoutMode.SINGLE) {
            launchSingleApp(appId)
        } else {
            val active = state.activePaneApps().map { it.id }
            if (appId in active) {
                // Already visible — focus its index
                val idx = active.indexOf(appId)
                localNavState.update { it.copy(focusedPaneIndex = idx) }
            } else {
                replacePaneApp(state.focusedPaneIndex, appId)
            }
        }
    }

    fun togglePaneDesktopMode(app: SocialAppEntity) {
        val effectiveNext = !isEffectiveDesktopMode(app)
        viewModelScope.launch {
            repository.setAppPreferDesktop(app.id, effectiveNext)
            webViewPool.setDesktopMode(app.id, effectiveNext)
        }
    }

    fun isEffectiveDesktopMode(app: SocialAppEntity): Boolean {
        return app.preferDesktop || uiState.value.preferences.globalDesktopMode
    }

    fun addCustomApp(
        name: String,
        url: String,
        category: SocialCategory,
        accentColorHex: Long,
        description: String,
        onComplete: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.addCustomApp(name, url, category, accentColorHex, description)
            result.fold(
                onSuccess = { app ->
                    _messages.tryEmit(UiMessage.Info("Added ${app.name} to your deck"))
                    onComplete(null)
                },
                onFailure = { error ->
                    onComplete(error.message ?: "Invalid input")
                },
            )
        }
    }

    fun deleteCustomApp(app: SocialAppEntity) {
        viewModelScope.launch {
            webViewPool.evict(app.id)
            repository.deleteCustomApp(app.id)
            _messages.tryEmit(UiMessage.DeletedCustomApp(app))
        }
    }

    fun restoreApp(app: SocialAppEntity) {
        viewModelScope.launch {
            repository.restoreApp(app)
        }
    }

    fun saveCurrentAsPreset(name: String, onComplete: (String?) -> Unit) {
        val state = uiState.value
        val activeIds = state.activePaneApps().map { it.id }
        viewModelScope.launch {
            val result = repository.savePreset(name, state.layoutMode, activeIds)
            result.fold(
                onSuccess = { preset ->
                    _messages.tryEmit(UiMessage.Info("Saved preset \"${preset.name}\""))
                    onComplete(null)
                },
                onFailure = { error ->
                    onComplete(error.message ?: "Could not save preset")
                },
            )
        }
    }

    fun deletePreset(id: String) {
        viewModelScope.launch {
            repository.deletePreset(id)
            _messages.tryEmit(UiMessage.Info("Preset deleted"))
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDefaultLayoutMode(mode: LayoutMode) {
        localNavState.update { it.copy(layoutMode = mode) }
        viewModelScope.launch { repository.setDefaultLayoutMode(mode) }
    }

    fun setGlobalDesktopMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGlobalDesktopMode(enabled)
            uiState.value.activePaneApps().forEach { app ->
                webViewPool.setDesktopMode(app.id, enabled || app.preferDesktop)
            }
        }
    }

    fun setKeepSessionsAlive(enabled: Boolean) {
        viewModelScope.launch {
            repository.setKeepSessionsAlive(enabled)
            if (!enabled) {
                webViewPool.evictExcept(uiState.value.activePaneApps().map { it.id }.toSet())
            }
        }
    }

    fun setOpenExternalLinks(enabled: Boolean) {
        webViewPool.openExternalLinksAutomatically = enabled
        viewModelScope.launch { repository.setOpenExternalLinks(enabled) }
    }

    fun clearAllBrowserData() {
        webViewPool.clearAllCookiesAndCache(getApplication())
        _messages.tryEmit(UiMessage.Info("Cookies and cache cleared"))
    }

    fun resetAllDefaults() {
        viewModelScope.launch {
            webViewPool.destroyAll()
            repository.resetDefaults()
            localNavState.update {
                LocalNavState(
                    destination = AppDestination.HUB,
                    layoutMode = LayoutMode.SPLIT_VERTICAL,
                    activePaneIds = listOf("youtube", "instagram"),
                )
            }
            _messages.tryEmit(UiMessage.Info("Deck reset to default apps"))
        }
    }

    fun openUrlExternally(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val opened = WebViewPool.openExternally(getApplication(), uri)
        if (!opened) {
            _messages.tryEmit(UiMessage.Info("No external browser available"))
        }
    }

    private data class LocalNavState(
        val destination: AppDestination = AppDestination.HUB,
        val layoutMode: LayoutMode = LayoutMode.SPLIT_VERTICAL,
        val activePaneIds: List<String> = emptyList(),
        val focusedPaneIndex: Int = 0,
        val splitRatio: Float = 0.5f,
        val isChromeVisible: Boolean = true,
        val searchQuery: String = "",
        val selectedCategory: SocialCategory = SocialCategory.ALL,
    )
}
