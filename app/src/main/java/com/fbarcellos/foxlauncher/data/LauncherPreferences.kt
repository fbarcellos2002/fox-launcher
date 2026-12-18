package com.fbarcellos.foxlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import com.fbarcellos.foxlauncher.data.model.HomeGridMath
import com.fbarcellos.foxlauncher.data.model.HomeItem
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.HomeSwipeDownAction
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.NoteTask
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.TaskList
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.foxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fox_launcher_prefs",
)

class LauncherPreferences(context: Context) {

    private val dataStore = context.applicationContext.foxDataStore

    private object Keys {
        val DRAWER_MODE = stringPreferencesKey("drawer_mode")
        val SEARCH_BAR_POSITION = stringPreferencesKey("search_bar_position")
        val DRAWER_SORT_MODE = stringPreferencesKey("drawer_sort_mode")
        val SHOW_ALPHABET_INDEX = booleanPreferencesKey("show_alphabet_index")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val ICON_SCALE_PERCENT = intPreferencesKey("icon_scale_percent")
        val BADGE_STYLE = stringPreferencesKey("badge_style")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val HOME_ROWS = intPreferencesKey("home_rows")
        val DRAWER_ROWS = intPreferencesKey("drawer_rows")
        val ENABLE_BLUR = booleanPreferencesKey("enable_blur")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val LEFT_PAGE_MODE = stringPreferencesKey("left_page_mode")
        val COMPATIBILITY_PROFILE = stringPreferencesKey("compatibility_profile")
        val LOCK_HOME_LAYOUT = booleanPreferencesKey("lock_home_layout")
        val HOME_SWIPE_DOWN_ACTION = stringPreferencesKey("home_swipe_down_action")
        val FOLDER_STYLE = stringPreferencesKey("folder_style")
        val SHOW_RECENT_APPS_IN_DRAWER = booleanPreferencesKey("show_recent_apps_in_drawer")
        val LOCK_HIDDEN_APPS = booleanPreferencesKey("lock_hidden_apps")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")

        val HOME_PAGE_COUNT = intPreferencesKey("home_page_count")
        val DEFAULT_HOME_PAGE_INDEX = intPreferencesKey("default_home_page_index")
        val HOME_ITEMS_JSON = stringPreferencesKey("home_items_json")
        val DRAWER_FOLDERS_JSON = stringPreferencesKey("drawer_folders_json")
        val DRAWER_CUSTOM_ORDER_JSON = stringPreferencesKey("drawer_custom_order_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
        val TASK_LISTS_JSON = stringPreferencesKey("task_lists_json")
        val DOCK_APPS_JSON = stringPreferencesKey("dock_apps_json")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val RECENT_APP_KEYS_JSON = stringPreferencesKey("recent_app_keys_json")
        val CUSTOM_APP_LABELS_JSON = stringPreferencesKey("custom_app_labels_json")
        val INITIALIZED = booleanPreferencesKey("layout_initialized")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")

        // Chaves legadas v1.0.0 mantidas apenas para migração transparente
        val LEGACY_HOME_APPS_JSON = stringPreferencesKey("home_apps_json")
        val LEGACY_FOLDERS_JSON = stringPreferencesKey("folders_json")
        val LEGACY_WIDGETS_JSON = stringPreferencesKey("widgets_json")
    }

    val settingsFlow: Flow<LauncherSettings> = dataStore.data.map { prefs ->
        LauncherSettings(
            drawerMode = prefs.enumValue(Keys.DRAWER_MODE, DrawerMode.VERTICAL),
            searchBarPosition = prefs.enumValue(Keys.SEARCH_BAR_POSITION, SearchBarPosition.BOTTOM),
            drawerSortMode = prefs.enumValue(Keys.DRAWER_SORT_MODE, DrawerSortMode.ALPHABETICAL),
            showAlphabetIndex = prefs[Keys.SHOW_ALPHABET_INDEX] ?: true,
            themeMode = prefs.enumValue(Keys.THEME_MODE, ThemeMode.SYSTEM),
            colorSource = prefs.enumValue(Keys.COLOR_SOURCE, ColorSource.DYNAMIC_MATERIAL_YOU),
            iconPackPackage = prefs[Keys.ICON_PACK_PACKAGE] ?: "",
            iconScalePercent = (prefs[Keys.ICON_SCALE_PERCENT] ?: 90).coerceIn(65, 115),
            badgeStyle = prefs.enumValue(Keys.BADGE_STYLE, BadgeStyle.COUNT),
            gridColumns = prefs.gridCols(),
            homeRows = prefs.homeRows(),
            drawerRows = (prefs[Keys.DRAWER_ROWS] ?: 5).coerceIn(4, 7),
            enableBlur = prefs[Keys.ENABLE_BLUR] ?: true,
            showAppLabelsOnHome = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            leftPageMode = prefs.enumValue(Keys.LEFT_PAGE_MODE, LeftPageMode.NOTES),
            compatibilityProfile = prefs.enumValue(Keys.COMPATIBILITY_PROFILE, CompatibilityProfile.AUTO),
            lockHomeLayout = prefs[Keys.LOCK_HOME_LAYOUT] ?: false,
            homeSwipeDownAction = prefs.enumValue(Keys.HOME_SWIPE_DOWN_ACTION, HomeSwipeDownAction.NOTIFICATIONS),
            folderStyle = prefs.enumValue(Keys.FOLDER_STYLE, FolderStyle.TRANSLUCENT),
            showRecentAppsInDrawer = prefs[Keys.SHOW_RECENT_APPS_IN_DRAWER] ?: true,
            lockHiddenApps = prefs[Keys.LOCK_HIDDEN_APPS] ?: false,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
        )
    }.distinctUntilChanged()

