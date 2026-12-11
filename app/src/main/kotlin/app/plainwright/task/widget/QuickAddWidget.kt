package app.plainwright.task.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.ui.Views

/** A one-tap + on the home screen: quick add opens over it, and the task goes to the Inbox. */
class QuickAddWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
            views.setOnClickPendingIntent(R.id.quick_add, Widgets.add(context, id * 4 + 3, Views.list(TaskList.INBOX_ID)))
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
