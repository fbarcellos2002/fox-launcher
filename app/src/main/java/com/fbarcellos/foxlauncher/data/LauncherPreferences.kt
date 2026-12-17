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
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.FolderItem
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import com.fbarcellos.foxlauncher.data.model.WidgetEntry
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
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val DRAWER_ROWS = intPreferencesKey("drawer_rows")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val ENABLE_BLUR = booleanPreferencesKey("enable_blur")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")

        val DOCK_APPS_JSON = stringPreferencesKey("dock_apps_json")
        val HOME_APPS_JSON = stringPreferencesKey("home_apps_json")
        val FOLDERS_JSON = stringPreferencesKey("folders_json")
        val WIDGETS_JSON = stringPreferencesKey("widgets_json")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val INITIALIZED = booleanPreferencesKey("layout_initialized")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
    }

    val settingsFlow: Flow<LauncherSettings> = dataStore.data.map { prefs ->
        LauncherSettings(
            drawerMode = prefs[Keys.DRAWER_MODE]
                ?.let { runCatching { DrawerMode.valueOf(it) }.getOrNull() }
                ?: DrawerMode.VERTICAL,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            colorSource = prefs[Keys.COLOR_SOURCE]
                ?.let { runCatching { ColorSource.valueOf(it) }.getOrNull() }
                ?: ColorSource.DYNAMIC_MATERIAL_YOU,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 4).coerceIn(4, 5),
            drawerRows = (prefs[Keys.DRAWER_ROWS] ?: 5).coerceIn(4, 6),
            showClock = prefs[Keys.SHOW_CLOCK] ?: true,
            enableBlur = prefs[Keys.ENABLE_BLUR] ?: true,
            showAppLabelsOnHome = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
        )
    }

    val layoutFlow: Flow<HomeLayoutState> = dataStore.data.map { prefs ->
        HomeLayoutState(
            dockKeys = parseStringList(prefs[Keys.DOCK_APPS_JSON]),
            homeAppKeys = parseStringList(prefs[Keys.HOME_APPS_JSON]),
            folders = parseFolders(prefs[Keys.FOLDERS_JSON]),
            widgets = parseWidgets(prefs[Keys.WIDGETS_JSON]),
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

    suspend fun setDrawerMode(mode: DrawerMode) {
        dataStore.edit { it[Keys.DRAWER_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorSource(source: ColorSource) {
        dataStore.edit { it[Keys.COLOR_SOURCE] = source.name }
    }

    suspend fun setGridColumns(columns: Int) {
        dataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(4, 5) }
    }

    suspend fun setDrawerRows(rows: Int) {
        dataStore.edit { it[Keys.DRAWER_ROWS] = rows.coerceIn(4, 6) }
    }

    suspend fun setShowClock(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_CLOCK] = show }
    }

    suspend fun setEnableBlur(enable: Boolean) {
        dataStore.edit { it[Keys.ENABLE_BLUR] = enable }
    }

    suspend fun setShowAppLabelsOnHome(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_HOME_LABELS] = show }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setLastUpdateCheck(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs }
    }

    suspend fun addAppToHome(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.HOME_APPS_JSON]).toMutableList()
            if (!list.contains(componentKey)) {
                list.add(componentKey)
                prefs[Keys.HOME_APPS_JSON] = encodeStringList(list)
            }
        }
    }

    suspend fun removeAppFromHome(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.HOME_APPS_JSON]).filterNot { it == componentKey }
            prefs[Keys.HOME_APPS_JSON] = encodeStringList(list)
        }
    }

    suspend fun moveHomeApp(componentKey: String, delta: Int) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.HOME_APPS_JSON]).toMutableList()
            val index = list.indexOf(componentKey)
            if (index >= 0) {
                val target = (index + delta).coerceIn(0, list.lastIndex)
                if (target != index) {
                    val item = list.removeAt(index)
                    list.add(target, item)
                    prefs[Keys.HOME_APPS_JSON] = encodeStringList(list)
                }
            }
        }
    }

    suspend fun toggleAppInDock(componentKey: String) {
        dataStore.edit { prefs ->
            val list = parseStringList(prefs[Keys.DOCK_APPS_JSON]).toMutableList()
            if (list.contains(componentKey)) {
                list.remove(componentKey)
            } else {
                if (list.size >= MAX_DOCK_APPS) {
                    list.removeAt(list.lastIndex)
                }
                list.add(componentKey)
            }
            prefs[Keys.DOCK_APPS_JSON] = encodeStringList(list)
        }
    }

    suspend fun setAppHidden(componentKey: String, hidden: Boolean) {
        dataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_APPS] ?: emptySet()).toMutableSet()
            if (hidden) current.add(componentKey) else current.remove(componentKey)
            prefs[Keys.HIDDEN_APPS] = current
        }
    }

    suspend fun createFolder(name: String, initialAppKeys: List<String>) {
        dataStore.edit { prefs ->
            val folders = parseFolders(prefs[Keys.FOLDERS_JSON]).toMutableList()
            folders.add(
                FolderItem(
                    id = UUID.randomUUID().toString(),
                    name = name.trim().ifEmpty { "Pasta" },
                    appKeys = initialAppKeys.distinct(),
                ),
            )
            prefs[Keys.FOLDERS_JSON] = encodeFolders(folders)
        }
    }

    suspend fun renameFolder(folderId: String, newName: String) {
        dataStore.edit { prefs ->
            val folders = parseFolders(prefs[Keys.FOLDERS_JSON]).map { folder ->
                if (folder.id == folderId) {
                    folder.copy(name = newName.trim().ifEmpty { "Pasta" })
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = encodeFolders(folders)
        }
    }

    suspend fun addAppToFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseFolders(prefs[Keys.FOLDERS_JSON]).map { folder ->
                if (folder.id == folderId && !folder.appKeys.contains(componentKey)) {
                    folder.copy(appKeys = folder.appKeys + componentKey)
                } else {
                    folder
                }
            }
            prefs[Keys.FOLDERS_JSON] = encodeFolders(folders)
        }
    }

    suspend fun removeAppFromFolder(folderId: String, componentKey: String) {
        dataStore.edit { prefs ->
            val folders = parseFolders(prefs[Keys.FOLDERS_JSON]).mapNotNull { folder ->
                if (folder.id != folderId) {
                    folder
                } else {
                    val remaining = folder.appKeys.filterNot { it == componentKey }
                    if (remaining.isEmpty()) null else folder.copy(appKeys = remaining)
                }
            }
            prefs[Keys.FOLDERS_JSON] = encodeFolders(folders)
        }
    }

    suspend fun deleteFolder(folderId: String) {
        dataStore.edit { prefs ->
            val folders = parseFolders(prefs[Keys.FOLDERS_JSON]).filterNot { it.id == folderId }
            prefs[Keys.FOLDERS_JSON] = encodeFolders(folders)
        }
    }

    suspend fun addWidget(appWidgetId: Int, heightDp: Int = 180) {
        dataStore.edit { prefs ->
            val widgets = parseWidgets(prefs[Keys.WIDGETS_JSON]).toMutableList()
            if (widgets.none { it.appWidgetId == appWidgetId }) {
                widgets.add(WidgetEntry(appWidgetId = appWidgetId, heightDp = heightDp.coerceIn(96, 460)))
                prefs[Keys.WIDGETS_JSON] = encodeWidgets(widgets)
            }
        }
    }

    suspend fun updateWidgetHeight(appWidgetId: Int, newHeightDp: Int) {
        dataStore.edit { prefs ->
            val widgets = parseWidgets(prefs[Keys.WIDGETS_JSON]).map { entry ->
                if (entry.appWidgetId == appWidgetId) {
                    entry.copy(heightDp = newHeightDp.coerceIn(96, 460))
                } else {
                    entry
                }
            }
            prefs[Keys.WIDGETS_JSON] = encodeWidgets(widgets)
        }
    }

    suspend fun removeWidget(appWidgetId: Int) {
        dataStore.edit { prefs ->
            val widgets = parseWidgets(prefs[Keys.WIDGETS_JSON]).filterNot { it.appWidgetId == appWidgetId }
            prefs[Keys.WIDGETS_JSON] = encodeWidgets(widgets)
        }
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

    private fun parseFolders(json: String?): List<FolderItem> {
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
                    add(FolderItem(id = id, name = name, appKeys = apps))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeFolders(folders: List<FolderItem>): String {
        val arr = JSONArray()
        for (folder in folders) {
            val appsArr = JSONArray()
            for (key in folder.appKeys) appsArr.put(key)
            val obj = JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("apps", appsArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseWidgets(json: String?): List<WidgetEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", -1)
                    if (id >= 0) {
                        val height = obj.optInt("heightDp", 180).coerceIn(96, 460)
                        add(WidgetEntry(appWidgetId = id, heightDp = height))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeWidgets(widgets: List<WidgetEntry>): String {
        val arr = JSONArray()
        for (entry in widgets) {
            val obj = JSONObject().apply {
                put("id", entry.appWidgetId)
                put("heightDp", entry.heightDp)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    companion object {
        const val MAX_DOCK_APPS = 5
    }
}
