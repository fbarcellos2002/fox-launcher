package com.fbarcellos.foxlauncher.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.fbarcellos.foxlauncher.MainActivity
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Widget nativo interativo de Notas & Tarefas do Fox Launcher:
 * - Mostra sua lista de tarefas fixada (ou nota fixada) combinando com a paleta ativa.
 * - Permite marcar/desmarcar tarefas direto da Tela Inicial com 0% de gasto em segundo plano.
 */
class FoxNotesTasksWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_TASK) {
            val listId = intent.getStringExtra(EXTRA_LIST_ID) ?: return
            val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = LauncherPreferences(context.applicationContext)
                    prefs.toggleTaskInList(listId, taskId)
                    val settings = prefs.settingsFlow.first()
                    val layout = prefs.layoutFlow.first()
                    FoxWidgetMirror.syncAndNotifyWidgets(context.applicationContext, settings, layout)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.fbarcellos.foxlauncher.widget.ACTION_TOGGLE_TASK"
        const val EXTRA_LIST_ID = "extra_list_id"
        const val EXTRA_TASK_ID = "extra_task_id"

        private val TASK_ROW_IDS = intArrayOf(
            R.id.fox_task_row_0,
            R.id.fox_task_row_1,
            R.id.fox_task_row_2,
            R.id.fox_task_row_3,
            R.id.fox_task_row_4,
        )

        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val snap = FoxWidgetMirror.readSnapshot(context)
            val hasTasks = snap.taskListId != null && snap.tasks.isNotEmpty()
            val openTarget = if (hasTasks) "tasks" else "notes"

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_SIDE_PANEL
                putExtra(MainActivity.EXTRA_SIDE_PANEL_TAB, openTarget)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val openPending = PendingIntent.getActivity(
                context,
                401,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_fox_notes_tasks)
                views.setTextColor(R.id.fox_notes_widget_title, snap.accentColorInt)
                views.setOnClickPendingIntent(R.id.fox_notes_widget_root, openPending)
                views.setOnClickPendingIntent(R.id.fox_notes_widget_header, openPending)

                if (hasTasks && snap.taskListId != null) {
                    views.setTextViewText(R.id.fox_notes_widget_title, snap.taskListTitle.ifBlank { "Tarefas" })
                    views.setTextViewText(R.id.fox_notes_widget_counter, "${snap.doneTaskCount}/${snap.totalTaskCount}")
                    views.setViewVisibility(R.id.fox_notes_widget_body, View.GONE)

                    for (idx in TASK_ROW_IDS.indices) {
                        val rowId = TASK_ROW_IDS[idx]
                        val task = snap.tasks.getOrNull(idx)
                        if (task != null) {
                            val prefix = if (task.done) "☑ " else "☐ "
                            views.setViewVisibility(rowId, View.VISIBLE)
                            views.setTextViewText(rowId, "$prefix${task.text}")
                            views.setTextColor(
                                rowId,
                                if (task.done) Color.parseColor("#8CFFFFFF") else Color.parseColor("#F5FFFFFF"),
                            )

                            val toggleIntent = Intent(context, FoxNotesTasksWidgetProvider::class.java).apply {
                                action = ACTION_TOGGLE_TASK
                                putExtra(EXTRA_LIST_ID, snap.taskListId)
                                putExtra(EXTRA_TASK_ID, task.id)
                            }
                            val togglePending = PendingIntent.getBroadcast(
                                context,
                                (widgetId * 10) + idx + 500,
                                toggleIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                            )
                            views.setOnClickPendingIntent(rowId, togglePending)
                        } else {
                            views.setViewVisibility(rowId, View.GONE)
                        }
                    }
                } else {
                    TASK_ROW_IDS.forEach { views.setViewVisibility(it, View.GONE) }
                    views.setViewVisibility(R.id.fox_notes_widget_body, View.VISIBLE)
                    views.setTextViewText(R.id.fox_notes_widget_counter, "")
                    if (snap.pinnedNoteTitle.isNotBlank() || snap.pinnedNotePreview.isNotBlank()) {
                        views.setTextViewText(R.id.fox_notes_widget_title, snap.pinnedNoteTitle.ifBlank { "Nota" })
                        views.setTextViewText(
                            R.id.fox_notes_widget_body,
                            snap.pinnedNotePreview.ifBlank { "Toque para editar esta nota." },
                        )
                    } else {
                        views.setTextViewText(R.id.fox_notes_widget_title, "Notas & Tarefas")
                        views.setTextViewText(
                            R.id.fox_notes_widget_body,
                            "Toque para criar notas ou listas de tarefas no Fox Launcher.",
                        )
                    }
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
