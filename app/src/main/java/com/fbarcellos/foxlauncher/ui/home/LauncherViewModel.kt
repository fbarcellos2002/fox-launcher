package com.fbarcellos.foxlauncher.ui.home

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fbarcellos.foxlauncher.data.AppRepository
import com.fbarcellos.foxlauncher.data.AppShortcutsHelper
import com.fbarcellos.foxlauncher.data.BackupImportSummary
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.IconPackInfo
import com.fbarcellos.foxlauncher.data.IconPackManager
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.UpdateChecker
import com.fbarcellos.foxlauncher.data.UpdateDownloader
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.HomeSwipeDownAction
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.TaskList
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.data.model.UpdateDownloadState
import com.fbarcellos.foxlauncher.service.FoxNotificationListenerService
import com.fbarcellos.foxlauncher.ui.drawer.DrawerEntry
import com.fbarcellos.foxlauncher.widget.FoxWidgetMirror
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

private fun firstBucketLetter(label: String): Char {
    val normalized = Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
        .replace(DIACRITICS_REGEX, "")
    val ch = normalized.firstOrNull()?.uppercaseChar() ?: '#'
    return if (ch in 'A'..'Z') ch else '#'
}

@Immutable
data class LauncherUiState(
    val installedApps: List<AppInfo> = emptyList(),
    val appsByKey: Map<String, AppInfo> = emptyMap(),
    val visibleDrawerApps: List<AppInfo> = emptyList(),
    val drawerEntries: List<DrawerEntry> = emptyList(),
    val drawerLetterIndexMap: Map<Char, Int> = emptyMap(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val dockApps: List<AppInfo> = emptyList(),
    val recentApps: List<AppInfo> = emptyList(),
    val homeFolders: List<PlacedFolder> = emptyList(),
    val hasWidgets: Boolean = false,
    val settings: LauncherSettings = LauncherSettings(),
    val layout: HomeLayoutState = HomeLayoutState(),
    val badgeCounts: Map<String, Int> = emptyMap(),
    val installedIconPacks: List<IconPackInfo> = emptyList(),
    val iconPackVersion: Int = 0,
    val updateState: UpdateCheckResult = UpdateCheckResult.Idle,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val iconPackManager = IconPackManager(application)
    val iconCache = IconMemoryCache(application, iconPackManager)
    val shortcutsHelper = AppShortcutsHelper(application)

    private val repository = AppRepository(application, iconCache)
    private val preferences = LauncherPreferences(application)

    private val installedAppsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    private val installedIconPacksFlow = MutableStateFlow<List<IconPackInfo>>(emptyList())
    private val iconPackVersionFlow = MutableStateFlow(0)
    private val updateStateFlow = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    private val updateDownloadStateFlow = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    private var downloadJob: Job? = null

    private val ptBrCollator: Collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply {
        strength = Collator.PRIMARY
    }

    private data class DrawerInputs(
        val hiddenKeys: Set<String>,
        val drawerFolders: List<com.fbarcellos.foxlauncher.data.model.DrawerFolder>,
        val drawerCustomOrder: List<String>,
        val customAppLabels: Map<String, String>,
    )

    private data class DrawerProjection(
        val apps: List<AppInfo>,
        val appsByKey: Map<String, AppInfo>,
        val visibleApps: List<AppInfo>,
        val hiddenApps: List<AppInfo>,
        val drawerEntries: List<DrawerEntry>,
        val drawerLetterIndexMap: Map<Char, Int>,
    )

    // Só recalcula a projeção da gaveta quando apps, pastas da gaveta, ocultos ou ordenação mudam —
    // evitando reordenar apps ao digitar notas, marcar tarefas, mover widgets ou receber badges.
    private val drawerProjectionFlow = combine(
        installedAppsFlow,
        preferences.settingsFlow.map { it.drawerSortMode }.distinctUntilChanged(),
        preferences.layoutFlow.map {
            DrawerInputs(it.hiddenKeys, it.drawerFolders, it.drawerCustomOrder, it.customAppLabels)
        }.distinctUntilChanged(),
    ) { rawApps, sortMode, inputs ->
        val apps = if (inputs.customAppLabels.isEmpty()) {
            rawApps
        } else {
            rawApps.map { app ->
                val custom = inputs.customAppLabels[app.componentKey]
                if (!custom.isNullOrBlank()) app.copy(label = custom, originalLabel = app.originalLabel) else app
            }.sortedWith { a, b -> ptBrCollator.compare(a.label, b.label) }
        }
        val appsByKey = apps.associateBy { it.componentKey }
        val visibleApps = apps.filterNot { inputs.hiddenKeys.contains(it.componentKey) }
        val hiddenList = apps.filter { inputs.hiddenKeys.contains(it.componentKey) }
        val drawerEntries = buildDrawerEntries(
            visibleApps = visibleApps,
            appsByKey = appsByKey,
            drawerFolders = inputs.drawerFolders,
            drawerCustomOrder = inputs.drawerCustomOrder,
            hiddenKeys = inputs.hiddenKeys,
            sortMode = sortMode,
        )
        val letterMap = LinkedHashMap<Char, Int>(27)
        drawerEntries.forEachIndexed { index, entry ->
            if (entry is DrawerEntry.AppEntry) {
                val bucket = firstBucketLetter(entry.app.label)
                if (!letterMap.containsKey(bucket)) {
                    letterMap[bucket] = index
                }
            }
        }
        DrawerProjection(apps, appsByKey, visibleApps, hiddenList, drawerEntries, letterMap)
    }

    private data class CoreBundle(
        val projection: DrawerProjection,
        val settings: LauncherSettings,
        val layout: HomeLayoutState,
        val badges: Map<String, Int>,
        val updateState: UpdateCheckResult,
    )

    private val coreBundleFlow = combine(
        drawerProjectionFlow,
        preferences.settingsFlow,
        preferences.layoutFlow,
        FoxNotificationListenerService.badgeCounts,
        updateStateFlow,
    ) { projection, settings, layout, badges, updateState ->
        CoreBundle(projection, settings, layout, badges, updateState)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        coreBundleFlow,
        installedIconPacksFlow,
        iconPackVersionFlow,
        updateDownloadStateFlow,
    ) { core, iconPacks, packVersion, downloadState ->
        val projection = core.projection
        val layout = core.layout
        val dockApps = layout.dockKeys.mapNotNull { projection.appsByKey[it] }
        val recentApps = layout.recentAppKeys
            .filterNot { layout.hiddenKeys.contains(it) }
            .mapNotNull { projection.appsByKey[it] }
        val homeFolders = layout.homeItems.filterIsInstance<PlacedFolder>()
        val hasWidgets = layout.homeItems.any { it is PlacedWidgetStack }

        LauncherUiState(
            installedApps = projection.apps,
            appsByKey = projection.appsByKey,
            visibleDrawerApps = projection.visibleApps,
            drawerEntries = projection.drawerEntries,
            drawerLetterIndexMap = projection.drawerLetterIndexMap,
            hiddenApps = projection.hiddenApps,
            dockApps = dockApps,
            recentApps = recentApps,
            homeFolders = homeFolders,
            hasWidgets = hasWidgets,
            settings = core.settings,
            layout = layout,
            badgeCounts = core.badges,
            installedIconPacks = iconPacks,
            iconPackVersion = packVersion,
            updateState = core.updateState,
            updateDownloadState = downloadState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LauncherUiState(),
    )

    init {
        refreshInstalledApps()
        observePackageUpdates()
        observeIconPackSelection()
        observeNativeWidgetSync()
        scheduleAutoUpdateCheck()
    }

    private fun observeNativeWidgetSync() {
        viewModelScope.launch {
            combine(
                preferences.settingsFlow.map { it.colorSource }.distinctUntilChanged(),
                preferences.layoutFlow.map { Triple(it.notes, it.taskLists, it.initialized) }.distinctUntilChanged(),
            ) { _, _ -> Unit }
                .conflate()
                .collectLatest {
                    delay(120L)
                    val settings = preferences.settingsFlow.first()
                    val layout = preferences.layoutFlow.first()
                    withContext(Dispatchers.IO) {
                        FoxWidgetMirror.syncAndNotifyWidgets(getApplication(), settings, layout)
                    }
                }
        }
    }

    private fun buildDrawerEntries(
        visibleApps: List<AppInfo>,
        appsByKey: Map<String, AppInfo>,
        drawerFolders: List<com.fbarcellos.foxlauncher.data.model.DrawerFolder>,
        drawerCustomOrder: List<String>,
        hiddenKeys: Set<String>,
        sortMode: DrawerSortMode,
    ): List<DrawerEntry> {
        val folderedKeys = HashSet<String>()
        val folderEntries = drawerFolders.mapNotNull { folder ->
            val resolved = folder.appKeys
                .filterNot { hiddenKeys.contains(it) }
                .mapNotNull { appsByKey[it] }
            resolved.forEach { folderedKeys.add(it.componentKey) }
            DrawerEntry.FolderEntry(folder = folder, apps = resolved)
        }

        val standaloneApps = visibleApps
            .filterNot { folderedKeys.contains(it.componentKey) }
            .map { DrawerEntry.AppEntry(it) }

        return when (sortMode) {
            DrawerSortMode.ALPHABETICAL -> {
                val sortedFolders = folderEntries.sortedWith { a, b ->
                    ptBrCollator.compare(a.sortLabel, b.sortLabel)
                }
                sortedFolders + standaloneApps
            }

            DrawerSortMode.CUSTOM -> {
                val allById = (folderEntries + standaloneApps).associateBy { it.entryId }
                val ordered = ArrayList<DrawerEntry>(allById.size)
                val added = HashSet<String>(allById.size)

                for (id in drawerCustomOrder) {
                    val entry = allById[id]
                    if (entry != null && added.add(id)) {
                        ordered.add(entry)
                    }
                }
                for (entry in folderEntries + standaloneApps) {
                    if (added.add(entry.entryId)) {
                        ordered.add(entry)
                    }
                }
                ordered
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            reloadAppsAndPrune(
                initializeDockIfNeeded = true,
                refreshIconPacks = true,
            )
        }
    }

    private fun observePackageUpdates() {
        viewModelScope.launch {
            var pendingRefreshIconPacks = false
            repository.observePackageChanges()
                .conflate()
                .collectLatest { event ->
                    if (event.refreshIconPacks) pendingRefreshIconPacks = true
                    // Agrupa rajadas de broadcasts (ex.: várias atualizações da Play Store / MIUI Security)
                    delay(500L)
                    val refreshPacks = pendingRefreshIconPacks
                    pendingRefreshIconPacks = false
                    reloadAppsAndPrune(
                        initializeDockIfNeeded = false,
                        refreshIconPacks = refreshPacks,
                    )
                }
        }
    }

    private suspend fun reloadAppsAndPrune(
        initializeDockIfNeeded: Boolean,
        refreshIconPacks: Boolean,
    ) {
        val apps = repository.loadInstalledApps()
        val appsChanged = apps != installedAppsFlow.value
        if (appsChanged) {
            installedAppsFlow.value = apps
        }
        if (refreshIconPacks || installedIconPacksFlow.value.isEmpty()) {
            installedIconPacksFlow.value = iconPackManager.getInstalledIconPacks()
        }
        if (apps.isEmpty()) return

        val layout = preferences.layoutFlow.first()
        if (initializeDockIfNeeded && !layout.initialized) {
            preferences.initializeDefaultDock(repository.suggestDefaultDock(apps))
        } else if (appsChanged) {
            preferences.pruneUninstalledKeys(apps.map { it.componentKey }.toSet())
        }

        if (!appsChanged && !initializeDockIfNeeded) return

        // Pré-aquece ícones da Home, Dock e primeiras telas da Gaveta em background (0ms ao abrir)
        val appsByKey = apps.associateBy { it.componentKey }
        val priorityKeys = LinkedHashSet<String>(96)
        layout.dockKeys.forEach { priorityKeys.add(it) }
        layout.homeItems.forEach { item ->
            when (item) {
                is PlacedApp -> priorityKeys.add(item.componentKey)
                is PlacedFolder -> item.appKeys.take(4).forEach { priorityKeys.add(it) }
                else -> Unit
            }
        }
        val priorityApps = buildList(96) {
            priorityKeys.forEach { key -> appsByKey[key]?.let(::add) }
            apps.take(64).forEach { app ->
                if (priorityKeys.add(app.componentKey)) add(app)
            }
        }
        val packVer = iconPackVersionFlow.value
        viewModelScope.launch { iconCache.prewarm(priorityApps, packVer) }
    }

    private fun observeIconPackSelection() {
        viewModelScope.launch {
            preferences.settingsFlow
                .map { it.iconPackPackage }
                .distinctUntilChanged()
                .collect { packPkg ->
                    val changed = iconPackManager.setActivePack(packPkg.ifBlank { null })
                    if (changed) {
                        iconCache.clear()
                        iconPackVersionFlow.value = iconPackVersionFlow.value + 1
                    }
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
            if (!silent) updateStateFlow.value = UpdateCheckResult.Checking
            val result = UpdateChecker.checkLatestRelease()
            if (result !is UpdateCheckResult.Error || !silent) {
                updateStateFlow.value = result
            }
            if (result is UpdateCheckResult.Available || result is UpdateCheckResult.UpToDate) {
                preferences.setLastUpdateCheck(System.currentTimeMillis())
                val currentDownload = updateDownloadStateFlow.value
                if (downloadJob?.isActive != true && currentDownload !is UpdateDownloadState.ReadyToInstall) {
                    updateDownloadStateFlow.value = UpdateDownloadState.Idle
                }
            }
        }
    }

    fun startUpdateDownload(release: ReleaseInfo, onReadyToInstall: (File) -> Unit) {
        if (downloadJob?.isActive == true) return
        val existingReady = updateDownloadStateFlow.value as? UpdateDownloadState.ReadyToInstall
        if (existingReady != null && existingReady.tagName == release.tagName) {
            val cached = File(existingReady.apkFilePath)
            if (UpdateDownloader.isValidCachedApk(cached)) {
                onReadyToInstall(cached)
                return
            }
        }
        downloadJob = viewModelScope.launch {
            updateDownloadStateFlow.value = UpdateDownloadState.Downloading(0, 0L, release.apkSizeBytes)
            val result = UpdateDownloader.downloadReleaseApk(
                context = getApplication(),
                release = release,
                onProgress = { downloaded, total ->
                    val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    updateDownloadStateFlow.value = UpdateDownloadState.Downloading(pct, downloaded, total)
                },
            )
            result.onSuccess { file ->
                updateDownloadStateFlow.value = UpdateDownloadState.ReadyToInstall(file.absolutePath, release.tagName)
                onReadyToInstall(file)
            }.onFailure { err ->
                updateDownloadStateFlow.value = UpdateDownloadState.Error(
                    err.localizedMessage ?: "Falha ao baixar o APK.",
                )
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        updateDownloadStateFlow.value = UpdateDownloadState.Idle
    }

    // --- Preferências ---

    fun setDrawerMode(mode: DrawerMode) = launch { preferences.setDrawerMode(mode) }
    fun setSearchBarPosition(pos: SearchBarPosition) = launch { preferences.setSearchBarPosition(pos) }
    fun setDrawerSortMode(mode: DrawerSortMode) = launch { preferences.setDrawerSortMode(mode) }
    fun setShowAlphabetIndex(show: Boolean) = launch { preferences.setShowAlphabetIndex(show) }
    fun setThemeMode(mode: ThemeMode) = launch { preferences.setThemeMode(mode) }
    fun setColorSource(source: ColorSource) = launch { preferences.setColorSource(source) }
    fun setIconPackPackage(packPkg: String) = launch { preferences.setIconPackPackage(packPkg) }
    fun setIconScalePercent(percent: Int) = launch { preferences.setIconScalePercent(percent) }
    fun setBadgeStyle(style: BadgeStyle) = launch { preferences.setBadgeStyle(style) }
    fun setGridColumns(columns: Int) = launch { preferences.setGridColumns(columns) }
    fun setHomeRows(rows: Int) = launch { preferences.setHomeRows(rows) }
    fun setDrawerRows(rows: Int) = launch { preferences.setDrawerRows(rows) }
    fun setEnableBlur(enable: Boolean) = launch { preferences.setEnableBlur(enable) }
    fun setShowAppLabelsOnHome(show: Boolean) = launch { preferences.setShowAppLabelsOnHome(show) }
    fun setLeftPageMode(mode: LeftPageMode) = launch { preferences.setLeftPageMode(mode) }
    fun setCompatibilityProfile(profile: CompatibilityProfile) = launch {
        preferences.setCompatibilityProfile(profile)
    }
    fun setLockHomeLayout(locked: Boolean) = launch { preferences.setLockHomeLayout(locked) }
    fun setHomeSwipeDownAction(action: HomeSwipeDownAction) = launch {
        preferences.setHomeSwipeDownAction(action)
    }
    fun setFolderStyle(style: FolderStyle) = launch { preferences.setFolderStyle(style) }
    fun setShowRecentAppsInDrawer(show: Boolean) = launch { preferences.setShowRecentAppsInDrawer(show) }
    fun setLockHiddenApps(locked: Boolean) = launch { preferences.setLockHiddenApps(locked) }
    fun setAutoCheckUpdates(enabled: Boolean) = launch { preferences.setAutoCheckUpdates(enabled) }

    fun recordRecentApp(app: AppInfo) = launch { preferences.recordRecentApp(app.componentKey) }

    fun setCustomAppLabel(componentKey: String, customLabel: String?) = launch {
        preferences.setCustomAppLabel(componentKey, customLabel)
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        preferences.exportBackupJson()
    }

    suspend fun importBackupJson(rawJson: String): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        preferences.importBackupJson(rawJson)
    }

    // --- Bloco de Notas & Tarefas ---

    fun createNote(onCreated: (String) -> Unit) = launch {
        val id = preferences.createNote()
        onCreated(id)
    }

    fun updateNote(id: String, title: String, content: String) = launch {
        preferences.updateNote(id, title, content)
    }

    fun toggleNotePin(id: String) = launch { preferences.toggleNotePin(id) }
    fun deleteNote(id: String) = launch { preferences.deleteNote(id) }
    fun restoreNote(note: QuickNote) = launch { preferences.restoreNote(note) }

    // --- Listas de Tarefas independentes ---

    fun createTaskList(onCreated: (String) -> Unit) = launch {
        val id = preferences.createTaskList()
        onCreated(id)
    }

    fun renameTaskList(listId: String, title: String) = launch {
        preferences.renameTaskList(listId, title)
    }

    fun toggleTaskListPin(listId: String) = launch { preferences.toggleTaskListPin(listId) }
    fun deleteTaskList(listId: String) = launch { preferences.deleteTaskList(listId) }
    fun restoreTaskList(taskList: TaskList) = launch { preferences.restoreTaskList(taskList) }

    fun addTaskToList(listId: String?, text: String, onListResolved: (String) -> Unit = {}) = launch {
        val resolvedId = preferences.addTaskToList(listId, text)
        if (resolvedId != null) onListResolved(resolvedId)
    }

    fun toggleTaskInList(listId: String, taskId: String) = launch {
        preferences.toggleTaskInList(listId, taskId)
    }

    fun deleteTaskInList(listId: String, taskId: String) = launch {
        preferences.deleteTaskInList(listId, taskId)
    }

    fun clearCompletedTasksInList(listId: String) = launch {
        preferences.clearCompletedTasksInList(listId)
    }

    // --- Home Multipágina, Drag-and-Drop e Dock ---

    fun addHomePage() = launch { preferences.addHomePage() }
    fun removeEmptyPage(pageIndex: Int) = launch { preferences.removeEmptyPage(pageIndex) }
    fun setDefaultHomePage(pageIndex: Int) = launch { preferences.setDefaultHomePage(pageIndex) }
    fun swapHomePages(pageA: Int, pageB: Int) = launch { preferences.swapHomePages(pageA, pageB) }

    fun toggleAppOnHome(app: AppInfo, preferredPage: Int) = launch {
        val exists = uiState.value.layout.homeItems.any {
            it is PlacedApp && it.componentKey == app.componentKey
        }
        if (exists) {
            preferences.removeAppFromHomeByKey(app.componentKey)
        } else {
            preferences.addAppToHome(app.componentKey, preferredPage)
        }
    }

    fun removeHomeItem(itemId: String) = launch { preferences.removeHomeItem(itemId) }

    fun moveHomeItemOrMerge(itemId: String, targetPage: Int, targetRow: Int, targetCol: Int) = launch {
        preferences.moveHomeItemOrMerge(itemId, targetPage, targetRow, targetCol)
    }

    fun dropDrawerAppOnHome(componentKey: String, targetPage: Int, targetRow: Int, targetCol: Int) = launch {
        preferences.dropDrawerAppOnHome(componentKey, targetPage, targetRow, targetCol)
    }

    fun toggleAppInDock(app: AppInfo) = launch { preferences.toggleAppInDock(app.componentKey) }
    fun placeAppInDockAt(componentKey: String, targetIndex: Int?) = launch {
        preferences.placeAppInDockAt(componentKey, targetIndex)
    }
    fun moveDockAppToSlot(componentKey: String, targetIndex: Int?) = launch {
        preferences.moveDockAppToSlot(componentKey, targetIndex)
    }
    fun setAppHidden(app: AppInfo, hidden: Boolean) = launch { preferences.setAppHidden(app.componentKey, hidden) }

    // --- Pastas na Home ---

    fun createHomeFolder(name: String, initialApp: AppInfo? = null, preferredPage: Int = 0) = launch {
        val list = if (initialApp != null) listOf(initialApp.componentKey) else emptyList()
        preferences.createHomeFolder(name, list, preferredPage)
    }

    fun renameHomeFolder(folderId: String, newName: String) = launch {
        preferences.renameHomeFolder(folderId, newName)
    }

    fun addAppToHomeFolder(folderId: String, app: AppInfo) = launch {
        preferences.addAppToHomeFolder(folderId, app.componentKey)
    }

    fun removeAppFromHomeFolder(folderId: String, app: AppInfo) = launch {
        preferences.removeAppFromHomeFolder(folderId, app.componentKey)
    }

    fun deleteHomeFolder(folderId: String) = launch {
        preferences.removeHomeItem(folderId)
    }

    // --- Pastas e Ordem Personalizada na Gaveta ---

    fun createDrawerFolder(name: String, initialApp: AppInfo? = null) = launch {
        val list = if (initialApp != null) listOf(initialApp.componentKey) else emptyList()
        preferences.createDrawerFolder(name, list)
    }

    fun renameDrawerFolder(folderId: String, newName: String) = launch {
        preferences.renameDrawerFolder(folderId, newName)
    }

    fun addAppToDrawerFolder(folderId: String, app: AppInfo) = launch {
        preferences.addAppToDrawerFolder(folderId, app.componentKey)
    }

    fun removeAppFromDrawerFolder(folderId: String, app: AppInfo) = launch {
        preferences.removeAppFromDrawerFolder(folderId, app.componentKey)
    }

    fun deleteDrawerFolder(folderId: String) = launch {
        preferences.deleteDrawerFolder(folderId)
    }

    fun moveDrawerEntry(entryId: String, delta: Int) = launch {
        val currentIds = uiState.value.drawerEntries.map { it.entryId }
        preferences.moveDrawerItemInCustomOrder(entryId, delta, currentIds)
    }

    // --- Pilhas de Widgets ---

    fun addWidgetStack(appWidgetId: Int, spanCols: Int, spanRows: Int, preferredPage: Int) = launch {
        preferences.addWidgetStack(appWidgetId, spanCols, spanRows, preferredPage)
    }

    fun addWidgetToStack(stackId: String, appWidgetId: Int) = launch {
        preferences.addWidgetToStack(stackId, appWidgetId)
    }

    fun removeWidgetFromStack(stackId: String, appWidgetId: Int) = launch {
        preferences.removeWidgetFromStack(stackId, appWidgetId)
    }

    fun resizeWidgetStackEdge(
        stackId: String,
        deltaLeft: Int,
        deltaTop: Int,
        deltaRight: Int,
        deltaBottom: Int,
    ) = launch {
        preferences.resizeWidgetStackEdge(stackId, deltaLeft, deltaTop, deltaRight, deltaBottom)
    }

    fun onTrimMemory(level: Int) {
        iconCache.onTrimMemory(level)
    }

    override fun onCleared() {
        super.onCleared()
        iconCache.clear()
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
