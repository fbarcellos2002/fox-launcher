package com.fbarcellos.foxlauncher.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.fbarcellos.foxlauncher.R

/**
 * Widget nativo de Relógio & Data do Fox Launcher baseado em TextClock:
 * - Zero código em segundo plano (o sistema atualiza o TextClock nativamente).
 * - Pode ser adicionado, movido, empilhado, redimensionado pelas bordas e removido como qualquer widget.
 */
class FoxClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_fox_clock)
            views.setOnClickPendingIntent(R.id.fox_clock_root, pendingIntent)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
