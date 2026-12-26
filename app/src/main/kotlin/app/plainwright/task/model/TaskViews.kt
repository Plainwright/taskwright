package app.plainwright.task.model

import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import java.text.Collator
import java.time.LocalDate
import java.time.ZoneId

/** The four priorities people know, highest last; the flag colours live in the UI. */
enum class Priority(val value: Int) {
    NONE(0), LOW(1), MEDIUM(2), HIGH(3);

    /** The number people know it by: Priority 1 is the most important, Priority 4 the normal one. */
    val level: Int get() = 4 - value

    companion object {
        fun of(value: Int): Priority = entries.firstOrNull { it.value == value } ?: NONE
    }
}

/** [MANUAL] is your own order, by dragging; see [TaskOrder]. */
enum class TaskSort { DUE, PRIORITY, CREATED, TITLE, MANUAL }

val Task.isCompleted: Boolean get() = completedAt != null

/** Within a day, tasks with a time come first, earliest first; tasks for any time of the day follow. */
private val byTime: Comparator<Task> = compareBy<Task> { it.dueTime == null }.thenBy { it.dueTime ?: 0 }

/** Tasks with no date go last; among the rest, earlier first, by day and then by time. */
private val byDue: Comparator<Task> = compareBy<Task> { it.due == null }.thenBy { it.due ?: 0L }.then(byTime)
private val byPriority: Comparator<Task> = compareByDescending { it.priority }
private val byCreated: Comparator<Task> = compareBy<Task> { it.createdAt }.thenBy { it.id }

fun sortTasks(tasks: List<Task>, sort: TaskSort): List<Task> = tasks.sortedWith(
    when (sort) {
        TaskSort.DUE -> byDue.then(byPriority).then(byCreated)
        TaskSort.PRIORITY -> byPriority.then(byDue).then(byCreated)
        TaskSort.CREATED -> byCreated
        TaskSort.TITLE -> compareBy<Task> { it.title.isBlank() }
            .thenBy(nameOrder()) { it.title.trim() }
            .then(byCreated)
        TaskSort.MANUAL -> compareBy<Task> { it.place }.then(byCreated)
    },
)

/** Alphabetical order the way people read it: case doesn't matter and É sits with E, not after Z. */
private fun nameOrder(): Comparator<Any?> = Collator.getInstance().apply { strength = Collator.SECONDARY }

/** Done on the day [today], where the phone is. */
private fun Task.doneOn(today: LocalDate, zone: ZoneId): Boolean = completedAt?.let { dayOf(it, zone) == today } == true

/**
 * What Today shows: open tasks that are late, then open tasks due today (those with a time first, in time order,
 * then the rest, most important first),
 * and, when [includeCompleted], the tasks already done: those due today, and late ones ticked off today,
 * most recently done first.
 */
data class TodayView(val overdue: List<Task>, val today: List<Task>, val completed: List<Task> = emptyList()) {
    val isEmpty: Boolean get() = overdue.isEmpty() && today.isEmpty()
    /** How many tasks are still to do: the number under the title. */
    val openCount: Int get() = overdue.size + today.size
}

fun todayView(
    tasks: List<Task>,
    today: LocalDate,
    includeCompleted: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
): TodayView {
    val open = tasks.filter { !it.isCompleted && it.due != null }
    val t = today.toEpochDay()
    return TodayView(
        overdue = open.filter { it.due!! < t }.sortedWith(byDue.then(byPriority).then(byCreated)),
        today = open.filter { it.due == t }.sortedWith(byTime.then(byPriority).then(byCreated)),
        completed = if (includeCompleted) {
            tasks.filter { it.isCompleted && it.due != null && (it.due == t || (it.due < t && it.doneOn(today, zone))) }
                .sortedByDescending { it.completedAt }
        } else {
            emptyList()
        },
    )
}

/** One heading in Upcoming: a day, or the late tasks when [date] is null. */
data class DayGroup(val date: LocalDate?, val tasks: List<Task>) {
    val overdue: Boolean get() = date == null
}

/**
 * Upcoming: late tasks first, then every day from today on, in order, empty days included, for at least
 * [minDays] days and up to the last day that has a task. Open tasks come first in each day, those with a time in time
 * order, then the rest, most important first;
 * with [includeCompleted], the day's done tasks follow them, and today also lists late tasks ticked off today.
 */
fun upcomingView(
    tasks: List<Task>,
    today: LocalDate,
    minDays: Int = 14,
    includeCompleted: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
): List<DayGroup> {
    val t = today.toEpochDay()
    val dated = tasks.filter { it.due != null && (includeCompleted || !it.isCompleted) }
    val overdue = dated.filter { !it.isCompleted && it.due!! < t }.sortedWith(byDue.then(byPriority).then(byCreated))
    // A late task ticked off today is shown under today, as it is in Today.
    val byDay = dated.filter { it.due!! >= t || (it.isCompleted && it.doneOn(today, zone)) }
        .groupBy { maxOf(it.due!!, t) }
    val last = maxOf(t + minDays - 1, byDay.keys.maxOrNull() ?: t)
    val days = (t..last).map { day ->
        val group = byDay[day].orEmpty()
        DayGroup(
            LocalDate.ofEpochDay(day),
            group.filter { !it.isCompleted }.sortedWith(byTime.then(byPriority).then(byCreated)) +
                group.filter { it.isCompleted }.sortedByDescending { it.completedAt },
        )
    }
    return (if (overdue.isEmpty()) emptyList() else listOf(DayGroup(null, overdue))) + days
}

