package app.plainwright.task.ui

import android.content.Context
import app.plainwright.task.AddActivity
import app.plainwright.task.R
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Priority
import app.plainwright.task.model.Sharing
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.listView
import app.plainwright.task.model.todayView
import app.plainwright.task.model.upcomingView
import java.time.LocalDate

/** One task as plain text: its name, its date and priority, its description and its sub-tasks. */
fun shareTask(
    context: Context,
    today: LocalDate,
    title: String,
    notes: String,
    due: Long?,
    priority: Int,
    subtasks: List<Subtask>,
    done: Boolean,
) {
    val res = context.resources
    val name = title.ifBlank { res.getString(R.string.untitled_task) }
    val details = listOfNotNull(
        due?.let { dueText(res, dueLabel(LocalDate.ofEpochDay(it), today)) },
        if (priority == 0) null else res.getString(R.string.priority_n, Priority.of(priority).level),
    )
    AddActivity.share(context, name, Sharing.task(name, details, notes, subtasks, done))
}

/**
 * A page as a plain checklist of what's still to do, under the page's name: Today with its late tasks, Upcoming
 * day by day, or one list in the order it's sorted.
 */
fun sharePage(context: Context, view: String, title: String, tasks: List<Task>, today: LocalDate, sort: TaskSort) {
    val res = context.resources
    fun name(t: Task) = t.title.ifBlank { res.getString(R.string.untitled_task) }
    fun dated(t: Task) = Sharing.line(name(t), t.due?.let { dueText(res, dueLabel(LocalDate.ofEpochDay(it), today)) })
    val overdue = res.getString(R.string.overdue)
    val (subject, groups) = when (view) {
        Views.TODAY -> {
            val t = todayView(tasks, today)
            "$title · ${fullDate(today, today)}" to listOf(overdue to t.overdue.map(::dated), null to t.today.map(::name))
        }
        Views.UPCOMING -> title to upcomingView(tasks, today).map { g ->
            if (g.overdue) overdue to g.tasks.map(::dated) else dayHeading(res, g.date!!, today) to g.tasks.map(::name)
        }
        else -> title to listOf(null to listView(tasks, Views.listId(view) ?: TaskList.INBOX_ID, sort).open.map(::dated))
    }
    AddActivity.share(context, subject, Sharing.page(subject, groups, res.getString(R.string.share_nothing)))
}
