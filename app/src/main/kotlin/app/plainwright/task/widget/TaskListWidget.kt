package app.plainwright.task.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.plainwright.task.TaskWrightApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The task widget: Today, or one list, with a tick for each task and a + to add one.
 * It redraws when the system asks, at midnight, and when the clock, time zone or language changes.
 */
class TaskListWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Widgets.ACTION_DAY_CHANGED,
            -> refresh(context, goAsync())
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context, goAsync())
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        Widgets.forget(context, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        Widgets.cancelMidnight(context)
    }

    private fun refresh(context: Context, pending: BroadcastReceiver.PendingResult) {
        val app = context.applicationContext as TaskWrightApp
        app.scope.launch(Dispatchers.IO) {
            try {
                Widgets.refreshAll(app)
                Widgets.follow(app)
            } finally {
                pending.finish()
            }
        }
    }
}
