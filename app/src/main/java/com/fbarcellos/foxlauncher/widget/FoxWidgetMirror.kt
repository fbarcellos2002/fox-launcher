package com.fbarcellos.foxlauncher.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.HomeLayoutState
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.NoteTask
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.TaskList
import org.json.JSONArray
import org.json.JSONObject

data class WidgetMirrorSnapshot(
    val accentColorInt: Int,
    val taskListId: String?,
    val taskListTitle: String,
    val tasks: List<NoteTask>,
    val totalTaskCount: Int,
    val doneTaskCount: Int,
    val pinnedNoteTitle: String,
    val pinnedNotePreview: String,
)

/**
 * Espelho ultraleve em SharedPreferences para os Widgets nativos do Fox Launcher:
 * permite renderizar RemoteViews instantaneamente sem abrir DataStore na main thread
 * e sem nenhum serviço em segundo plano.
 */
object FoxWidgetMirror {

    private const val PREFS_NAME = "fox_widget_mirror"
    private const val KEY_ACCENT = "accent_color"
    private const val KEY_LIST_ID = "list_id"
    private const val KEY_LIST_TITLE = "list_title"
    private const val KEY_TASKS_JSON = "tasks_json"
    private const val KEY_TOTAL_TASKS = "total_tasks"
    private const val KEY_DONE_TASKS = "done_tasks"
    private const val KEY_NOTE_TITLE = "note_title"
    private const val KEY_NOTE_PREVIEW = "note_preview"

    fun resolveAccentColor(context: Context, colorSource: ColorSource): Int {
        return when (colorSource) {
            ColorSource.FOX_ORANGE -> Color.parseColor("#FF7A2F")
            ColorSource.AMORZINHO_BLUE -> Color.parseColor("#38BDF8")
            ColorSource.CRIMSON_MONO -> Color.parseColor("#EF4444")
            ColorSource.DYNAMIC_MATERIAL_YOU -> runCatching {
                context.getColor(android.R.color.system_accent1_300)
            }.getOrDefault(Color.parseColor("#FF7A2F"))
        }
    }

    fun syncAndNotifyWidgets(
        context: Context,
        settings: LauncherSettings,
        layout: HomeLayoutState,
    ) {
        val appContext = context.applicationContext
        val accent = resolveAccentColor(appContext, settings.colorSource)

        val chosenList = pickFeaturedTaskList(layout.taskLists)
        val chosenNote = pickFeaturedNote(layout.notes)

        val tasksArray = JSONArray()
        chosenList?.tasks?.take(5)?.forEach { t ->
            tasksArray.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("done", t.done)
                },
            )
        }

        val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putInt(KEY_ACCENT, accent)
            .putString(KEY_LIST_ID, chosenList?.id ?: "")
            .putString(KEY_LIST_TITLE, chosenList?.title?.ifBlank { "Minhas tarefas" } ?: "")
            .putString(KEY_TASKS_JSON, tasksArray.toString())
            .putInt(KEY_TOTAL_TASKS, chosenList?.tasks?.size ?: 0)
            .putInt(KEY_DONE_TASKS, chosenList?.tasks?.count { it.done } ?: 0)
            .putString(KEY_NOTE_TITLE, chosenNote?.title?.ifBlank { "Nota fixada" } ?: "")
            .putString(KEY_NOTE_PREVIEW, chosenNote?.content?.trim()?.take(260) ?: "")
            .apply()

        refreshAllFoxWidgets(appContext)
    }

    fun readSnapshot(context: Context): WidgetMirrorSnapshot {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val accent = sp.getInt(KEY_ACCENT, Color.parseColor("#FF7A2F"))
        val listId = sp.getString(KEY_LIST_ID, "").orEmpty().ifBlank { null }
        val listTitle = sp.getString(KEY_LIST_TITLE, "").orEmpty()
        val rawTasks = sp.getString(KEY_TASKS_JSON, "").orEmpty()
        val tasks = runCatching {
            val arr = JSONArray(rawTasks)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val text = obj.optString("text")
                    if (id.isNotBlank() && text.isNotBlank()) {
                        add(NoteTask(id = id, text = text, done = obj.optBoolean("done", false)))
                    }
                }
            }
        }.getOrDefault(emptyList())

        return WidgetMirrorSnapshot(
            accentColorInt = accent,
            taskListId = listId,
            taskListTitle = listTitle,
            tasks = tasks,
            totalTaskCount = sp.getInt(KEY_TOTAL_TASKS, tasks.size),
            doneTaskCount = sp.getInt(KEY_DONE_TASKS, tasks.count { it.done }),
            pinnedNoteTitle = sp.getString(KEY_NOTE_TITLE, "").orEmpty(),
            pinnedNotePreview = sp.getString(KEY_NOTE_PREVIEW, "").orEmpty(),
        )
    }

    fun refreshAllFoxWidgets(context: Context) {
        val appContext = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appContext) ?: return

        val notesIds = mgr.getAppWidgetIds(ComponentName(appContext, FoxNotesTasksWidgetProvider::class.java))
        if (notesIds.isNotEmpty()) {
            FoxNotesTasksWidgetProvider.updateWidgets(appContext, mgr, notesIds)
        }
        val heroIds = mgr.getAppWidgetIds(ComponentName(appContext, FoxHeroClockWidgetProvider::class.java))
        if (heroIds.isNotEmpty()) {
            FoxHeroClockWidgetProvider.updateWidgets(appContext, mgr, heroIds)
        }
    }

    private fun pickFeaturedTaskList(lists: List<TaskList>): TaskList? {
        if (lists.isEmpty()) return null
        val sorted = lists.sortedWith(compareByDescending<TaskList> { it.pinned }.thenByDescending { it.updatedAt })
        return sorted.firstOrNull { it.tasks.isNotEmpty() } ?: sorted.firstOrNull()
    }

    private fun pickFeaturedNote(notes: List<QuickNote>): QuickNote? {
        if (notes.isEmpty()) return null
        val sorted = notes.sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.updatedAt })
        return sorted.firstOrNull { it.title.isNotBlank() || it.content.isNotBlank() } ?: sorted.firstOrNull()
    }
}
