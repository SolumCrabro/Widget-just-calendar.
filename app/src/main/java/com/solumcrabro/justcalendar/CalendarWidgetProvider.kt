package com.solumcrabro.justcalendar

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CalendarWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarGlanceWidget()

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        fun updateAll(context: Context) {
            val appContext = context.applicationContext
            scope.launch {
                runCatching {
                    CalendarGlanceWidget().updateAll(appContext)
                }
            }
        }
    }
}
