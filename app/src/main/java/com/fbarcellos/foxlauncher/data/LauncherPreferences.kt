package com.fbarcellos.foxlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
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
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.HomeGridMath
import com.fbarcellos.foxlauncher.data.model.HomeItem
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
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
        val THEMED_HOME_ICONS = booleanPreferencesKey("themed_home_icons")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val BADGE_STYLE = stringPreferencesKey("badge_style")
        val DOUBLE_TAP_LOCK = booleanPreferencesKey("double_tap_lock")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val HOME_ROWS = intPreferencesKey("home_rows")
        val DRAWER_ROWS = intPreferencesKey("drawer_rows")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val ENABLE_BLUR = booleanPreferencesKey("enable_blur")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")

        // Layout v1.1 multipágina + pastas/ordem na gaveta
        val HOME_PAGE_COUNT = intPreferencesKey("home_page_count")
        val HOME_ITEMS_JSON = stringPreferencesKey("home_items_json")
        val DRAWER_FOLDERS_JSON = stringPreferencesKey("drawer_folders_json")
        val DRAWER_CUSTOM_ORDER_JSON = stringPreferencesKey("drawer_custom_order_json")

        // Chaves comuns / legadas v1.0.0 (para migração transparente)
        val DOCK_APPS_JSON = stringPreferencesKey("dock_apps_json")
        val LEGACY_HOME_APPS_JSON = stringPreferencesKey("home_apps_json")
        val LEGACY_FOLDERS_JSON = stringPreferencesKey("folders_json")
        val LEGACY_WIDGETS_JSON = stringPreferencesKey("widgets_json")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val INITIALIZED = booleanPreferencesKey("layout_initialized")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
    }

    val settingsFlow: Flow<LauncherSettings> = dataStore.data.map { prefs ->
        LauncherSettings(
            drawerMode = prefs[Keys.DRAWER_MODE]
                ?.let { runCatching { DrawerMode.valueOf(it) }.getOrNull() }
                ?: DrawerMode.VERTICAL,
            searchBarPosition = prefs[Keys.SEARCH_BAR_POSITION]
                ?.let { runCatching { SearchBarPosition.valueOf(it) }.getOrNull() }
                ?: SearchBarPosition.BOTTOM,
            drawerSortMode = prefs[Keys.DRAWER_SORT_MODE]
                ?.let { runCatching { DrawerSortMode.valueOf(it) }.getOrNull() }
                ?: DrawerSortMode.ALPHABETICAL,
            showAlphabetIndex = prefs[Keys.SHOW_ALPHABET_INDEX] ?: true,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            colorSource = prefs[Keys.COLOR_SOURCE]
                ?.let { runCatching { ColorSource.valueOf(it) }.getOrNull() }
                ?: ColorSource.DYNAMIC_MATERIAL_YOU,
            themedHomeIcons = prefs[Keys.THEMED_HOME_ICONS] ?: false,
            iconPackPackage = prefs[Keys.ICON_PACK_PACKAGE] ?: "",
            badgeStyle = prefs[Keys.BADGE_STYLE]
                ?.let { runCatching { BadgeStyle.valueOf(it) }.getOrNull() }
                ?: BadgeStyle.COUNT,
            doubleTapToLock = prefs[Keys.DOUBLE_TAP_LOCK] ?: true,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5),
            homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6),
            drawerRows = (prefs[Keys.DRAWER_ROWS] ?: 5).coerceIn(4, 6),
            showClock = prefs[Keys.SHOW_CLOCK] ?: true,
            enableBlur = prefs[Keys.ENABLE_BLUR] ?: true,
            showAppLabelsOnHome = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
        )
    }

    val layoutFlow: Flow<HomeLayoutState> = dataStore.data.map { prefs ->
        val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
        val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
        val homeItems = resolveHomeItems(prefs, gridCols, homeRows)
        val maxPageUsed = (homeItems.maxOfOrNull { it.page } ?: 0) + 1
        val savedPages = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)

        HomeLayoutState(
            pageCount = maxOf(savedPages, maxPageUsed).coerceIn(1, MAX_HOME_PAGES),
            dockKeys = parseStringList(prefs[Keys.DOCK_APPS_JSON]),
            homeItems = homeItems,
            drawerFolders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]),
            drawerCustomOrder = parseStringList(prefs[Keys.DRAWER_CUSTOM_ORDER_JSON]),
            hiddenKeys = prefs[Keys.HIDDEN_APPS] ?: emptySet(),
            initialized = prefs[Keys.INITIALIZED] ?: false,
        )
    }

    val lastUpdateCheckFlow: Flow<Long> = dataStore.data.map { prefs ->
        prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L
    }

    suspend fun initializeDefaultDock(dockKeys: List<String>) {
        dataStore.edit { prefs ->
            if (prefs[Keys.INITIALIZED] != true) {
                prefs[Keys.DOCK_APPS_JSON] = encodeStringList(dockKeys.take(MAX_DOCK_APPS))
                prefs[Keys.INITIALIZED] = true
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
    suspend fun setThemedHomeIcons(enabled: Boolean) = editKey(Keys.THEMED_HOME_ICONS, enabled)
    suspend fun setIconPackPackage(packPkg: String) = editKey(Keys.ICON_PACK_PACKAGE, packPkg)
    suspend fun setBadgeStyle(style: BadgeStyle) = editKey(Keys.BADGE_STYLE, style.name)
    suspend fun setDoubleTapToLock(enabled: Boolean) = editKey(Keys.DOUBLE_TAP_LOCK, enabled)
    suspend fun setGridColumns(columns: Int) = editKey(Keys.GRID_COLUMNS, columns.coerceIn(4, 5))
    suspend fun setHomeRows(rows: Int) = editKey(Keys.HOME_ROWS, rows.coerceIn(4, 6))
    suspend fun setDrawerRows(rows: Int) = editKey(Keys.DRAWER_ROWS, rows.coerceIn(4, 6))
    suspend fun setShowClock(show: Boolean) = editKey(Keys.SHOW_CLOCK, show)
    suspend fun setEnableBlur(enable: Boolean) = editKey(Keys.ENABLE_BLUR, enable)
    suspend fun setShowAppLabelsOnHome(show: Boolean) = editKey(Keys.SHOW_HOME_LABELS, show)
    suspend fun setAutoCheckUpdates(enabled: Boolean) = editKey(Keys.AUTO_CHECK_UPDATES, enabled)
    suspend fun setLastUpdateCheck(timestampMs: Long) = editKey(Keys.LAST_UPDATE_CHECK_MS, timestampMs)

    private suspend fun <T> editKey(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    // --- Dock & Apps Ocultos ---

    suspend fun toggleAppInDock(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            if (list.contains(componentKey)) {
                list.remove(componentKey)
            } else {
                if (list.size >= MAX_DOCK_APPS) list.removeAt(list.lastIndex)
                list.add(componentKey)
            }
            prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
        }
    }

    suspend fun pinAppToDock(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            if (!list.contains(componentKey)) {
                if (list.size >= MAX_DOCK_APPS) list.removeAt(list.lastIndex)
                list.add(componentKey)
                prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
            }
        }
    }

    /**
     * Coloca um app em um slot específico do Dock:
     * - Se targetIndex aponta para um ícone existente: substitui exatamente aquele ícone.
     * - Se targetIndex >= size (slot "+"): adiciona sem substituir os outros (até MAX_DOCK_APPS).
     */
    suspend fun placeAppInDockAt(componentKey: String, targetIndex: Int?) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            val existingIdx = list.indexOf(componentKey)

            if (targetIndex == null || targetIndex >= list.size) {
                if (existingIdx < 0 && list.size < MAX_DOCK_APPS) {
                    list.add(componentKey)
                }
            } else {
                val safeTarget = targetIndex.coerceIn(0, list.lastIndex)
                if (existingIdx >= 0) {
                    val tmp = list[safeTarget]
                    list[safeTarget] = componentKey
                    list[existingIdx] = tmp
                } else {
                    list[safeTarget] = componentKey
                }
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
                val item = list.removeAt(fromIdx)
                list.add(safeTarget, item)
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
            if (current < MAX_HOME_PAGES) {
                prefs[Keys.HOME_PAGE_COUNT] = current + 1
            }
        }
    }

    suspend fun removeEmptyPage(pageIndex: Int) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows)
            val currentPages = maxOf(prefs[Keys.HOME_PAGE_COUNT] ?: 1, (items.maxOfOrNull { it.page } ?: 0) + 1)
            if (currentPages <= 1 || pageIndex !in 0 until currentPages) return@edit
            if (items.any { it.page == pageIndex }) return@edit

            val shifted = items.map { item ->
                if (item.page > pageIndex) shiftItemPage(item, item.page - 1) else item
            }
            prefs[Keys.HOME_ITEMS_JSON] = encodeHomeItems(shifted)
            prefs[Keys.HOME_PAGE_COUNT] = (currentPages - 1).coerceAtLeast(1)
        }
    }

    suspend fun addAppToHome(componentKey: String, preferredPage: Int = 0) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).toMutableList()
            val pageCount = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)

            val slot = HomeGridMath.findFirstFreeSlot(
                items = items,
                preferredPage = preferredPage,
                spanCols = 1,
                spanRows = 1,
                gridCols = gridCols,
                gridRows = homeRows,
                pageCount = pageCount,
            )
            items.add(
                PlacedApp(
                    id = UUID.randomUUID().toString(),
                    page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                    row = slot.row,
                    col = slot.col,
                    componentKey = componentKey,
                ),
            )
            saveHomeItems(prefs, items, maxOf(pageCount, slot.page + 1))
        }
    }

    suspend fun removeAppFromHomeByKey(componentKey: String) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows)
                .filterNot { it is PlacedApp && it.componentKey == componentKey }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    suspend fun removeHomeItem(itemId: String) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).filterNot { it.id == itemId }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    /**
     * Move um item já presente na Home para (targetPage, targetRow, targetCol).
     * - Em célula vazia: move o item.
     * - App solto sobre outro App: cria uma Pasta estilo One UI com ambos!
     * - App solto sobre Pasta: adiciona o app dentro da Pasta!
     * - Dois itens 1x1 incompatíveis (ex. Pasta sobre App): troca de posição (swap).
     */
    suspend fun moveHomeItemOrMerge(
        itemId: String,
        targetPage: Int,
        targetRow: Int,
        targetCol: Int,
    ) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).toMutableList()
            val dragged = items.firstOrNull { it.id == itemId } ?: return@edit

            val safePage = targetPage.coerceIn(0, MAX_HOME_PAGES - 1)
            val safeRow = targetRow.coerceIn(0, (homeRows - dragged.spanRows).coerceAtLeast(0))
            val safeCol = targetCol.coerceIn(0, (gridCols - dragged.spanCols).coerceAtLeast(0))

            if (dragged.page == safePage && dragged.row == safeRow && dragged.col == safeCol) {
                return@edit
            }

            if (HomeGridMath.isAreaFree(items, safePage, safeRow, safeCol, dragged.spanCols, dragged.spanRows, gridCols, homeRows, ignoreId = dragged.id)) {
                val updated = items.map { item ->
                    if (item.id == dragged.id) repositionItem(item, safePage, safeRow, safeCol) else item
                }
                saveHomeItems(prefs, updated, maxOf(prefs[Keys.HOME_PAGE_COUNT] ?: 1, safePage + 1))
                return@edit
            }

            // Trata colisões para itens 1x1 (criar pasta, adicionar à pasta ou swap)
            if (dragged.spanCols == 1 && dragged.spanRows == 1) {
                val occupant = HomeGridMath.itemAtCell(items, safePage, safeRow, safeCol, ignoreId = dragged.id)
                when {
                    dragged is PlacedApp && occupant is PlacedApp -> {
                        val merged = PlacedFolder(
                            id = UUID.randomUUID().toString(),
                            page = safePage,
                            row = safeRow,
                            col = safeCol,
                            name = "Pasta",
                            appKeys = listOf(occupant.componentKey, dragged.componentKey).distinct(),
                        )
                        val updated = items.filterNot { it.id == dragged.id || it.id == occupant.id } + merged
                        saveHomeItems(prefs, updated, maxOf(prefs[Keys.HOME_PAGE_COUNT] ?: 1, safePage + 1))
                    }

                    dragged is PlacedApp && occupant is PlacedFolder -> {
                        val updated = items.filterNot { it.id == dragged.id }.map { item ->
                            if (item.id == occupant.id && item is PlacedFolder) {
                                item.copy(appKeys = (item.appKeys + dragged.componentKey).distinct())
                            } else {
                                item
                            }
                        }
                        saveHomeItems(prefs, updated, maxOf(prefs[Keys.HOME_PAGE_COUNT] ?: 1, safePage + 1))
                    }

                    occupant != null && occupant.spanCols == 1 && occupant.spanRows == 1 -> {
                        val updated = items.map { item ->
                            when (item.id) {
                                dragged.id -> repositionItem(item, safePage, safeRow, safeCol)
                                occupant.id -> repositionItem(item, dragged.page, dragged.row, dragged.col)
                                else -> item
                            }
                        }
                        saveHomeItems(prefs, updated, maxOf(prefs[Keys.HOME_PAGE_COUNT] ?: 1, safePage + 1))
                    }
                }
            }
        }
    }

    /**
     * Solta um app arrastado diretamente da Gaveta de Apps sobre a Home.
     */
    suspend fun dropDrawerAppOnHome(
        componentKey: String,
        targetPage: Int,
        targetRow: Int,
        targetCol: Int,
    ) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).toMutableList()
            val pageCount = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val safePage = targetPage.coerceIn(0, MAX_HOME_PAGES - 1)
            val safeRow = targetRow.coerceIn(0, homeRows - 1)
            val safeCol = targetCol.coerceIn(0, gridCols - 1)

            val occupant = HomeGridMath.itemAtCell(items, safePage, safeRow, safeCol)
            when (occupant) {
                null -> {
                    items.add(
                        PlacedApp(
                            id = UUID.randomUUID().toString(),
                            page = safePage,
                            row = safeRow,
                            col = safeCol,
                            componentKey = componentKey,
                        ),
                    )
                    saveHomeItems(prefs, items, maxOf(pageCount, safePage + 1))
                }

                is PlacedApp -> {
                    if (occupant.componentKey != componentKey) {
                        val folder = PlacedFolder(
                            id = UUID.randomUUID().toString(),
                            page = safePage,
                            row = safeRow,
                            col = safeCol,
                            name = "Pasta",
                            appKeys = listOf(occupant.componentKey, componentKey),
                        )
                        val updated = items.filterNot { it.id == occupant.id } + folder
                        saveHomeItems(prefs, updated, maxOf(pageCount, safePage + 1))
                    }
                }

                is PlacedFolder -> {
                    val updated = items.map { item ->
                        if (item.id == occupant.id && item is PlacedFolder) {
                            item.copy(appKeys = (item.appKeys + componentKey).distinct())
                        } else {
                            item
                        }
                    }
                    saveHomeItems(prefs, updated, maxOf(pageCount, safePage + 1))
                }

                is PlacedWidgetStack -> {
                    val slot = HomeGridMath.findFirstFreeSlot(
                        items = items,
                        preferredPage = safePage,
                        spanCols = 1,
                        spanRows = 1,
                        gridCols = gridCols,
                        gridRows = homeRows,
                        pageCount = maxOf(pageCount, safePage + 1),
                    )
                    items.add(
                        PlacedApp(
                            id = UUID.randomUUID().toString(),
                            page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                            row = slot.row,
                            col = slot.col,
                            componentKey = componentKey,
                        ),
                    )
                    saveHomeItems(prefs, items, maxOf(pageCount, slot.page + 1))
                }
            }
        }
    }

    // --- Pastas na Home ---

    suspend fun createHomeFolder(name: String, initialAppKeys: List<String>, preferredPage: Int = 0) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).toMutableList()
            val pageCount = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val slot = HomeGridMath.findFirstFreeSlot(
                items = items,
                preferredPage = preferredPage,
                spanCols = 1,
                spanRows = 1,
                gridCols = gridCols,
                gridRows = homeRows,
                pageCount = pageCount,
            )
            items.add(
                PlacedFolder(
                    id = UUID.randomUUID().toString(),
                    page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                    row = slot.row,
                    col = slot.col,
                    name = name.trim().ifEmpty { "Pasta" },
                    appKeys = initialAppKeys.distinct(),
                ),
            )
            saveHomeItems(prefs, items, maxOf(pageCount, slot.page + 1))
        }
    }

    suspend fun renameHomeFolder(folderId: String, newName: String) {
        updateHomeFolder(folderId) { it.copy(name = newName.trim().ifEmpty { "Pasta" }) }
    }

    suspend fun addAppToHomeFolder(folderId: String, componentKey: String) {
        updateHomeFolder(folderId) { it.copy(appKeys = (it.appKeys + componentKey).distinct()) }
    }

    suspend fun removeAppFromHomeFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).mapNotNull { item ->
                if (item is PlacedFolder && item.id == folderId) {
                    val remaining = item.appKeys.filterNot { it == componentKey }
                    if (remaining.isEmpty()) null else item.copy(appKeys = remaining)
                } else {
                    item
                }
            }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    private suspend fun updateHomeFolder(folderId: String, transform: (PlacedFolder) -> PlacedFolder) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).map { item ->
                if (item is PlacedFolder && item.id == folderId) transform(item) else item
            }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    // --- Pilhas de Widgets (Widget Stacks) ---

    suspend fun addWidgetStack(
        appWidgetId: Int,
        spanCols: Int,
        spanRows: Int,
        preferredPage: Int = 0,
    ) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).toMutableList()
            val pageCount = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)
            val safeCols = spanCols.coerceIn(1, gridCols)
            val safeRows = spanRows.coerceIn(1, homeRows)

            val slot = HomeGridMath.findFirstFreeSlot(
                items = items,
                preferredPage = preferredPage,
                spanCols = safeCols,
                spanRows = safeRows,
                gridCols = gridCols,
                gridRows = homeRows,
                pageCount = pageCount,
            )
            items.add(
                PlacedWidgetStack(
                    id = UUID.randomUUID().toString(),
                    page = slot.page.coerceAtMost(MAX_HOME_PAGES - 1),
                    row = slot.row,
                    col = slot.col,
                    spanCols = safeCols,
                    spanRows = safeRows,
                    widgetIds = listOf(appWidgetId),
                ),
            )
            saveHomeItems(prefs, items, maxOf(pageCount, slot.page + 1))
        }
    }

    suspend fun addWidgetToStack(stackId: String, appWidgetId: Int) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).map { item ->
                if (item is PlacedWidgetStack && item.id == stackId) {
                    item.copy(widgetIds = (item.widgetIds + appWidgetId).distinct())
                } else {
                    item
                }
            }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    suspend fun removeWidgetFromStack(stackId: String, appWidgetId: Int) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows).mapNotNull { item ->
                if (item is PlacedWidgetStack && item.id == stackId) {
                    val remaining = item.widgetIds.filterNot { it == appWidgetId }
                    if (remaining.isEmpty()) null else item.copy(widgetIds = remaining)
                } else {
                    item
                }
            }
            saveHomeItems(prefs, items, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    suspend fun resizeWidgetStack(stackId: String, deltaCols: Int, deltaRows: Int) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows)
            val stack = items.firstOrNull { it.id == stackId } as? PlacedWidgetStack ?: return@edit

            val newCols = (stack.spanCols + deltaCols).coerceIn(1, gridCols)
            val newRows = (stack.spanRows + deltaRows).coerceIn(1, homeRows)
            val newCol = stack.col.coerceAtMost(gridCols - newCols)
            val newRow = stack.row.coerceAtMost(homeRows - newRows)

            if (!HomeGridMath.isAreaFree(items, stack.page, newRow, newCol, newCols, newRows, gridCols, homeRows, ignoreId = stack.id)) {
                return@edit
            }

            val updated = items.map { item ->
                if (item.id == stackId && item is PlacedWidgetStack) {
                    item.copy(row = newRow, col = newCol, spanCols = newCols, spanRows = newRows)
                } else {
                    item
                }
            }
            saveHomeItems(prefs, updated, prefs[Keys.HOME_PAGE_COUNT] ?: 1)
        }
    }

    suspend fun moveWidgetStack(stackId: String, deltaPage: Int, deltaRow: Int, deltaCol: Int) {
        dataStore.edit { prefs ->
            val gridCols = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5)
            val homeRows = (prefs[Keys.HOME_ROWS] ?: 5).coerceIn(4, 6)
            val items = resolveHomeItems(prefs, gridCols, homeRows)
            val stack = items.firstOrNull { it.id == stackId } as? PlacedWidgetStack ?: return@edit
            val pageCount = (prefs[Keys.HOME_PAGE_COUNT] ?: 1).coerceIn(1, MAX_HOME_PAGES)

            val targetPage = (stack.page + deltaPage).coerceIn(0, MAX_HOME_PAGES - 1)
            if (deltaPage != 0) {
                val slot = HomeGridMath.findFirstFreeSlot(
                    items = items,
                    preferredPage = targetPage,
                    spanCols = stack.spanCols,
                    spanRows = stack.spanRows,
                    gridCols = gridCols,
                    gridRows = homeRows,
                    pageCount = maxOf(pageCount, targetPage + 1),
                    ignoreId = stack.id,
                )
                val updated = items.map { item ->
                    if (item.id == stackId && item is PlacedWidgetStack) {
                        item.copy(page = slot.page, row = slot.row, col = slot.col)
                    } else {
                        item
                    }
                }
                saveHomeItems(prefs, updated, maxOf(pageCount, slot.page + 1))
                return@edit
            }

            val newRow = (stack.row + deltaRow).coerceIn(0, (homeRows - stack.spanRows).coerceAtLeast(0))
            val newCol = (stack.col + deltaCol).coerceIn(0, (gridCols - stack.spanCols).coerceAtLeast(0))
            if (!HomeGridMath.isAreaFree(items, stack.page, newRow, newCol, stack.spanCols, stack.spanRows, gridCols, homeRows, ignoreId = stack.id)) {
                return@edit
            }
            val updated = items.map { item ->
                if (item.id == stackId && item is PlacedWidgetStack) {
                    item.copy(row = newRow, col = newCol)
                } else {
                    item
                }
            }
            saveHomeItems(prefs, updated, pageCount)
        }
    }

    // --- Pastas e Ordem Personalizada na Gaveta de Apps ---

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
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).map { f ->
                if (f.id == folderId) f.copy(name = newName.trim().ifEmpty { "Pasta" }) else f
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun addAppToDrawerFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).map { f ->
                if (f.id == folderId) f.copy(appKeys = (f.appKeys + componentKey).distinct()) else f
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun removeAppFromDrawerFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON]).mapNotNull { f ->
                if (f.id != folderId) {
                    f
                } else {
                    val remaining = f.appKeys.filterNot { it == componentKey }
                    if (remaining.isEmpty()) null else f.copy(appKeys = remaining)
                }
            }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)
        }
    }

    suspend fun deleteDrawerFolder(folderId: String) {
        dataStore.edit { prefs ->
            val folders = parseDrawerFolders(prefs[Keys.DRAWER_FOLDERS_JSON])
                .filterNot { it.id == folderId }
            prefs[Keys.DRAWER_FOLDERS_JSON] = encodeDrawerFolders(folders)

            val order = parseStringList(prefs[Keys.DRAWER_CUSTOM_ORDER_JSON])
                .filterNot { it == "folder:$folderId" }
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(order)
        }
    }

    suspend fun moveDrawerItemInCustomOrder(entryId: String, delta: Int, currentOrderIds: List<String>) {
        dataStore.edit { prefs ->
            val list = currentOrderIds.toMutableList()
            val idx = list.indexOf(entryId)
            if (idx >= 0) {
                val target = (idx + delta).coerceIn(0, list.lastIndex)
                if (target != idx) {
                    val item = list.removeAt(idx)
                    list.add(target, item)
                }
            }
            prefs[Keys.DRAWER_CUSTOM_ORDER_JSON] = encodeStringList(list)
            prefs[Keys.DRAWER_SORT_MODE] = DrawerSortMode.CUSTOM.name
        }
    }

    // --- Helpers internos e migração da v1.0.0 ---

    private fun saveHomeItems(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        items: List<HomeItem>,
        pageCount: Int,
    ) {
        prefs[Keys.HOME_ITEMS_JSON] = encodeHomeItems(items)
        val maxPageUsed = (items.maxOfOrNull { it.page } ?: 0) + 1
        prefs[Keys.HOME_PAGE_COUNT] = maxOf(pageCount, maxPageUsed).coerceIn(1, MAX_HOME_PAGES)
    }

    private fun repositionItem(item: HomeItem, page: Int, row: Int, col: Int): HomeItem = when (item) {
        is PlacedApp -> item.copy(page = page, row = row, col = col)
        is PlacedFolder -> item.copy(page = page, row = row, col = col)
        is PlacedWidgetStack -> item.copy(page = page, row = row, col = col)
    }

    private fun shiftItemPage(item: HomeItem, newPage: Int): HomeItem = when (item) {
        is PlacedApp -> item.copy(page = newPage)
        is PlacedFolder -> item.copy(page = newPage)
        is PlacedWidgetStack -> item.copy(page = newPage)
    }

    private fun resolveHomeItems(prefs: Preferences, gridCols: Int, homeRows: Int): List<HomeItem> {
        val raw = prefs[Keys.HOME_ITEMS_JSON]
        if (raw != null) {
            return parseHomeItems(raw)
        }
        return migrateLegacyV1Layout(prefs, gridCols, homeRows)
    }

    private fun migrateLegacyV1Layout(prefs: Preferences, gridCols: Int, homeRows: Int): List<HomeItem> {
        val migrated = mutableListOf<HomeItem>()
        var pageCount = 1

        // 1. Widgets legados
        val legacyWidgetsJson = prefs[Keys.LEGACY_WIDGETS_JSON]
        if (!legacyWidgetsJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(legacyWidgetsJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    if (id >= 0) {
                        val heightDp = obj.optInt("heightDp", 180)
                        val spanRows = ((heightDp + 40) / 90).coerceIn(1, homeRows)
                        val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, gridCols, spanRows, gridCols, homeRows, pageCount)
                        pageCount = maxOf(pageCount, slot.page + 1)
                        migrated.add(
                            PlacedWidgetStack(
                                id = UUID.randomUUID().toString(),
                                page = slot.page,
                                row = slot.row,
                                col = slot.col,
                                spanCols = gridCols,
                                spanRows = spanRows,
                                widgetIds = listOf(id),
                            ),
                        )
                    }
                }
            }
        }

        // 2. Pastas legadas
        val legacyFoldersJson = prefs[Keys.LEGACY_FOLDERS_JSON]
        if (!legacyFoldersJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(legacyFoldersJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val name = obj.optString("name", "Pasta")
                    val appsArr = obj.optJSONArray("apps") ?: JSONArray()
                    val apps = List(appsArr.length()) { idx -> appsArr.optString(idx) }.filter { it.isNotBlank() }
                    val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, 1, 1, gridCols, homeRows, pageCount)
                    pageCount = maxOf(pageCount, slot.page + 1)
                    migrated.add(PlacedFolder(id, slot.page, slot.row, slot.col, name, apps))
                }
            }
        }

        // 3. Apps da Home legados
        val legacyApps = parseStringList(prefs[Keys.LEGACY_HOME_APPS_JSON])
        for (key in legacyApps) {
            val slot = HomeGridMath.findFirstFreeSlot(migrated, 0, 1, 1, gridCols, homeRows, pageCount)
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
                    val type = obj.optString("type")
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val page = obj.optInt("page", 0).coerceIn(0, MAX_HOME_PAGES - 1)
                    val row = obj.optInt("row", 0).coerceAtLeast(0)
                    val col = obj.optInt("col", 0).coerceAtLeast(0)

                    when (type) {
                        "app" -> {
                            val key = obj.optString("key")
                            if (key.isNotBlank()) add(PlacedApp(id, page, row, col, key))
                        }

                        "folder" -> {
                            val name = obj.optString("name", "Pasta")
                            val appsArr = obj.optJSONArray("apps") ?: JSONArray()
                            val apps = List(appsArr.length()) { idx -> appsArr.optString(idx) }
                                .filter { it.isNotBlank() }
                            add(PlacedFolder(id, page, row, col, name, apps))
                        }

                        "widget" -> {
                            val spanCols = obj.optInt("spanCols", 4).coerceIn(1, 5)
                            val spanRows = obj.optInt("spanRows", 2).coerceIn(1, 6)
                            val idsArr = obj.optJSONArray("widgetIds") ?: JSONArray()
                            val wIds = buildList {
                                for (k in 0 until idsArr.length()) {
                                    val wId = idsArr.optInt(k, -1)
                                    if (wId >= 0) add(wId)
                                }
                            }
                            if (wIds.isNotEmpty()) {
                                add(PlacedWidgetStack(id, page, row, col, spanCols, spanRows, wIds))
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
                        val appsArr = JSONArray()
                        for (k in item.appKeys) appsArr.put(k)
                        put("apps", appsArr)
                    }

                    is PlacedWidgetStack -> {
                        put("type", "widget")
                        put("spanCols", item.spanCols)
                        put("spanRows", item.spanRows)
                        val idsArr = JSONArray()
                        for (wId in item.widgetIds) idsArr.put(wId)
                        put("widgetIds", idsArr)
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
                    val name = obj.optString("name", "Pasta")
                    val appsArr = obj.optJSONArray("apps") ?: JSONArray()
                    val apps = List(appsArr.length()) { idx -> appsArr.optString(idx) }
                        .filter { it.isNotBlank() }
                    add(DrawerFolder(id = id, name = name, appKeys = apps))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDrawerFolders(folders: List<DrawerFolder>): String {
        val arr = JSONArray()
        for (folder in folders) {
            val appsArr = JSONArray()
            for (k in folder.appKeys) appsArr.put(k)
            arr.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("apps", appsArr)
                },
            )
        }
        return arr.toString()
    }

    private fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { index -> arr.optString(index) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        for (item in list) arr.put(item)
        return arr.toString()
    }

    companion object {
        const val MAX_DOCK_APPS = 5
        const val MAX_HOME_PAGES = 7
    }
}
