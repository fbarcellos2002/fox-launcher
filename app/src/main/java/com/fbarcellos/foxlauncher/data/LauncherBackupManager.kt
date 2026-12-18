package com.fbarcellos.foxlauncher.data

import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import com.fbarcellos.foxlauncher.data.model.HomeItem
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.HomeSwipeDownAction
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.NoteTask
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.TaskList
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class LauncherBackupPayload(
    val settings: LauncherSettings,
    val layout: HomeLayoutState,
)

data class BackupImportSummary(
    val homeItemsRestored: Int,
    val notesRestored: Int,
    val taskListsRestored: Int,
)

/**
 * Exporta e restaura todo o perfil do Fox Launcher (configurações, páginas da Home,
 * pastas, Dock, nomes personalizados de apps, apps ocultos, notas e listas de tarefas)
 * em um único arquivo JSON legível e versionado.
 */
object LauncherBackupManager {

    private const val CURRENT_SCHEMA_VERSION = 1

    fun suggestedFileName(): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "FoxLauncher-backup-$stamp.json"
    }

    fun encodeBackup(settings: LauncherSettings, layout: HomeLayoutState): String {
        val root = JSONObject().apply {
            put("app", "FoxLauncher")
            put("schemaVersion", CURRENT_SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAt", System.currentTimeMillis())

            put(
                "settings",
                JSONObject().apply {
                    put("drawerMode", settings.drawerMode.name)
                    put("searchBarPosition", settings.searchBarPosition.name)
                    put("drawerSortMode", settings.drawerSortMode.name)
                    put("showAlphabetIndex", settings.showAlphabetIndex)
                    put("themeMode", settings.themeMode.name)
                    put("colorSource", settings.colorSource.name)
                    put("iconPackPackage", settings.iconPackPackage)
                    put("iconScalePercent", settings.iconScalePercent)
                    put("badgeStyle", settings.badgeStyle.name)
                    put("gridColumns", settings.gridColumns)
                    put("homeRows", settings.homeRows)
                    put("drawerRows", settings.drawerRows)
                    put("enableBlur", settings.enableBlur)
                    put("showAppLabelsOnHome", settings.showAppLabelsOnHome)
                    put("leftPageMode", settings.leftPageMode.name)
                    put("compatibilityProfile", settings.compatibilityProfile.name)
                    put("lockHomeLayout", settings.lockHomeLayout)
                    put("homeSwipeDownAction", settings.homeSwipeDownAction.name)
                    put("folderStyle", settings.folderStyle.name)
                    put("showRecentAppsInDrawer", settings.showRecentAppsInDrawer)
                    put("lockHiddenApps", settings.lockHiddenApps)
                    put("autoCheckUpdates", settings.autoCheckUpdates)
                },
            )

            put(
                "layout",
                JSONObject().apply {
                    put("pageCount", layout.pageCount)
                    put("defaultHomePageIndex", layout.defaultHomePageIndex)
                    put("dockKeys", layout.dockKeys.toJsonArray())
                    put("hiddenKeys", layout.hiddenKeys.toList().toJsonArray())
                    put("drawerCustomOrder", layout.drawerCustomOrder.toJsonArray())
                    put(
                        "customAppLabels",
                        JSONObject().apply {
                            layout.customAppLabels.forEach { (k, v) -> put(k, v) }
                        },
                    )
                    put("homeItems", encodeBackupHomeItems(layout.homeItems))
                    put("drawerFolders", encodeDrawerFolders(layout.drawerFolders))
                    put("notes", encodeNotes(layout.notes))
                    put("taskLists", encodeTaskLists(layout.taskLists))
                },
            )
        }
        return root.toString(2)
    }

    fun decodeBackup(rawJson: String): Result<LauncherBackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        if (root.optString("app") != "FoxLauncher") {
            throw IllegalArgumentException("Arquivo não é um backup válido do Fox Launcher.")
        }
        val settingsObj = root.optJSONObject("settings")
            ?: throw IllegalArgumentException("Seção de configurações ausente no backup.")
        val layoutObj = root.optJSONObject("layout")
            ?: throw IllegalArgumentException("Seção de layout ausente no backup.")

        val settings = LauncherSettings(
            drawerMode = settingsObj.optEnum("drawerMode", DrawerMode.VERTICAL),
            searchBarPosition = settingsObj.optEnum("searchBarPosition", SearchBarPosition.BOTTOM),
            drawerSortMode = settingsObj.optEnum("drawerSortMode", DrawerSortMode.ALPHABETICAL),
            showAlphabetIndex = settingsObj.optBoolean("showAlphabetIndex", true),
            themeMode = settingsObj.optEnum("themeMode", ThemeMode.SYSTEM),
            colorSource = settingsObj.optEnum("colorSource", ColorSource.DYNAMIC_MATERIAL_YOU),
            iconPackPackage = settingsObj.optString("iconPackPackage", ""),
            iconScalePercent = settingsObj.optInt("iconScalePercent", 90).coerceIn(65, 115),
            badgeStyle = settingsObj.optEnum("badgeStyle", BadgeStyle.COUNT),
            gridColumns = settingsObj.optInt("gridColumns", 4).coerceIn(4, 6),
            homeRows = settingsObj.optInt("homeRows", 5).coerceIn(4, 7),
            drawerRows = settingsObj.optInt("drawerRows", 5).coerceIn(4, 7),
            enableBlur = settingsObj.optBoolean("enableBlur", true),
            showAppLabelsOnHome = settingsObj.optBoolean("showAppLabelsOnHome", true),
            leftPageMode = settingsObj.optEnum("leftPageMode", LeftPageMode.NOTES),
            compatibilityProfile = settingsObj.optEnum("compatibilityProfile", CompatibilityProfile.AUTO),
            lockHomeLayout = settingsObj.optBoolean("lockHomeLayout", false),
            homeSwipeDownAction = settingsObj.optEnum("homeSwipeDownAction", HomeSwipeDownAction.NOTIFICATIONS),
            folderStyle = settingsObj.optEnum("folderStyle", FolderStyle.TRANSLUCENT),
            showRecentAppsInDrawer = settingsObj.optBoolean("showRecentAppsInDrawer", true),
            lockHiddenApps = settingsObj.optBoolean("lockHiddenApps", false),
            autoCheckUpdates = settingsObj.optBoolean("autoCheckUpdates", true),
        )

        val pageCount = layoutObj.optInt("pageCount", 1).coerceIn(1, LauncherPreferences.MAX_HOME_PAGES)
        val defaultPage = layoutObj.optInt("defaultHomePageIndex", 0).coerceIn(0, pageCount - 1)
        val customLabels = LinkedHashMap<String, String>()
        layoutObj.optJSONObject("customAppLabels")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val label = obj.optString(key).trim()
                if (key.isNotBlank() && label.isNotBlank()) customLabels[key] = label
            }
        }

        val layout = HomeLayoutState(
            pageCount = pageCount,
            defaultHomePageIndex = defaultPage,
            dockKeys = layoutObj.optJSONArray("dockKeys").toStringList().take(LauncherPreferences.MAX_DOCK_APPS),
            homeItems = decodeBackupHomeItems(layoutObj.optJSONArray("homeItems")),
            drawerFolders = decodeDrawerFolders(layoutObj.optJSONArray("drawerFolders")),
            drawerCustomOrder = layoutObj.optJSONArray("drawerCustomOrder").toStringList(),
            notes = decodeNotes(layoutObj.optJSONArray("notes")),
            taskLists = decodeTaskLists(layoutObj.optJSONArray("taskLists")),
            hiddenKeys = layoutObj.optJSONArray("hiddenKeys").toStringList().toSet(),
            customAppLabels = customLabels,
            initialized = true,
        )

        LauncherBackupPayload(settings = settings, layout = layout)
    }

    private fun encodeBackupHomeItems(items: List<HomeItem>): JSONArray {
        val arr = JSONArray()
        for (item in items) {
            when (item) {
                is PlacedApp -> arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("type", "app")
                        put("page", item.page)
                        put("row", item.row)
                        put("col", item.col)
                        put("key", item.componentKey)
                    },
                )
                is PlacedFolder -> arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("type", "folder")
                        put("page", item.page)
                        put("row", item.row)
                        put("col", item.col)
                        put("name", item.name)
                        put("apps", item.appKeys.toJsonArray())
                    },
                )
                else -> Unit // AppWidgetIds pertencem ao host do aparelho local
            }
        }
        return arr
    }

    private fun decodeBackupHomeItems(arr: JSONArray?): List<HomeItem> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val page = obj.optInt("page", 0).coerceIn(LauncherPreferences.MIN_HOME_PAGE, LauncherPreferences.MAX_HOME_PAGES - 1)
                val row = obj.optInt("row", 0).coerceAtLeast(0)
                val col = obj.optInt("col", 0).coerceAtLeast(0)
                when (obj.optString("type")) {
                    "app" -> obj.optString("key").takeIf { it.isNotBlank() }?.let {
                        add(PlacedApp(id, page, row, col, it))
                    }
                    "folder" -> add(
                        PlacedFolder(
                            id = id,
                            page = page,
                            row = row,
                            col = col,
                            name = obj.optString("name", "Pasta"),
                            appKeys = obj.optJSONArray("apps").toStringList(),
                        ),
                    )
                }
            }
        }
    }

    private fun encodeDrawerFolders(folders: List<DrawerFolder>): JSONArray {
        val arr = JSONArray()
        folders.forEach { folder ->
            arr.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("apps", folder.appKeys.toJsonArray())
                },
            )
        }
        return arr
    }

    private fun decodeDrawerFolders(arr: JSONArray?): List<DrawerFolder> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                add(DrawerFolder(id, obj.optString("name", "Pasta"), obj.optJSONArray("apps").toStringList()))
            }
        }
    }

    private fun encodeNotes(notes: List<QuickNote>): JSONArray {
        val arr = JSONArray()
        notes.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("updatedAt", note.updatedAt)
                    put("pinned", note.pinned)
                },
            )
        }
        return arr
    }

    private fun decodeNotes(arr: JSONArray?): List<QuickNote> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                add(
                    QuickNote(
                        id = id,
                        title = obj.optString("title", ""),
                        content = obj.optString("content", ""),
                        tasks = emptyList(),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        pinned = obj.optBoolean("pinned", false),
                    ),
                )
            }
        }
    }

    private fun encodeTaskLists(lists: List<TaskList>): JSONArray {
        val arr = JSONArray()
        lists.forEach { list ->
            val tasksArr = JSONArray()
            list.tasks.forEach { task ->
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
        return arr
    }

    private fun decodeTaskLists(arr: JSONArray?): List<TaskList> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val tasksArr = obj.optJSONArray("tasks")
                val tasks = buildList {
                    if (tasksArr != null) {
                        for (k in 0 until tasksArr.length()) {
                            val t = tasksArr.optJSONObject(k) ?: continue
                            val text = t.optString("text")
                            if (text.isNotBlank()) {
                                add(
                                    NoteTask(
                                        id = t.optString("id").ifBlank { UUID.randomUUID().toString() },
                                        text = text,
                                        done = t.optBoolean("done", false),
                                    ),
                                )
                            }
                        }
                    }
                }
                add(
                    TaskList(
                        id = id,
                        title = obj.optString("title", ""),
                        tasks = tasks,
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        pinned = obj.optBoolean("pinned", false),
                    ),
                )
            }
        }
    }

    private inline fun <reified T : Enum<T>> JSONObject.optEnum(key: String, fallback: T): T {
        val raw = optString(key)
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    private fun List<String>.toJsonArray(): JSONArray = JSONArray().apply { forEach { put(it) } }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { optString(it) }.filter { it.isNotBlank() }
    }
}
