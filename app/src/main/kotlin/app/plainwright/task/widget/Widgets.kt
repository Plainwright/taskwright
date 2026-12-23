package app.plainwright.task.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.edit
import androidx.core.net.toUri
import app.plainwright.task.AddActivity
import app.plainwright.task.Launch
import app.plainwright.task.MainActivity
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.nextWidgetChange
import app.plainwright.task.model.today
import app.plainwright.task.model.widgetTasks
import app.plainwright.task.ui.Views
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps the task widgets on the home screen up to date: whenever a task or list changes, when the day changes at
 * midnight, when a task's time passes today (so it turns red), and when the clock, time zone or language changes.
 * Each widget shows Today or one list.
 * Anything here that reads tasks blocks: call it off the main thread.
 */
object Widgets {
    const val ACTION_DAY_CHANGED = "app.plainwright.task.widget.DAY_CHANGED"
    private const val PREFS = "widgets"
    private val following = AtomicBoolean(false)

    /** Starts redrawing the widgets whenever tasks or lists change, once there is a widget to redraw. */
    @OptIn(FlowPreview::class)
    fun follow(app: TaskWrightApp) {
        if (following.get()) return
        app.scope.launch {
            if (ids(app).isEmpty() || !following.compareAndSet(false, true)) return@launch
            val dao = app.database.tasks()
            combine(dao.observeTasks(), dao.observeLists(), dao.observeSections()) { _, _, _ -> }
                .debounce(300)
                .collect { refreshAll(app) }
        }
    }

    fun ids(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
        return manager.getAppWidgetIds(ComponentName(context, TaskListWidget::class.java))
    }

    /** Redraws every task widget: the header here, the rows through [TaskListWidgetService]. */
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = ids(context)
        if (ids.isEmpty()) {
            cancelMidnight(context)
            return
        }
        val app = context.applicationContext as TaskWrightApp
        val dao = app.database.tasks()
        val tasks = dao.tasksNow()
        val lists = dao.listsNow()
        val sections = dao.sectionsNow()
        val today = today(System.currentTimeMillis())
        val sort = app.settings.sort
        ids.forEach { id -> manager.updateAppWidget(id, views(context, id, page(context, id, tasks, lists, today, sort, sections))) }
        // The collection APIs that replace these need Android 12; these still work on every version TaskWright runs on.
        @Suppress("DEPRECATION")
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        scheduleNextChange(context, tasks)
    }

    /** What one widget shows, worked out from the tasks and lists as they are now. */
    class Page(val view: String, val title: String, val tasks: List<Task>, val lists: Map<String, TaskList>) {
        val isToday: Boolean get() = view == Views.TODAY
    }

    /** The page widget [id] shows: Today until a list is picked, and Today again if that list is deleted. */
    fun page(
        context: Context,
        id: Int,
        tasks: List<Task>,
        lists: List<TaskList>,
        today: LocalDate,
        sort: TaskSort,
        sections: List<Section>,
    ): Page {
        val byId = lists.associateBy { it.id }
        val chosen = viewOf(context, id)
        val listId = Views.listId(chosen)
        return if (listId == null || (listId !in byId && listId != TaskList.INBOX_ID)) {
            Page(Views.TODAY, context.getString(R.string.today), widgetTasks(tasks, null, today, sort), byId)
        } else {
            Page(chosen, listTitle(context, byId[listId]), widgetTasks(tasks, listId, today, sort, sections), byId)
        }
    }

    fun listTitle(context: Context, list: TaskList?): String = when {
        list == null || list.isInbox -> context.getString(R.string.inbox)
        else -> list.name.ifBlank { context.getString(R.string.untitled_list) }
    }

    fun viewOf(context: Context, id: Int): String = prefs(context).getString(key(id), null) ?: Views.TODAY

    fun setView(context: Context, id: Int, view: String) = prefs(context).edit { putString(key(id), view) }

    fun forget(context: Context, ids: IntArray) = prefs(context).edit { ids.forEach { remove(key(it)) } }

    private fun key(id: Int) = "view_$id"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun views(context: Context, id: Int, page: Page): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_task_list)
        views.setTextViewText(R.id.widget_title, page.title)
        val count = page.tasks.size
        views.setTextViewText(R.id.widget_count, context.resources.getQuantityString(R.plurals.tasks_count, count, count))
        views.setTextViewText(
            R.id.widget_empty,
            context.getString(if (page.isToday) R.string.today_empty_title else R.string.list_empty_title),
        )
        // The adapter intent differs per widget, so each widget gets its own rows.
        val adapter = Intent(context, TaskListWidgetService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        adapter.data = adapter.toUri(Intent.URI_INTENT_SCHEME).toUri()
        @Suppress("DEPRECATION")
        views.setRemoteAdapter(R.id.widget_list, adapter)
        views.setEmptyView(R.id.widget_list, R.id.widget_empty)
        views.setOnClickPendingIntent(R.id.widget_header, show(context, id, page.view))
        views.setOnClickPendingIntent(R.id.widget_add, add(context, id * 4 + 1, page.view))
        // Each row fills this in: tick it off, or open it.
        val template = Intent(context, WidgetActionActivity::class.java)
        views.setPendingIntentTemplate(
            R.id.widget_list,
            PendingIntent.getActivity(context, id * 4 + 2, template, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE),
        )
        return views
    }

    /** Opens [view] in TaskWright. */
    private fun show(context: Context, id: Int, view: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Launch.ACTION_SHOW)
            .putExtra(Launch.EXTRA_VIEW, view)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, id * 4, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Opens quick add over the home screen, set up for [view]: Today's date, or that list. */
    fun add(context: Context, requestCode: Int, view: String): PendingIntent {
        val intent = Intent(context, AddActivity::class.java)
            .setAction(Launch.ACTION_ADD)
            .putExtra(Launch.EXTRA_VIEW, view)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /**
     * Wakes the widgets just after midnight, so Today moves on, or sooner when a task's time passes today, so it turns
     * red. The alarm is inexact and doesn't wake the phone: it needs no permission, and if the phone is asleep the
     * widgets catch up as soon as it wakes.
     */
    private fun scheduleNextChange(context: Context, tasks: List<Task>) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.set(AlarmManager.RTC, nextWidgetChange(tasks, System.currentTimeMillis()) + 1_000, dayChanged(context))
    }

    fun cancelMidnight(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(dayChanged(context))
    }

    private fun dayChanged(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, TaskListWidget::class.java).setAction(ACTION_DAY_CHANGED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
