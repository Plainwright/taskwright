package app.plainwright.task.model

import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class TaskViewsTest {
    private val today = LocalDate.parse("2026-12-10")
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()

    private fun task(
        id: String,
        title: String = id,
        due: String? = null,
        priority: Int = 0,
        created: Long = 0,
        completedAt: Long? = null,
        listId: String = TaskList.INBOX_ID,
        notes: String = "",
        subtasks: String = "",
    ) = Task(
        id = id, listId = listId, title = title, notes = notes, subtasks = subtasks, due = due?.let(::day),
        priority = priority, completedAt = completedAt, createdAt = created, updatedAt = created,
    )

    private fun List<Task>.ids() = map { it.id }

    @Test
    fun todayShowsLateTasksThenTodaysMostImportantFirst() {
        val tasks = listOf(
            task("late-old", due = "2026-12-01", created = 1),
            task("late-new", due = "2026-12-09", priority = 3, created = 2),
            task("today-low", due = "2026-12-10", priority = 1, created = 3),
            task("today-high", due = "2026-12-10", priority = 3, created = 4),
            task("today-none", due = "2026-12-10", created = 5),
            task("tomorrow", due = "2026-12-11"),
            task("no-date"),
            task("done-today", due = "2026-12-10", completedAt = 9),
        )
        val view = todayView(tasks, today)
        assertEquals(listOf("late-old", "late-new"), view.overdue.ids())
        assertEquals(listOf("today-high", "today-low", "today-none"), view.today.ids())
    }

    @Test
    fun todayIsEmptyWithoutDueTasks() {
        assertTrue(todayView(listOf(task("a"), task("b", due = "2026-12-11")), today).isEmpty)
    }

    @Test
    fun upcomingGroupsByDayWithLateTasksFirst() {
        val tasks = listOf(
            task("next-month", due = "2027-01-05"),
            task("tomorrow-b", due = "2026-12-11", created = 2),
            task("tomorrow-a", due = "2026-12-11", created = 1),
            task("today", due = "2026-12-10"),
            task("late", due = "2026-12-02"),
            task("no-date"),
            task("done", due = "2026-12-11", completedAt = 1),
        )
        val groups = upcomingView(tasks, today)
        assertEquals(
            listOf(null, today, LocalDate.parse("2026-12-11"), LocalDate.parse("2027-01-05")),
            groups.map { it.date },
        )
        assertTrue(groups[0].overdue)
        assertEquals(listOf("late"), groups[0].tasks.ids())
        assertEquals(listOf("tomorrow-a", "tomorrow-b"), groups[2].tasks.ids())
    }

    @Test
    fun upcomingHasNoLateGroupWhenNothingIsLate() {
        val groups = upcomingView(listOf(task("a", due = "2026-12-12")), today)
        assertEquals(1, groups.size)
        assertEquals(LocalDate.parse("2026-12-12"), groups[0].date)
    }

    private val mixed = listOf(
        task("b-none-late", title = "banana", due = "2026-12-20", created = 1),
        task("a-high-nodate", title = "Apple", priority = 3, created = 2),
        task("c-low-soon", title = "cherry", due = "2026-12-11", priority = 1, created = 3),
        task("d-high-soon", title = "date", due = "2026-12-11", priority = 3, created = 4),
    )

    @Test
    fun sortByDueDatePutsUndatedLast() {
        assertEquals(
            listOf("d-high-soon", "c-low-soon", "b-none-late", "a-high-nodate"),
            sortTasks(mixed, TaskSort.DUE).ids(),
        )
    }

    @Test
    fun sortByPriorityThenDate() {
        assertEquals(
            listOf("d-high-soon", "a-high-nodate", "c-low-soon", "b-none-late"),
            sortTasks(mixed, TaskSort.PRIORITY).ids(),
        )
    }

    @Test
    fun sortByDateAddedOldestFirst() {
        assertEquals(
            listOf("b-none-late", "a-high-nodate", "c-low-soon", "d-high-soon"),
            sortTasks(mixed.reversed(), TaskSort.CREATED).ids(),
        )
    }

    @Test
    fun sortByNameIgnoresCaseAndPutsUntitledLast() {
        val tasks = mixed + task("untitled", title = " ", created = 0)
        assertEquals(
            listOf("a-high-nodate", "b-none-late", "c-low-soon", "d-high-soon", "untitled"),
            sortTasks(tasks, TaskSort.TITLE).ids(),
        )
    }

    @Test
    fun listViewSplitsOpenAndCompleted() {
        val tasks = listOf(
            task("open", listId = "work"),
            task("done-early", listId = "work", completedAt = 10),
            task("done-late", listId = "work", completedAt = 20),
            task("other-list"),
        )
        val view = listView(tasks, "work", TaskSort.DUE)
        assertEquals(listOf("open"), view.open.ids())
        assertEquals(listOf("done-late", "done-early"), view.completed.ids())
    }

    @Test
    fun completedGroupsByTheDayItWasDone() {
        val dayMs = 24L * 60 * 60 * 1000
        val morning = today.atTime(8, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val tasks = listOf(
            task("yesterday", completedAt = morning - dayMs),
            task("this-morning", completedAt = morning),
            task("this-evening", completedAt = morning + 10 * 60 * 60 * 1000),
            task("open"),
        )
        val groups = completedView(tasks, ZoneOffset.UTC)
        assertEquals(listOf(today, today.minusDays(1)), groups.map { it.date })
        assertEquals(listOf("this-evening", "this-morning"), groups[0].tasks.ids())
    }

    @Test
    fun searchLooksInTitlesDescriptionsAndSubtasks() {
        val tasks = listOf(
            task("title", title = "Buy MILK", created = 1),
            task("notes", title = "Shop", notes = "oat milk", created = 2),
            task("sub", title = "Groceries", created = 3, subtasks = "[ ] milk\n[x] bread"),
            task("done", title = "milk again", completedAt = 5),
            task("none", title = "Call mum"),
        )
        assertEquals(listOf("title", "notes", "sub", "done"), searchTasks(tasks, " milk ").ids())
        assertTrue(searchTasks(tasks, "  ").isEmpty())
    }

    @Test
    fun priorityFromStoredValue() {
        assertEquals(Priority.HIGH, Priority.of(3))
        assertEquals(Priority.NONE, Priority.of(0))
        assertEquals(Priority.NONE, Priority.of(42))
    }
}
