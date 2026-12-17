package com.fbarcellos.foxlauncher.ui.home

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fbarcellos.foxlauncher.data.AppRepository
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.UpdateChecker
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class LauncherUiState(
    val installedApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val visibleDrawerApps: List<AppInfo> = emptyList(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val dockApps: List<AppInfo> = emptyList(),
    val homeApps: List<AppInfo> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    val layout: HomeLayoutState = HomeLayoutState(),
    val updateState: UpdateCheckResult = UpdateCheckResult.Idle,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val iconCache = IconMemoryCache(application)
    private val repository = AppRepository(application, iconCache)
    private val preferences = LauncherPreferences(application)

    private val installedAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    private val updateStateFlow = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)

    val uiState: StateFlow<LauncherUiState> = combine(
        installedAppsFlow,
        preferences.settingsFlow,
        preferences.layoutFlow,
        updateStateFlow,
    ) { apps, settings, layout, updateState ->
        val appsByKey = apps.associateBy { it.componentKey }
        val hiddenKeys = layout.hiddenKeys

        val visibleDrawer = apps.filterNot { hiddenKeys.contains(it.componentKey) }
        val hiddenList = apps.filter { hiddenKeys.contains(it.componentKey) }
        val dockApps = layout.dockKeys.mapNotNull { appsByKey[it] }
        val homeApps = layout.homeAppKeys.mapNotNull { appsByKey[it] }

        LauncherUiState(
            installedApps = apps,
            appsByKey = appsByKey,
            visibleDrawerApps = visibleDrawer,
            hiddenApps = hiddenList,
            dockApps = dockApps,
            homeApps = homeApps,
            settings = settings,
            layout = layout,
            updateState = updateState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherUiState(),
    )

    init {
        refreshInstalledApps()
        observePackageUpdates()
        scheduleAutoUpdateCheck()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = repository.loadInstalledApps()
            installedAppsFlow.value = apps

            val layout = preferences.layoutFlow.first()
            if (!layout.initialized && apps.isNotEmpty()) {
                val suggestedDock = repository.suggestDefaultDock(apps)
                preferences.initializeDefaultDock(suggestedDock)
            }
        }
    }

    private fun observePackageUpdates() {
        viewModelScope.launch {
            repository.observePackageChanges().collect {
                installedAppsFlow.value = repository.loadInstalledApps()
            }
        }
    }

    private fun scheduleAutoUpdateCheck() {
        viewModelScope.launch {
            val settings = preferences.settingsFlow.first()
            if (!settings.autoCheckUpdates) return@launch

            val lastCheck = preferences.lastUpdateCheckFlow.first()
            val now = System.currentTimeMillis()
            if (now - lastCheck >= UPDATE_CHECK_INTERVAL_MS) {
                checkForUpdates(silent = true)
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                updateStateFlow.value = UpdateCheckResult.Checking
            }
            val result = UpdateChecker.checkLatestRelease()
            if (result !is UpdateCheckResult.Error || !silent) {
                updateStateFlow.value = result
            }
            if (result is UpdateCheckResult.Available || result is UpdateCheckResult.UpToDate) {
                preferences.setLastUpdateCheck(System.currentTimeMillis())
            }
        }
    }

    fun setDrawerMode(mode: DrawerMode) {
        viewModelScope.launch { preferences.setDrawerMode(mode) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setColorSource(source: ColorSource) {
        viewModelScope.launch { preferences.setColorSource(source) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { preferences.setGridColumns(columns) }
    }

    fun setDrawerRows(rows: Int) {
        viewModelScope.launch { preferences.setDrawerRows(rows) }
    }

    fun setShowClock(show: Boolean) {
        viewModelScope.launch { preferences.setShowClock(show) }
    }

    fun setEnableBlur(enable: Boolean) {
        viewModelScope.launch { preferences.setEnableBlur(enable) }
    }

    fun setShowAppLabelsOnHome(show: Boolean) {
        viewModelScope.launch { preferences.setShowAppLabelsOnHome(show) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoCheckUpdates(enabled) }
    }

    fun toggleAppOnHome(app: AppInfo) {
        viewModelScope.launch {
            val current = uiState.value.layout.homeAppKeys
            if (current.contains(app.componentKey)) {
                preferences.removeAppFromHome(app.componentKey)
            } else {
                preferences.addAppToHome(app.componentKey)
            }
        }
    }

    fun moveHomeApp(app: AppInfo, delta: Int) {
        viewModelScope.launch { preferences.moveHomeApp(app.componentKey, delta) }
    }

    fun toggleAppInDock(app: AppInfo) {
        viewModelScope.launch { preferences.toggleAppInDock(app.componentKey) }
    }

    fun setAppHidden(app: AppInfo, hidden: Boolean) {
        viewModelScope.launch { preferences.setAppHidden(app.componentKey, hidden) }
    }

    fun createFolder(name: String, initialApp: AppInfo? = null) {
        viewModelScope.launch {
            val initialList = if (initialApp != null) listOf(initialApp.componentKey) else emptyList()
            preferences.createFolder(name = name, initialAppKeys = initialList)
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        viewModelScope.launch { preferences.renameFolder(folderId, newName) }
    }

    fun addAppToFolder(folderId: String, app: AppInfo) {
        viewModelScope.launch { preferences.addAppToFolder(folderId, app.componentKey) }
    }

    fun removeAppFromFolder(folderId: String, app: AppInfo) {
        viewModelScope.launch { preferences.removeAppFromFolder(folderId, app.componentKey) }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch { preferences.deleteFolder(folderId) }
    }

    fun addWidget(appWidgetId: Int, initialHeightDp: Int) {
        viewModelScope.launch { preferences.addWidget(appWidgetId, initialHeightDp) }
    }

    fun adjustWidgetHeight(appWidgetId: Int, deltaDp: Int) {
        viewModelScope.launch {
            val current = uiState.value.layout.widgets
                .firstOrNull { it.appWidgetId == appWidgetId }
                ?.heightDp ?: 180
            preferences.updateWidgetHeight(appWidgetId, current + deltaDp)
        }
    }

    fun removeWidget(appWidgetId: Int) {
        viewModelScope.launch { preferences.removeWidget(appWidgetId) }
    }

    fun onTrimMemory(level: Int) {
        iconCache.onTrimMemory(level)
    }

    override fun onCleared() {
        super.onCleared()
        iconCache.clear()
    }

    companion object {
        private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
