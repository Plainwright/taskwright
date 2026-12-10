package app.plainwright.task.model

import app.plainwright.task.data.Task
import java.time.LocalDate
import java.time.ZoneId

/** The four priorities people know, highest last; the flag colours live in the UI. */
enum class Priority(val value: Int) {
    NONE(0), LOW(1), MEDIUM(2), HIGH(3);

    companion object {
        fun of(value: Int): Priority = entries.firstOrNull { it.value == value } ?: NONE
    }
}

enum class TaskSort { DUE, PRIORITY, CREATED, TITLE }

val Task.isCompleted: Boolean get() = completedAt != null

/** Tasks with no date go last; among the rest, earlier first. */
private val byDue: Comparator<Task> = compareBy<Task> { it.due == null }.thenBy { it.due ?: 0L }
private val byPriority: Comparator<Task> = compareByDescending { it.priority }
private val byCreated: Comparator<Task> = compareBy<Task> { it.createdAt }.thenBy { it.id }

fun sortTasks(tasks: List<Task>, sort: TaskSort): List<Task> = tasks.sortedWith(
    when (sort) {
        TaskSort.DUE -> byDue.then(byPriority).then(byCreated)
        TaskSort.PRIORITY -> byPriority.then(byDue).then(byCreated)
        TaskSort.CREATED -> byCreated
        TaskSort.TITLE -> compareBy<Task> { it.title.isBlank() }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title.trim() }
            .then(byCreated)
    },
)

/** What Today shows: open tasks that are late, then open tasks due today, most important first. */
data class TodayView(val overdue: List<Task>, val today: List<Task>) {
    val isEmpty: Boolean get() = overdue.isEmpty() && today.isEmpty()
}

fun todayView(tasks: List<Task>, today: LocalDate): TodayView {
    val open = tasks.filter { !it.isCompleted && it.due != null }
    val t = today.toEpochDay()
    return TodayView(
        overdue = open.filter { it.due!! < t }.sortedWith(byDue.then(byPriority).then(byCreated)),
        today = open.filter { it.due == t }.sortedWith(byPriority.then(byCreated)),
    )
}

/** One heading in Upcoming: a day, or the late tasks when [date] is null. */
data class DayGroup(val date: LocalDate?, val tasks: List<Task>) {
    val overdue: Boolean get() = date == null
}

/** Upcoming: late tasks first, then one group for each day that has tasks, from today on. */
fun upcomingView(tasks: List<Task>, today: LocalDate): List<DayGroup> {
    val open = tasks.filter { !it.isCompleted && it.due != null }
    val t = today.toEpochDay()
    val overdue = open.filter { it.due!! < t }.sortedWith(byDue.then(byPriority).then(byCreated))
    val days = open.filter { it.due!! >= t }
        .groupBy { it.due!! }
        .toSortedMap()
        .map { (day, group) -> DayGroup(LocalDate.ofEpochDay(day), group.sortedWith(byPriority.then(byCreated))) }
    return (if (overdue.isEmpty()) emptyList() else listOf(DayGroup(null, overdue))) + days
}

/** One list: its open tasks in [sort] order, and its completed tasks, most recently done first. */
data class ListView(val open: List<Task>, val completed: List<Task>)

fun listView(tasks: List<Task>, listId: String, sort: TaskSort): ListView {
    val inList = tasks.filter { it.listId == listId }
    return ListView(
        open = sortTasks(inList.filter { !it.isCompleted }, sort),
        completed = inList.filter { it.isCompleted }.sortedByDescending { it.completedAt },
    )
}

/** Completed tasks grouped by the day they were done, newest day first. */
fun completedView(tasks: List<Task>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> =
    tasks.filter { it.isCompleted }
        .sortedByDescending { it.completedAt }
        .groupBy { dayOf(it.completedAt!!, zone) }
        .map { (day, group) -> DayGroup(day, group) }

/** Tasks whose title, description or sub-tasks contain [query]: open ones first by date, then completed ones. */
fun searchTasks(tasks: List<Task>, query: String): List<Task> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val hits = tasks.filter {
        it.title.contains(q, ignoreCase = true) || it.notes.contains(q, ignoreCase = true) ||
            Subtasks.parse(it.subtasks).any { s -> s.text.contains(q, ignoreCase = true) }
    }
    return sortTasks(hits.filter { !it.isCompleted }, TaskSort.DUE) +
        hits.filter { it.isCompleted }.sortedByDescending { it.completedAt }
}
