package app.plainwright.task.ui

import android.content.Context
import android.text.format.DateFormat
import app.plainwright.task.AddActivity
import app.plainwright.task.R
import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Priority
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.Sharing
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.timeText
import app.plainwright.task.model.listView
import app.plainwright.task.model.todayView
import app.plainwright.task.model.upcomingView
import java.time.LocalDate

/** One task as plain text: its name, its date, time and repeat, its priority, its description and its sub-tasks. */
fun shareTask(
    context: Context,
    today: LocalDate,
    title: String,
    notes: String,
    schedule: Schedule,
    priority: Int,
    subtasks: List<Subtask>,
    done: Boolean,
) {
    val res = context.resources
    val name = title.ifBlank { res.getString(R.string.untitled_task) }
    val is24 = DateFormat.is24HourFormat(context)
    val details = listOfNotNull(
        schedule.due?.let { whenText(res, it, schedule.time, today, is24) },
        schedule.repeat?.let { rule -> schedule.date?.let { repeatLongText(res, rule, it) } },
        if (priority == 0) null else res.getString(R.string.priority_n, Priority.of(priority).level),
    )
    AddActivity.share(context, name, Sharing.task(name, details, notes, subtasks, done))
}

/**
 * A page as a plain checklist of what's still to do, under the page's name: Today with its late tasks, Upcoming
 * day by day, or one list in the order it's sorted, section by section.
 */
fun sharePage(
    context: Context,
    view: String,
    title: String,
    tasks: List<Task>,
    today: LocalDate,
    sort: TaskSort,
    sections: List<Section>,
) {
    val res = context.resources
    val is24 = DateFormat.is24HourFormat(context)
    fun title(t: Task) = t.title.ifBlank { res.getString(R.string.untitled_task) }
    // Under a day's heading only the time is needed; elsewhere the date and time.
    fun name(t: Task) = Sharing.line(title(t), t.dueTime?.let { timeText(it, is24) })
    fun dated(t: Task) = Sharing.line(title(t), t.due?.let { whenText(res, it, t.dueTime, today, is24) })
    val overdue = res.getString(R.string.overdue)
    val (subject, groups) = when (view) {
        Views.TODAY -> {
            val t = todayView(tasks, today)
            "$title · ${fullDate(today, today)}" to listOf(overdue to t.overdue.map(::dated), null to t.today.map(::name))
        }
        Views.UPCOMING -> title to upcomingView(tasks, today).map { g ->
            if (g.overdue) overdue to g.tasks.map(::dated) else dayHeading(res, g.date!!, today) to g.tasks.map(::name)
        }
        else -> title to listView(tasks, Views.listId(view) ?: TaskList.INBOX_ID, sort, sections).groups.map { g ->
            g.section?.name to g.tasks.map(::dated)
        }
    }
    AddActivity.share(context, subject, Sharing.page(subject, groups, res.getString(R.string.share_nothing)))
}
