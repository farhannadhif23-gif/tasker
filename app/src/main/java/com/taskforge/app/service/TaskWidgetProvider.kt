package com.taskforge.app.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.taskforge.app.R
import com.taskforge.app.TaskForgeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as TaskForgeApp
                val allTasks = app.container.repository.getAllTasks()
                val firstTask = allTasks.firstOrNull { it.isFavorite } ?: allTasks.firstOrNull()
                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_task_shortcut)
                    views.setTextViewText(
                        R.id.widget_task_name,
                        firstTask?.name ?: context.getString(R.string.widget_run_default)
                    )
                    val runIntent = Intent(context, TaskWidgetProvider::class.java).apply {
                        action = ACTION_RUN_WIDGET_TASK
                        putExtra(EXTRA_TASK_ID, firstTask?.id)
                    }
                    val pi = PendingIntent.getBroadcast(
                        context,
                        widgetId,
                        runIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_run_button, pi)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_RUN_WIDGET_TASK) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    val app = context.applicationContext as TaskForgeApp
                    val explicitId = intent.getStringExtra(EXTRA_TASK_ID)
                    val target = explicitId?.let { app.container.repository.getTaskById(it) }
                        ?: app.container.repository.getAllTasks().firstOrNull()
                    if (target != null) {
                        app.container.taskExecutor.executeTask(
                            task = target,
                            sourceType = "WIDGET",
                            sourceName = target.name
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_RUN_WIDGET_TASK = "com.taskforge.ACTION_RUN_WIDGET_TASK"
        private const val EXTRA_TASK_ID = "task_id"

        fun requestRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TaskWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, TaskWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