    val layoutFlow: Flow<HomeLayoutState> = dataStore.data.map { prefs ->
        val homeItems = resolveHomeItems(prefs, prefs.gridCols(), prefs.homeRows())
        val maxPageUsed = (homeItems.maxOfOrNull { it.page } ?: 0) + 1
        val savedPages = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
        val totalPages = maxOf(savedPages, maxPageUsed).coerceIn(1, MAX_HOME_PAGES)
        val defaultPage = (prefs[Keys.DEFAULT_HOME_PAGE_INDEX] ?: 0).coerceIn(0, totalPages - 1)

        val parsedNotes = parseNotes(prefs[Keys.NOTES_JSON])
        val parsedTaskLists = resolveTaskLists(prefs, parsedNotes)

        HomeLayoutState(
            pageCount = totalPages,
            defaultHomePageIndex = defaultPage,
            dockKeys = parseStringList(prefs[Keys.DOCK_APPS_JSON]),
            homeItems = homeItems,
            drawerFolders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]),
            drawerCustomOrder = parseStringList(prefs[Keys.DRAWER_CUSTOM_ORDER_JSON]),
            notes = parsedNotes,
            taskLists = parsedTaskLists,
            hiddenKeys = prefs[Keys.HIDDEN_APPS] ?: emptySet(),
            recentAppKeys = parseStringList(prefs[Keys.RECENT_APP_KEYS_JSON]),
            customAppLabels = parseStringMap(prefs[Keys.CUSTOM_APP_LABELS_JSON]),
            initialized = prefs[Keys.INITIALIZED] ?: false,
        )
    }.distinctUntilChanged()

    val lastUpdateCheckFlow: Flow<Long> = dataStore.data.map { it[Keys.LAST_UPDATE_CHECK_MS] ?: 0L }

    suspend fun initializeDefaultDock(dockKeys: List<String>) {
        dataStore.edit { prefs ->
            if (prefs[Keys.INITIALIZED] != true) {
                prefs[Keys.DOCK_APPS_JSON] = encodeStringList(dockKeys.take(MAX_DOCK_APPS))
                prefs[Keys.INITIALIZED] = true
            }
        }
    }

    /**
     * Remove silenciosamente atalhos de aplicativos desinstalados do aparelho.
     */
    suspend fun pruneUninstalledKeys(validKeys: Set<String>) {
        if (validKeys.isEmpty()) return
        dataStore.edit { prefs ->
            val oldDock = parseStringList(prefs[Keys.DOCK_APPS_JSON])
            val newDock = oldDock.filter { validKeys.contains(it) }
            if (newDock.size != oldDock.size) {
                prefs[Keys.DOCK_APPS_JSON] = encodeStringList(newDock)
            }

            if (prefs[Keys.HOME_ITEMS_JSON] != null) {
                val oldItems = parseHomeItems(prefs[Keys.HOME_ITEMS_JSON].orEmpty())
                val newItems = oldItems.mapNotNull { item ->
                    when (item) {
                        is PlacedApp -> if (validKeys.contains(item.componentKey)) item else null
                        is PlacedFolder -> {
                            val kept = item.appKeys.filter { validKeys.contains(it) }
                            if (kept.isEmpty()) null else item.copy(appKeys = kept)
                        }
                        is PlacedWidgetStack -> item
                    }
                }
                if (newItems != oldItems) {
                    saveHomeItems(prefs, newItems, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
                }
            }

            val oldDrawerFolders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON])
            val newDrawerFolders = oldDrawerFolders.mapNotNull { f ->
                val kept = f.appKeys.filter { validKeys.contains(it) }
                if (kept.isEmpty()) null else f.copy(appKeys = kept)
            }
            if (newDrawerFolders != oldDrawerFolders) {
                prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(newDrawerFolders)
            }
        }
    }

    // --- Preferências gerais ---

    suspend fun setDrawerMode(mode: DrawerMode) = editKey(Keys.DRAWER_MODE, mode.name)
    suspend fun setSearchBarPosition(pos: SearchBarPosition) = editKey(Keys.SEARCH_BAR_POSITION, pos.name)
    suspend fun setDrawerSortMode(mode: DrawerSortMode) = editKey(Keys.DRAWER_SORT_MODE, mode.name)
    suspend fun setShowAlphabetIndex(show: Boolean) = editKey(Keys.SHOW_ALPHABET_INDEX, show)
    suspend fun setThemeMode(mode: ThemeMode) = editKey(Keys.THEME_MODE, mode.name)
    suspend fun setColorSource(source: ColorSource) = editKey(Keys.COLOR_SOURCE, source.name)
    suspend fun setIconPackPackage(packPkg: String) = editKey(Keys.ICON_PACK_PACKAGE, packPkg)
    suspend fun setIconScalePercent(percent: Int) = editKey(Keys.ICON_SCALE_PERCENT, percent.coerceIn(65, 115))
    suspend fun setBadgeStyle(style: BadgeStyle) = editKey(Keys.BADGE_STYLE, style.name)
    suspend fun setGridColumns(columns: Int) = editKey(Keys.GRID_COLUMNS, columns.coerceIn(4, 6))
    suspend fun setHomeRows(rows: Int) = editKey(Keys.HOME_ROWS, rows.coerceIn(4, 7))
    suspend fun setDrawerRows(rows: Int) = editKey(Keys.DRAWER_ROWS, rows.coerceIn(4, 7))
    suspend fun setEnableBlur(enable: Boolean) = editKey(Keys.ENABLE_BLUR, enable)
    suspend fun setShowAppLabelsOnHome(show: Boolean) = editKey(Keys.SHOW_HOME_LABELS, show)
    suspend fun setLeftPageMode(mode: LeftPageMode) = editKey(Keys.LEFT_PAGE_MODE, mode.name)
    suspend fun setCompatibilityProfile(profile: CompatibilityProfile) =
        editKey(Keys.COMPATIBILITY_PROFILE, profile.name)
    suspend fun setLockHomeLayout(locked: Boolean) = editKey(Keys.LOCK_HOME_LAYOUT, locked)
    suspend fun setHomeSwipeDownAction(action: HomeSwipeDownAction) =
        editKey(Keys.HOME_SWIPE_DOWN_ACTION, action.name)
    suspend fun setFolderStyle(style: FolderStyle) = editKey(Keys.FOLDER_STYLE, style.name)
    suspend fun setShowRecentAppsInDrawer(show: Boolean) = editKey(Keys.SHOW_RECENT_APPS_IN_DRAWER, show)
    suspend fun setLockHiddenApps(locked: Boolean) = editKey(Keys.LOCK_HIDDEN_APPS, locked)
    suspend fun setAutoCheckUpdates(enabled: Boolean) = editKey(Keys.AUTO_CHECK_UPDATES, enabled)
    suspend fun setLastUpdateCheck(timestampMs: Long) = editKey(Keys.LAST_UPDATE_CHECK_MS, timestampMs)

    suspend fun recordRecentApp(componentKey: String) {
        if (componentKey.isBlank()) return
        dataStore.edit { prefs ->
            val updated = buildList(MAX_RECENT_APPS) {
                add(componentKey)
                parseStringList(prefs[Keys.RECENT_APP_KEYS_JSON])
                    .filterNot { it == componentKey }
                    .take(MAX_RECENT_APPS - 1)
                    .forEach(::add)
            }
            prefs[Keys.RECENT_APP_KEYS_JSON] = encodeStringList(updated)
        }
    }

    suspend fun setCustomAppLabel(componentKey: String, customLabel: String?) {
        dataStore.edit { prefs ->
            val map = parseStringMap(prefs[Keys.CUSTOM_APP_LABELS_JSON]).toMutableMap()
            val cleaned = customLabel?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                map.remove(componentKey)
            } else {
                map[componentKey] = cleaned.take(32)
            }
            prefs[Keys.CUSTOM_APP_LABELS_JSON] = encodeStringMap(map)
        }
    }

    private suspend fun <T> editKey(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    // --- Dock & Apps Ocultos ---

    suspend fun toggleAppInDock(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            if (!list.remove(componentKey)) {
                if (list.size >= MAX_DOCK_APPS) list.removeAt(list.lastIndex)
                list.add(componentKey)
            }
            prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
        }
    }

    suspend fun placeAppInDockAt(componentKey: String, targetIndex: Int?) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            val existingIdx = list.indexOf(componentKey)

            if (existingIdx >= 0) {
                // App já está no Dock: apenas move/desloca para a nova posição
                if (targetIndex != null && list.isNotEmpty()) {
                    val safeTarget = targetIndex.coerceIn(0, list.lastIndex)
                    if (existingIdx != safeTarget) {
                        list.add(safeTarget, list.removeAt(existingIdx))
                    }
                }
            } else if (list.size < MAX_DOCK_APPS) {
                // Ainda há espaço no Dock: INSERE na posição escolhida empurrando os demais para o lado!
                val insertAt = (targetIndex ?: list.size).coerceIn(0, list.size)
                list.add(insertAt, componentKey)
            } else if (targetIndex != null && list.isNotEmpty()) {
                // Dock cheio (5 apps): substitui o ícone no slot escolhido
                val safeTarget = targetIndex.coerceIn(0, list.lastIndex)
                list[safeTarget] = componentKey
            }
            prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
        }
    }

    suspend fun moveDockAppToSlot(componentKey: String, targetIndex: Int?) {
        if (targetIndex == null) return
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            val fromIdx = list.indexOf(componentKey)
            if (fromIdx < 0 || list.isEmpty()) return@edit
            val safeTarget = targetIndex.coerceIn(0, list.lastIndex)
            if (fromIdx != safeTarget) {
                list.add(safeTarget, list.removeAt(fromIdx))
                prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
            }
        }
    }

    suspend fun setAppHidden(componentKey: String, hidden: Boolean) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_APPS] ?: emptySet()).toMutableSet()
            if (hidden) current.add(componentKey) else current.remove(componentKey)
            prefs[Keys.HIDDEN_APPS] = current
        }
    }

    // --- Home Multipágina e Drag-and-Drop ---

    suspend fun addHomePage() {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            if (current < MAX_HOME_PAGES) prefs[Keys.HOME_PAGE_COUNT] = current + 1
        }
    }

    suspend fun removeEmptyPage(pageIndex: Int) {
        dataStore.edit { prefs ->
            val cols = prefs.gridCols()
            val rows = prefs.homeRows()
            val items = resolveHomeItems(prefs, cols, rows)
            val savedPages = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val total = maxOf(savedPages, (items.maxOfOrNull { it.page } ?: 0) + 1)
            if (total <= 1 || pageIndex !in 0 until total || items.any { it.page == pageIndex }) {
                return@edit
            }
            val shifted = items.map { if (it.page > pageIndex) it.withPage(it.page - 1) else it }
            val newTotal = (total - 1).coerceAtLeast(1)
            saveHomeItems(prefs, shifted, newTotal)
            val currentDefault = (prefs[Keys.DEFAULT_HOME_PAGE_INDEX] ?: 0).coerceIn(0, total - 1)
            val newDefault = when {
                currentDefault == pageIndex -> 0
                currentDefault > pageIndex -> currentDefault - 1
                else -> currentDefault
            }.coerceIn(0, newTotal - 1)
            prefs[Keys.DEFAULT_HOME_PAGE_INDEX] = newDefault
        }
    }

    suspend fun setDefaultHomePage(pageIndex: Int) {
        dataStore.edit { prefs ->
            val total = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            prefs[Keys.DEFAULT_HOME_PAGE_INDEX] = pageIndex.coerceIn(0, total - 1)
        }
    }

    suspend fun swapHomePages(pageA: Int, pageB: Int) {
        if (pageA == pageB) return
        dataStore.edit { prefs ->
            val cols = prefs.gridCols()
            val rows = prefs.homeRows()
            val items = resolveHomeItems(prefs, cols, rows)
            val savedPages = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val total = maxOf(savedPages, (items.maxOfOrNull { it.page } ?: 0) + 1)
            if (pageA !in 0 until total || pageB !in 0 until total) return@edit

            val swapped = items.map { item ->
                when (item.page) {
                    pageA -> item.withPage(pageB)
                    pageB -> item.withPage(pageA)
                    else -> item
                }
            }
            saveHomeItems(prefs, swapped, total)

            val currentDefault = (prefs[Keys.DEFAULT_HOME_PAGE_INDEX] ?: 0).coerceIn(0, total - 1)
            val newDefault = when (currentDefault) {
                pageA -> pageB
                pageB -> pageA
                else -> currentDefault
            }
            prefs[Keys.DEFAULT_HOME_PAGE_INDEX] = newDefault
        }
    }

    suspend fun addAppToHome(componentKey: String, preferredPage: Int = 0) =
        editHome { items, cols, rows, pages ->
            val slot = HomeGridMath.findFirstFreeSlot(items, preferredPage, 1, 1, cols, rows, pages)
            val added = PlacedApp(
                id = UUID.randomUUID().toString(),
                page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                row = slot.row,
                col = slot.col,
                componentKey = componentKey,
            )
            HomeEditResult(items + added, maxOf(pages, slot.page + 1))
        }

    suspend fun removeAppFromHomeByKey(componentKey: String) = editHome { items, _, _, pages ->
        HomeEditResult(items.filterNot { it is PlacedApp && it.componentKey == componentKey }, pages)
    }

    suspend fun removeHomeItem(itemId: String) = editHome { items, _, _, pages ->
        HomeEditResult(items.filterNot { it.id == itemId }, pages)
    }

    suspend fun moveHomeItemOrMerge(
        itemId: String,
        targetPage: Int,
        targetRow: Int,
        targetCol: Int,
    ) = editHome { items, cols, rows, pages ->
        val dragged = items.firstOrNull { it.id == itemId } ?: return@editHome null
        val safePage = targetPage.coerceIn(MIN_HOME_PAGE, MAX_HOME_PAGES - 1)
        val safeRow = targetRow.coerceIn(0, (rows - dragged.spanRows).coerceAtLeast(0))
        val safeCol = targetCol.coerceIn(0, (cols - dragged.spanCols).coerceAtLeast(0))
        if (dragged.page == safePage && dragged.row == safeRow && dragged.col == safeCol) {
            return@editHome null
        }

        val nextPages = if (safePage >= 0) maxOf(pages, safePage + 1) else pages
        if (HomeGridMath.isAreaFree(items, safePage, safeRow, safeCol, dragged.spanCols, dragged.spanRows, cols, rows, dragged.id)) {
            val moved = items.map { if (it.id == dragged.id) it.withPosition(safePage, safeRow, safeCol) else it }
            return@editHome HomeEditResult(moved, nextPages)
        }

        if (dragged.spanCols == 1 && dragged.spanRows == 1) {
            val occupant = HomeGridMath.itemAtCell(items, safePage, safeRow, safeCol, dragged.id)
            return@editHome when {
                dragged is PlacedApp && occupant is PlacedApp -> {
                    val folder = PlacedFolder(
                        id = UUID.randomUUID().toString(),
                        page = safePage,
                        row = safeRow,
                        col = safeCol,
                        name = "Pasta",
                        appKeys = listOf(occupant.componentKey, dragged.componentKey).distinct(),
                    )
                    HomeEditResult(items.filterNot { it.id == dragged.id || it.id == occupant.id } + folder, nextPages)
                }

                dragged is PlacedApp && occupant is PlacedFolder -> {
                    val updated = items.filterNot { it.id == dragged.id }.map {
                        if (it.id == occupant.id && it is PlacedFolder) {
                            it.copy(appKeys = (it.appKeys + dragged.componentKey).distinct())
                        } else {
                            it
                        }
                    }
                    HomeEditResult(updated, nextPages)
                }

                occupant != null && occupant.spanCols == 1 && occupant.spanRows == 1 -> {
                    val swapped = items.map {
                        when (it.id) {
                            dragged.id -> it.withPosition(safePage, safeRow, safeCol)
                            occupant.id -> it.withPosition(dragged.page, dragged.row, dragged.col)
                            else -> it
                        }
                    }
                    HomeEditResult(swapped, nextPages)
                }

                else -> null
            }
        }
        null
    }

    /**
     * Solta um app vindo da Gaveta (ou do Dock) na Home.
     * Evita duplicar acidentalmente caso o mesmo app já esteja solto na Home (reposiciona-o).
     */
    suspend fun dropDrawerAppOnHome(
        componentKey: String,
        targetPage: Int,
        targetRow: Int,
        targetCol: Int,
    ) = editHome { rawItems, cols, rows, pages ->
        val safePage = targetPage.coerceIn(MIN_HOME_PAGE, MAX_HOME_PAGES - 1)
        val safeRow = targetRow.coerceIn(0, rows - 1)
        val safeCol = targetCol.coerceIn(0, cols - 1)
        val existingOnHome = rawItems.firstOrNull { it is PlacedApp && it.componentKey == componentKey }
        val items = if (existingOnHome != null) rawItems.filterNot { it.id == existingOnHome.id } else rawItems
        val nextPages = if (safePage >= 0) maxOf(pages, safePage + 1) else pages

        when (val occupant = HomeGridMath.itemAtCell(items, safePage, safeRow, safeCol)) {
            null -> {
                val added = PlacedApp(
                    id = existingOnHome?.id ?: UUID.randomUUID().toString(),
                    page = safePage,
                    row = safeRow,
                    col = safeCol,
                    componentKey = componentKey,
                )
                HomeEditResult(items + added, nextPages)
            }

            is PlacedApp -> {
                if (occupant.componentKey == componentKey) return@editHome null
                val folder = PlacedFolder(
                    id = UUID.randomUUID().toString(),
                    page = safePage,
                    row = safeRow,
                    col = safeCol,
                    name = "Pasta",
                    appKeys = listOf(occupant.componentKey, componentKey),
                )
                HomeEditResult(items.filterNot { it.id == occupant.id } + folder, nextPages)
            }

            is PlacedFolder -> {
                val updated = items.map {
                    if (it.id == occupant.id && it is PlacedFolder) {
                        it.copy(appKeys = (it.appKeys + componentKey).distinct())
                    } else {
                        it
                    }
                }
                HomeEditResult(updated, nextPages)
            }

            is PlacedWidgetStack -> {
                val slot = HomeGridMath.findFirstFreeSlot(items, safePage, 1, 1, cols, rows, nextPages)
                val added = PlacedApp(
                    id = existingOnHome?.id ?: UUID.randomUUID().toString(),
                    page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                    row = slot.row,
                    col = slot.col,
                    componentKey = componentKey,
                )
                HomeEditResult(items + added, maxOf(nextPages, slot.page + 1))
            }
        }
    }

    // --- Pastas na Home ---

    suspend fun createHomeFolder(name: String, initialAppKeys: List<String>, preferredPage: Int = 0) =
        editHome { items, cols, rows, pages ->
            val slot = HomeGridMath.findFirstFreeSlot(items, preferredPage, 1, 1, cols, rows, pages)
            val folder = PlacedFolder(
                id = UUID.randomUUID().toString(),
                page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                row = slot.row,
                col = slot.col,
                name = name.trim().ifEmpty { "Pasta" },
                appKeys = initialAppKeys.distinct(),
            )
            HomeEditResult(items + folder, maxOf(pages, slot.page + 1))
        }

    suspend fun renameHomeFolder(folderId: String, newName: String) = editHome { items, _, _, pages ->
        val updated = items.map {
            if (it is PlacedFolder && it.id == folderId) it.copy(name = newName.trim().ifEmpty { "Pasta" }) else it
        }
        HomeEditResult(updated, pages)
    }

    suspend fun addAppToHomeFolder(folderId: String, componentKey: String) = editHome { items, _, _, pages ->
        val updated = items.map {
            if (it is PlacedFolder && it.id == folderId) {
                it.copy(appKeys = (it.appKeys + componentKey).distinct())
            } else {
                it
            }
        }
        HomeEditResult(updated, pages)
    }

    suspend fun removeAppFromHomeFolder(folderId: String, componentKey: String) = editHome { items, _, _, pages ->
        val updated = items.mapNotNull {
            if (it is PlacedFolder && it.id == folderId) {
                val kept = it.appKeys.filterNot { k -> k == componentKey }
                if (kept.isEmpty()) null else it.copy(appKeys = kept)
            } else {
                it
            }
        }
        HomeEditResult(updated, pages)
    }

    // --- Pilhas de Widgets (Widget Stacks) ---

    suspend fun addWidgetStack(appWidgetId: Int, spanCols: Int, spanRows: Int, preferredPage: Int = 0) =
        editHome { items, cols, rows, pages ->
            val safeCols = spanCols.coerceIn(1, cols)
            val safeRows = spanRows.coerceIn(1, rows)
            val slot = HomeGridMath.findFirstFreeSlot(items, preferredPage, safeCols, safeRows, cols, rows, pages)
            val stack = PlacedWidgetStack(
                id = UUID.randomUUID().toString(),
                page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                row = slot.row,
                col = slot.col,
                spanCols = safeCols,
                spanRows = safeRows,
                widgetIds = listOf(appWidgetId),
            )
            HomeEditResult(items + stack, maxOf(pages, slot.page + 1))
        }

    suspend fun addWidgetToStack(stackId: String, appWidgetId: Int) = editHome { items, _, _, pages ->
        val updated = items.map {
            if (it is PlacedWidgetStack && it.id == stackId) {
                it.copy(widgetIds = (it.widgetIds + appWidgetId).distinct())
            } else {
                it
            }
        }
        HomeEditResult(updated, pages)
    }

    suspend fun removeWidgetFromStack(stackId: String, appWidgetId: Int) = editHome { items, _, _, pages ->
        val updated = items.mapNotNull {
            if (it is PlacedWidgetStack && it.id == stackId) {
                val kept = it.widgetIds.filterNot { id -> id == appWidgetId }
                if (kept.isEmpty()) null else it.copy(widgetIds = kept)
            } else {
                it
            }
        }
        HomeEditResult(updated, pages)
    }

    suspend fun resizeWidgetStackEdge(
        stackId: String,
        deltaLeft: Int,
        deltaTop: Int,
        deltaRight: Int,
        deltaBottom: Int,
    ) = editHome { items, cols, rows, pages ->
        val stack = items.firstOrNull { it.id == stackId } as? PlacedWidgetStack ?: return@editHome null
        val newCol = (stack.col - deltaLeft).coerceIn(0, cols - 1)
        val newRow = (stack.row - deltaTop).coerceIn(0, rows - 1)
        val actualDeltaLeft = stack.col - newCol
        val actualDeltaTop = stack.row - newRow
        val newCols = (stack.spanCols + actualDeltaLeft + deltaRight).coerceIn(1, cols - newCol)
        val newRows = (stack.spanRows + actualDeltaTop + deltaBottom).coerceIn(1, rows - newRow)
        if (newCol == stack.col && newRow == stack.row && newCols == stack.spanCols && newRows == stack.spanRows) {
            return@editHome null
        }
        if (!HomeGridMath.isAreaFree(items, stack.page, newRow, newCol, newCols, newRows, cols, rows, stack.id)) {
            return@editHome null
        }
        val updated = items.map {
            if (it.id == stackId && it is PlacedWidgetStack) {
                it.copy(row = newRow, col = newCol, spanCols = newCols, spanRows = newRows)
            } else {
                it
            }
        }
        HomeEditResult(updated, pages)
    }

    // --- Pastas e Ordem Personalizada na Gaveta ---

    suspend fun createDrawerFolder(name: String, initialAppKeys: List<String>) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).toMutableList()
            val newFolder = DrawerFolder(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifEmpty { "Pasta" },
                appKeys = initialAppKeys.distinct(),
            )
            folders.add(newFolder)
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
            val order = parseStringList(prefs[Keys.DRAWER_CUSTOM_ORDER_JSON]).toMutableList()
            order.add(0, "folder:${newFolder.id}")
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(order.distinct())
        }
    }

    suspend fun renameDrawerFolder(folderId: String, newName: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).map {
                if (it.id == folderId) it.copy(name = newName.trim().ifEmpty { "Pasta" }) else it
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun addAppToDrawerFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).map {
                if (it.id == folderId) it.copy(appKeys = (it.appKeys + componentKey).distinct()) else it
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun removeAppFromDrawerFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).mapNotNull {
                if (it.id != folderId) {
                    it
                } else {
                    val kept = it.appKeys.filterNot { k -> k == componentKey }
                    if (kept.isEmpty()) null else it.copy(appKeys = kept)
                }
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun deleteDrawerFolder(folderId: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).filterNot { it.id == folderId }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
            val order = parseStringList(prefs[Keys.DRAWER_CUSTOM_ORDER_JSON]).filterNot { it == "folder:$folderId" }
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(order)
        }
    }

    suspend fun moveDrawerItemInCustomOrder(entryId: String, delta: Int, currentOrderIds: List<String>) {
        dataStore.edit { prefs ->
            val list = currentOrderIds.toMutableList()
            val idx = list.indexOf(entryId)
            if (idx >= 0) {
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (target != idx) list.add(target, list.removeAt(idx))
            }
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(list)
            prefs[Keys.DRAWER_SORT_MODE] = DrawerSortMode.CUSTOM.name
        }
    }

    // --- Bloco de Notas & Tarefas (Painel esquerdo) ---

    suspend fun createNote(title: String = "", content: String = ""): String {
        val newId = UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            val list = parseNotes(prefs[Keys.NOTES_JSON]).toMutableList()
            list.add(
                0,
                QuickNote(
                    id = newId,
                    title = title.trim(),
                    content = content,
                    tasks = emptyList(),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            prefs[Keys.NOTES_JSON] = encodeNotes(list)
        }
        return newId
    }

    suspend fun updateNote(noteId: String, title: String, content: String) {
        dataStore.edit { prefs ->
            val list = parseNotes(prefs[Keys.NOTES_JSON]).map { note ->
                if (note.id == noteId) {
                    note.copy(
                        title = title,
                        content = content,
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    note
                }
            }
            prefs[Keys.NOTES_JSON] = encodeNotes(list)
        }
    }

    suspend fun toggleNotePin(noteId: String) {
        dataStore.edit { prefs ->
            val list = parseNotes(prefs[Keys.NOTES_JSON]).map { note ->
                if (note.id == noteId) note.copy(pinned = !note.pinned) else note
            }
            prefs[Keys.NOTES_JSON] = encodeNotes(list)
        }
    }

    suspend fun deleteNote(noteId: String) {
        dataStore.edit { prefs ->
            val currentNotes = parseNotes(prefs[Keys.NOTES_JSON])
            if (prefs[Keys.TASK_LISTS_JSON] == null) {
                val migrated = resolveTaskLists(prefs, currentNotes)
                if (migrated.isNotEmpty()) {
                    prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(migrated)
                }
            }
            val list = currentNotes.filterNot { it.id == noteId }
            prefs[Keys.NOTES_JSON] = encodeNotes(list)
        }
    }

    suspend fun restoreNote(note: QuickNote) {
        dataStore.edit { prefs ->
            val current = parseNotes(prefs[Keys.NOTES_JSON]).filterNot { it.id == note.id }.toMutableList()
            current.add(0, note)
            prefs[Keys.NOTES_JSON] = encodeNotes(current)
        }
    }

    // --- Listas de Tarefas independentes (separadas das notas!) ---

    suspend fun createTaskList(title: String = ""): String {
        val newId = UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).toMutableList()
            current.add(
                0,
                TaskList(
                    id = newId,
                    title = title.trim(),
                    tasks = emptyList(),
                    updatedAt = System.currentTimeMillis(),
                ),
            )
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
        return newId
    }

    suspend fun renameTaskList(listId: String, title: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).map { list ->
                if (list.id == listId) {
                    list.copy(title = title, updatedAt = System.currentTimeMillis())
                } else {
                    list
                }
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    suspend fun toggleTaskListPin(listId: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).map { list ->
                if (list.id == listId) list.copy(pinned = !list.pinned) else list
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    suspend fun deleteTaskList(listId: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON]))
                .filterNot { it.id == listId }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    suspend fun restoreTaskList(taskList: TaskList) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON]))
                .filterNot { it.id == taskList.id }
                .toMutableList()
            current.add(0, taskList)
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    // --- Backup e Restauração completos (.json) ---

    suspend fun exportBackupJson(): String {
        val settings = settingsFlow.first()
        val layout = layoutFlow.first()
        return LauncherBackupManager.encodeBackup(settings, layout)
    }

    suspend fun importBackupJson(rawJson: String): Result<BackupImportSummary> {
        val decoded = LauncherBackupManager.decodeBackup(rawJson)
        val payload = decoded.getOrElse { return Result.failure(it) }
        val s = payload.settings
        val l = payload.layout

        dataStore.edit { prefs ->
            prefs[Keys.DRAWER_MODE] = s.drawerMode.name
            prefs[Keys.SEARCH_BAR_POSITION] = s.searchBarPosition.name
            prefs[Keys.DRAWER_SORT_MODE] = s.drawerSortMode.name
            prefs[Keys.SHOW_ALPHABET_INDEX] = s.showAlphabetIndex
            prefs[Keys.THEME_MODE] = s.themeMode.name
            prefs[Keys.COLOR_SOURCE] = s.colorSource.name
            prefs[Keys.ICON_PACK_PACKAGE] = s.iconPackPackage
            prefs[Keys.ICON_SCALE_PERCENT] = s.iconScalePercent
            prefs[Keys.BADGE_STYLE] = s.badgeStyle.name
            prefs[Keys.GRID_COLUMNS] = s.gridColumns
            prefs[Keys.HOME_ROWS] = s.homeRows
            prefs[Keys.DRAWER_ROWS] = s.drawerRows
            prefs[Keys.ENABLE_BLUR] = s.enableBlur
            prefs[Keys.SHOW_HOME_LABELS] = s.showAppLabelsOnHome
            prefs[Keys.LEFT_PAGE_MODE] = s.leftPageMode.name
            prefs[Keys.COMPATIBILITY_PROFILE] = s.compatibilityProfile.name
            prefs[Keys.LOCK_HOME_LAYOUT] = s.lockHomeLayout
            prefs[Keys.HOME_SWIPE_DOWN_ACTION] = s.homeSwipeDownAction.name
            prefs[Keys.FOLDER_STYLE] = s.folderStyle.name
            prefs[Keys.SHOW_RECENT_APPS_IN_DRAWER] = s.showRecentAppsInDrawer
            prefs[Keys.LOCK_HIDDEN_APPS] = s.lockHiddenApps
            prefs[Keys.AUTO_CHECK_UPDATES] = s.autoCheckUpdates

            // Mantém eventuais widgets já vinculados localmente neste aparelho, restaurando apps/pastas do backup
            val existingWidgets = resolveHomeItems(prefs, s.gridColumns, s.homeRows)
                .filterIsInstance<PlacedWidgetStack>()
            val mergedHomeItems = l.homeItems + existingWidgets
            val maxPage = maxOf(l.pageCount, (mergedHomeItems.maxOfOrNull { it.page } ?: 0) + 1)
                .coerceIn(1, MAX_HOME_PAGES)

            saveHomeItems(prefs, mergedHomeItems, maxPage)
            prefs[Keys.DEFAULT_HOME_PAGE_INDEX] = l.defaultHomePageIndex.coerceIn(0, maxPage - 1)
            prefs[Keys.DOCK_APPS_JSON] = encodeStringList(l.dockKeys)
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(l.drawerFolders)
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(l.drawerCustomOrder)
            prefs[Keys.NOTES_JSON] = encodeNotes(l.notes)
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(l.taskLists)
            prefs[Keys.HIDDEN_APPS] = l.hiddenKeys
            prefs[Keys.CUSTOM_APP_LABELS_JSON] = encodeStringMap(l.customAppLabels)
            prefs[Keys.INITIALIZED] = true
        }

        return Result.success(
            BackupImportSummary(
                homeItemsRestored = l.homeItems.size,
                notesRestored = l.notes.size,
                taskListsRestored = l.taskLists.size,
            ),
        )
    }

    suspend fun addTaskToList(listId: String?, text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        var targetId = listId
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).toMutableList()
            val newTask = NoteTask(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                done = false,
            )
            val idx = if (targetId != null) current.indexOfFirst { it.id == targetId } else -1
            if (idx >= 0) {
                val existing = current[idx]
                current[idx] = existing.copy(
                    tasks = existing.tasks + newTask,
                    updatedAt = System.currentTimeMillis(),
                )
            } else {
                val createdId = UUID.randomUUID().toString()
                targetId = createdId
                current.add(
                    0,
                    TaskList(
                        id = createdId,
                        title = "Minhas tarefas",
                        tasks = listOf(newTask),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
        return targetId
    }

    suspend fun toggleTaskInList(listId: String, taskId: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).map { list ->
                if (list.id == listId) {
                    list.copy(
                        tasks = list.tasks.map { t -> if (t.id == taskId) t.copy(done = !t.done) else t },
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    list
                }
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    suspend fun deleteTaskInList(listId: String, taskId: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).map { list ->
                if (list.id == listId) {
                    list.copy(
                        tasks = list.tasks.filterNot { it.id == taskId },
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    list
                }
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    suspend fun clearCompletedTasksInList(listId: String) {
        dataStore.edit { prefs ->
            val current = resolveTaskLists(prefs, parseNotes(prefs[Keys.NOTES_JSON])).map { list ->
                if (list.id == listId) {
                    list.copy(
                        tasks = list.tasks.filterNot { it.done },
                        updatedAt = System.currentTimeMillis(),
                    )
                } else {
                    list
                }
            }
            prefs[Keys.TASK_LISTS_JSON] = encodeTaskLists(current)
        }
    }

    // --- Helpers internos enxutos ---

    private data class HomeEditResult(val items: List<HomeItem>, val pageCount: Int)

    private suspend fun editHome(
        block: (items: List<HomeItem>, cols: Int, rows: Int, pages: Int) -> HomeEditResult?,
    ) {
        dataStore.edit { prefs ->
            val cols = prefs.gridCols()
            val rows = prefs.homeRows()
            val pages = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val items = resolveHomeItems(prefs, cols, rows)
            val result = block(items, cols, rows, pages) ?: return@edit
            saveHomeItems(prefs, result.items, result.pageCount)
        }
    }

    private fun Preferences.gridCols(): Int = (this[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 6)
    private fun Preferences.homeRows(): Int = (this[Keys.HOME_ROWS] ?: 5).coerceIn(4, 7)

    private inline fun <reified E : Enum<E>> Preferences.enumValue(
        key: Preferences.Key<String>,
        default: E,
    ): E = this[key]?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private fun saveHomeItems(prefs: MutablePreferences, items: List<HomeItem>, pageCount: Int) {
        prefs[Keys.HOME_ITEMS_JSON] = encodeHomeItems(items)
        val maxPageUsed = (items.maxOfOrNull { it.page } ?: 0) + 1
        prefs[Keys.HOME_PAGE_COUNT] = maxOf(pageCount, maxPageUsed).coerceIn(1, MAX_HOME_PAGES)
    }

    private fun HomeItem.withPosition(page: Int, row: Int, col: Int): HomeItem = when (this) {
        is PlacedApp -> copy(page = page, row = row, col = col)
        is PlacedFolder -> copy(page = page, row = row, col = col)
        is PlacedWidgetStack -> copy(page = page, row = row, col = col)
    }

    private fun HomeItem.withPage(newPage: Int): HomeItem = when (this) {
        is PlacedApp -> copy(page = newPage)
        is PlacedFolder -> copy(page = newPage)
        is PlacedWidgetStack -> copy(page = newPage)
    }

    private fun resolveHomeItems(prefs: Preferences, cols: Int, rows: Int): List<HomeItem> {
        prefs[Keys.HOME_ITEMS_JSON]?.let { return parseHomeItems(it) }
        return migrateLegacyV1Layout(prefs, cols, rows)
    }

    private fun migrateLegacyV1Layout(prefs: Preferences, cols: Int, rows: Int): List<HomeItem> {
        val migrated = mutableListOf<HomeItem>()
        var pageCount = 1

        prefs[Keys.LEGACY_WIDGETS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    if (id >= 0) {
                        val spanRows = ((obj.optInt("heightDp", 180) + 40) / 90).coerceIn(1, rows)
                        val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, cols, spanRows, cols, rows, pageCount)
                        pageCount = maxOf(pageCount, slot.page + 1)
                        migrated.add(PlacedWidgetStack(UUID.randomUUID().toString(), slot.page, slot.row, slot.col, cols, spanRows, listOf(id)))
                    }
                }
            }
        }

        prefs[Keys.LEGACY_FOLDERS_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val apps = obj.optJSONArray("apps").toStringList()
                    val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, 1, 1, cols, rows, pageCount)
                    pageCount = maxOf(pageCount, slot.page + 1)
                    migrated.add(PlacedFolder(obj.optString("id").ifBlank { UUID.randomUUID().toString() }, slot.page, slot.row, slot.col, obj.optString("name", "Pasta"), apps))
                }
            }
        }

        for (key in parseStringList(prefs[Keys.LEGACY_HOME_APPS_JSON])) {
            val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, 1, 1, cols, rows, pageCount)
            pageCount = maxOf(pageCount, slot.page + 1)
            migrated.add(PlacedApp(UUID.randomUUID().toString(), slot.page, slot.row, slot.col, key))
        }
        return migrated
    }

    private fun parseHomeItems(json: String): List<HomeItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val page = obj.optInt("page", 0).coerceIn(MIN_HOME_PAGE, MAX_HOME_PAGES - 1)
                    val row = obj.optInt("row", 0).coerceAtLeast(0)
                    val col = obj.optInt("col", 0).coerceAtLeast(0)
                    when (obj.optString("type")) {
                        "app" -> obj.optString("key").takeIf { it.isNotBlank() }?.let {
                            add(PlacedApp(id, page, row, col, it))
                        }
                        "folder" -> add(PlacedFolder(id, page, row, col, obj.optString("name", "Pasta"), obj.optJSONArray("apps").toStringList()))
                        "widget" -> {
                            val idsArr = obj.optJSONArray("widgetIds")
                            val wIds = buildList {
                                if (idsArr != null) {
                                    for (k in 0 until idsArr.length()) {
                                        val wId = idsArr.optInt(k, -1)
                                        if (wId >= 0) add(wId)
                                    }
                                }
                            }
                            if (wIds.isNotEmpty()) {
                                add(PlacedWidgetStack(id, page, row, col, obj.optInt("spanCols", 4).coerceIn(1, 5), obj.optInt("spanRows", 2).coerceIn(1, 6), wIds))
                            }
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHomeItems(items: List<HomeItem>): String {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("page", item.page)
                put("row", item.row)
                put("col", item.col)
                when (item) {
                    is PlacedApp -> {
                        put("type", "app")
                        put("key", item.componentKey)
                    }
                    is PlacedFolder -> {
                        put("type", "folder")
                        put("name", item.name)
                        put("apps", item.appKeys.toJsonArray())
                    }
                    is PlacedWidgetStack -> {
                        put("type", "widget")
                        put("spanCols", item.spanCols)
                        put("spanRows", item.spanRows)
                        put("widgetIds", JSONArray().apply { item.widgetIds.forEach { put(it) } })
                    }
                }
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseDrawerFolders(json: String?): List<DrawerFolder> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    add(DrawerFolder(id, obj.optString("name", "Pasta"), obj.optJSONArray("apps").toStringList()))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDrawerFolders(folders: List<DrawerFolder>): String {
        val arr = JSONArray()
        for (folder in folders) {
            arr.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("apps", folder.appKeys.toJsonArray())
                },
            )
        }
        return arr.toString()
    }

    private fun parseNotes(json: String?): List<QuickNote> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val tasksArr = obj.optJSONArray("tasks")
                    val tasks = buildList {
                        if (tasksArr != null) {
                            for (k in 0 until tasksArr.length()) {
                                val tObj = tasksArr.optJSONObject(k) ?: continue
                                val tId = tObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                                val tText = tObj.optString("text")
                                if (tText.isNotBlank()) {
                                    add(NoteTask(id = tId, text = tText, done = tObj.optBoolean("done", false)))
                                }
                            }
                        }
                    }
                    add(
                        QuickNote(
                            id = id,
                            title = obj.optString("title", ""),
                            content = obj.optString("content", ""),
                            tasks = tasks,
                            updatedAt = obj.optLong("updatedAt", 0L),
                            pinned = obj.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeNotes(notes: List<QuickNote>): String {
        val arr = JSONArray()
        for (note in notes) {
            val tasksArr = JSONArray()
            for (task in note.tasks) {
                tasksArr.put(
                    JSONObject().apply {
                        put("id", task.id)
                        put("text", task.text)
                        put("done", task.done)
                    },
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("tasks", tasksArr)
                    put("updatedAt", note.updatedAt)
                    put("pinned", note.pinned)
                },
            )
        }
        return arr.toString()
    }

    private fun resolveTaskLists(prefs: Preferences, existingNotes: List<QuickNote>): List<TaskList> {
        val raw = prefs[Keys.TASK_LISTS_JSON]
        if (raw != null) return parseTaskLists(raw)
        // Migração transparente: se existiam tarefas dentro de notas antigas (v1.1.x), preserva-as separadas
        val legacy = existingNotes.filter { it.tasks.isNotEmpty() }
        if (legacy.isEmpty()) return emptyList()
        return legacy.map { note ->
            TaskList(
                id = "migrated_${note.id}",
                title = note.title.ifBlank { "Tarefas" },
                tasks = note.tasks,
                updatedAt = note.updatedAt,
                pinned = note.pinned,
            )
        }
    }

    private fun parseTaskLists(json: String?): List<TaskList> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val tasksArr = obj.optJSONArray("tasks")
                    val tasks = buildList {
                        if (tasksArr != null) {
                            for (k in 0 until tasksArr.length()) {
                                val tObj = tasksArr.optJSONObject(k) ?: continue
                                val tId = tObj.optString("id").ifBlank { UUID.randomUUID().toString() }
                                val tText = tObj.optString("text")
                                if (tText.isNotBlank()) {
                                    add(NoteTask(id = tId, text = tText, done = tObj.optBoolean("done", false)))
                                }
                            }
                        }
                    }
                    add(
                        TaskList(
                            id = id,
                            title = obj.optString("title", ""),
                            tasks = tasks,
                            updatedAt = obj.optLong("updatedAt", 0L),
                            pinned = obj.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeTaskLists(lists: List<TaskList>): String {
        val arr = JSONArray()
        for (list in lists) {
            val tasksArr = JSONArray()
            for (task in list.tasks) {
                tasksArr.put(
                    JSONObject().apply {
                        put("id", task.id)
                        put("text", task.text)
                        put("done", task.done)
                    },
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", list.id)
                    put("title", list.title)
                    put("tasks", tasksArr)
                    put("updatedAt", list.updatedAt)
                    put("pinned", list.pinned)
                },
            )
        }
        return arr.toString()
    }

    private fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching { JSONArray(json).toStringList() }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String = list.toJsonArray().toString()

    private fun parseStringMap(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            val result = LinkedHashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optString(k).trim()
                if (k.isNotBlank() && v.isNotBlank()) result[k] = v
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) obj.put(k, v)
        }
        return obj.toString()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }.filter { it.isNotBlank() }
    }

    private fun List<String>.toJsonArray(): JSONArray = JSONArray().apply { forEach { put(it) } }

    companion object {
        const val MAX_RECENT_APPS = 5
        const val MAX_DOCK_APPS = 5
        const val MAX_HOME_PAGES = 7
        const val MIN_HOME_PAGE = -1
    }
}
