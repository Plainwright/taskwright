package app.plainwright.task.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.view.View
import app.plainwright.task.Launch
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.model.DueTone
import app.plainwright.task.model.Priority
import app.plainwright.task.model.dueTone
import app.plainwright.task.model.isLate
import app.plainwright.task.model.today
import app.plainwright.task.ui.whenText
import java.time.Instant
import java.time.ZoneId

/** Hands the task widget its rows. */
class TaskListWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        TaskRows(applicationContext, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))
}

private val lineBreaks = Regex("\\s*\\n\\s*")

/** One row of the widget, ready to draw. */
private class WidgetRow(
    val id: String,
    val title: String,
    val notes: String,
    val due: String?,
    /** The date's colour, or null for the quiet grey. */
    val dueColor: Int?,
    val repeats: Boolean,
    val list: String?,
    /** The tick's colour, or null for the quiet grey. */
    val tickColor: Int?,
)

private class TaskRows(private val context: Context, private val widgetId: Int) : RemoteViewsService.RemoteViewsFactory {
    private var rows: List<WidgetRow> = emptyList()
    private var view: String = ""

    override fun onCreate() = Unit

    /** Runs on a background thread, so it may read the database. */
    override fun onDataSetChanged() {
        val app = context.applicationContext as TaskWrightApp
        val dao = app.database.tasks()
        val now = System.currentTimeMillis()
        val today = today(now)
        val minute = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime().let { it.hour * 60 + it.minute }
        val is24 = DateFormat.is24HourFormat(context)
        val page = Widgets.page(context, widgetId, dao.tasksNow(), dao.listsNow(), today, app.settings.sort, dao.sectionsNow())
        view = page.view
        rows = page.tasks.map { task ->
            val due = task.due
            // Today's own tasks need no date, only their time; late ones and a list's tasks show their date too.
            val showDate = due != null && (!page.isToday || due < today.toEpochDay())
            val showWhen = due != null && (showDate || task.dueTime != null)
            val late = due != null && isLate(due, task.dueTime, today, minute)
            WidgetRow(
                id = task.id,
                title = task.title.ifBlank { context.getString(R.string.untitled_task) },
                notes = task.notes.trim().replace(lineBreaks, " "),
                due = if (showWhen) whenText(context.resources, due, task.dueTime, today, is24, showDate) else null,
                dueColor = when {
                    due == null -> null
                    late -> dueArgb(DueTone.OVERDUE)
                    else -> dueArgb(dueTone(due, today))
                },
                repeats = due != null && task.repeatRule != null,
                list = if (page.isToday) Widgets.listTitle(context, page.lists[task.listId]) else null,
                tickColor = priorityArgb(task.priority),
            )
        }
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_task_row)
        val row = rows.getOrNull(position) ?: return views
        views.setTextViewText(R.id.row_title, row.title)
        views.setViewVisibility(R.id.row_notes, if (row.notes.isEmpty()) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.row_notes, row.notes)
        views.setViewVisibility(R.id.row_meta, if (row.due == null && row.list == null && !row.repeats) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.row_due, row.due.orEmpty())
        // Rows are reused, so every colour is set each time, or a row could keep the last task's.
        views.color(R.id.row_due, "setTextColor", row.dueColor)
        views.setViewVisibility(R.id.row_repeat, if (row.repeats) View.VISIBLE else View.GONE)
        views.color(R.id.row_repeat, "setColorFilter", row.dueColor)
        views.setTextViewText(R.id.row_list, row.list.orEmpty())
        views.color(R.id.row_tick, "setColorFilter", row.tickColor)
        views.setContentDescription(R.id.row_tick, context.getString(R.string.widget_complete, row.title))
        views.setOnClickFillInIntent(
            R.id.row_tick,
            Intent().setAction(WidgetActionActivity.ACTION_COMPLETE).putExtra(Launch.EXTRA_TASK, row.id),
        )
        views.setOnClickFillInIntent(
            R.id.row,
            Intent().setAction(WidgetActionActivity.ACTION_OPEN).putExtra(Launch.EXTRA_TASK, row.id).putExtra(Launch.EXTRA_VIEW, view),
        )
        return views
    }

    /** Sets [color], or the quiet grey when it's null, in light or dark to match the phone where it can. */
    private fun RemoteViews.color(viewId: Int, method: String, color: Int?) {
        when {
            color != null -> setInt(viewId, method, color)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                setColorInt(viewId, method, context.getColor(R.color.widget_muted_light), context.getColor(R.color.widget_muted_dark))
            else -> setInt(viewId, method, context.getColor(R.color.widget_muted))
        }
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = rows.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    override fun onDestroy() = Unit
}

/** The flag colours the app uses; Priority 4 is the quiet grey. */
private fun priorityArgb(priority: Int): Int? = when (Priority.of(priority)) {
    Priority.HIGH -> 0xFFDC2626.toInt()
    Priority.MEDIUM -> 0xFFEA580C.toInt()
    Priority.LOW -> 0xFF2563EB.toInt()
    Priority.NONE -> null
}

/** The date colours the app uses; dates further away are the quiet grey. */
private fun dueArgb(tone: DueTone): Int? = when (tone) {
    DueTone.OVERDUE -> 0xFFDC2626.toInt()
    DueTone.TODAY -> 0xFF16A34A.toInt()
    DueTone.TOMORROW -> 0xFFEA580C.toInt()
    DueTone.THIS_WEEK -> 0xFF8B5CF6.toInt()
    DueTone.LATER -> null
}