/** The days that have open tasks due, for the dots under the Upcoming week strip. */
fun busyDays(tasks: List<Task>): Set<LocalDate> =
    tasks.filter { !it.isCompleted && it.due != null }.map { LocalDate.ofEpochDay(it.due!!) }.toSet()

/**
 * One list: its open tasks in [groups], first those under no section and then section by section, each in the order the
 * list is sorted, and its completed tasks, most recently done first.
 */
data class ListView(val groups: List<SectionGroup>, val completed: List<Task>) {
    /** Every open task, in the order shown. */
    val open: List<Task> get() = groups.flatMap { it.tasks }
}

fun listView(tasks: List<Task>, listId: String, sort: TaskSort, sections: List<Section> = emptyList()): ListView {
    val inList = tasks.filter { it.listId == listId }
    val headings = sections.filter { it.listId == listId }.sortedWith(compareBy<Section> { it.position }.thenBy { it.createdAt })
    val ids = headings.map { it.id }.toSet()
    // A section that isn't there (any more) can't hide its tasks: they show under none.
    val open = sortTasks(inList.filter { !it.isCompleted }, sort).groupBy { task -> task.sectionId?.takeIf { it in ids } }
    return ListView(
        groups = listOf(SectionGroup(null, open[null].orEmpty())) + headings.map { SectionGroup(it, open[it.id].orEmpty()) },
        completed = inList.filter { it.isCompleted }.sortedByDescending { it.completedAt },
    )
}

/** One column of a board: a section's open tasks and its done ones. With no [section], those under none. */
data class BoardColumn(val section: Section?, val open: List<Task>, val done: List<Task>)

/**
 * A list as a board: a column for each section, in order. The tasks under no section come first, in a column of their
 * own that is left out while it is empty and there are sections.
 */
fun boardColumns(view: ListView): List<BoardColumn> {
    val ids = view.groups.mapNotNull { it.section?.id }.toSet()
    val done = view.completed.groupBy { task -> task.sectionId?.takeIf { it in ids } }
    return view.groups.map { BoardColumn(it.section, it.tasks, done[it.section?.id].orEmpty()) }
        .filter { it.section != null || it.open.isNotEmpty() || it.done.isNotEmpty() || ids.isEmpty() }
}

/** Completed tasks grouped by the day they were done, newest day first. */
fun completedView(tasks: List<Task>, zone: ZoneId = ZoneId.systemDefault()): List<DayGroup> =
    tasks.filter { it.isCompleted }
        .sortedByDescending { it.completedAt }
        .groupBy { dayOf(it.completedAt!!, zone) }
        .map { (day, group) -> DayGroup(day, group) }

/** Tasks whose title, description, sub-tasks or labels contain [query]: open ones first by date, then completed ones. */
fun searchTasks(tasks: List<Task>, query: String): List<Task> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val hits = tasks.filter {
        it.title.contains(q, ignoreCase = true) || it.notes.contains(q, ignoreCase = true) ||
            Subtasks.parse(it.subtasks).any { s -> s.text.contains(q, ignoreCase = true) } ||
            Labels.parse(it.labels).any { l -> l.contains(q.removePrefix("@"), ignoreCase = true) }
    }
    return sortTasks(hits.filter { !it.isCompleted }, TaskSort.DUE) +
        hits.filter { it.isCompleted }.sortedByDescending { it.completedAt }
}

/** Lists whose name contains [query], Inbox first, then in the order they were made. */
fun searchLists(lists: List<TaskList>, query: String, inboxName: String): List<TaskList> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return lists.filter { (if (it.isInbox) inboxName else it.name).contains(q, ignoreCase = true) }
        .sortedWith(compareByDescending<TaskList> { it.isInbox }.thenBy { it.createdAt })
}

/**
 * What a home-screen widget lists: for Today ([listId] null), late tasks then today's, as Today shows them;
 * for a list, its open tasks as the list shows them. Done tasks are left out: a widget is for what's still to do.
 */
fun widgetTasks(
    tasks: List<Task>,
    listId: String?,
    today: LocalDate,
    sort: TaskSort,
    sections: List<Section> = emptyList(),
): List<Task> =
    if (listId == null) todayView(tasks, today).let { it.overdue + it.today } else listView(tasks, listId, sort, sections).open

/**
 * When a widget next needs redrawing without any task changing: the moment the next open task due today reaches its
 * time (it turns red), or the start of tomorrow, whichever comes first.
 */
fun nextWidgetChange(tasks: List<Task>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val tomorrow = now + millisUntilTomorrow(now, zone)
    val day = today(now, zone).toEpochDay()
    return tasks.asSequence()
        .filter { !it.isCompleted && it.due == day && it.dueTime != null }
        .map { ReminderTimes.at(day, it.dueTime!!, 0, zone) + 60_000L }
        .filter { it > now }
        .fold(tomorrow) { soonest, at -> minOf(soonest, at) }
}
