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
        time: Int? = null,
    ) = Task(
        id = id, listId = listId, title = title, notes = notes, subtasks = subtasks, due = due?.let(::day),
        dueTime = time, priority = priority, completedAt = completedAt, createdAt = created, updatedAt = created,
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
    fun upcomingShowsEveryDayInOrderWithLateTasksFirst() {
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
        assertTrue(groups[0].overdue)
        assertEquals(listOf("late"), groups[0].tasks.ids())
        // Every day from today to the last task, empty days included.
        val days = groups.drop(1).map { it.date }
        assertEquals(today, days.first())
        assertEquals(LocalDate.parse("2027-01-05"), days.last())
        assertEquals(27, days.size)
        assertEquals(listOf("tomorrow-a", "tomorrow-b"), groups[2].tasks.ids())
        assertTrue(groups[3].tasks.isEmpty())
    }

    @Test
    fun upcomingShowsTwoWeeksEvenWhenEmpty() {
        val groups = upcomingView(emptyList(), today)
        assertEquals(14, groups.size)
        assertEquals(today.plusDays(13), groups.last().date)
    }

    @Test
    fun upcomingHasNoLateGroupWhenNothingIsLate() {
        val groups = upcomingView(listOf(task("a", due = "2026-12-12")), today, minDays = 1)
        assertEquals(listOf(today, today.plusDays(1), today.plusDays(2)), groups.map { it.date })
    }

    @Test
    fun upcomingAddsDoneTasksAfterOpenOnesWhenAsked() {
        val tasks = listOf(
            task("done", due = "2026-12-11", completedAt = 5),
            task("open", due = "2026-12-11"),
            task("late-done", due = "2026-12-01", completedAt = 6),
        )
        assertEquals(listOf("open"), upcomingView(tasks, today)[1].tasks.ids())
        val withDone = upcomingView(tasks, today, includeCompleted = true)
        assertEquals(today, withDone[0].date) // done late tasks don't make an Overdue group
        assertEquals(listOf("open", "done"), withDone[1].tasks.ids())
    }

    @Test
    fun todayAddsTodaysDoneTasksWhenAsked() {
        val tasks = listOf(
            task("open", due = "2026-12-10"),
            task("done-early", due = "2026-12-10", completedAt = 1),
            task("done-late", due = "2026-12-10", completedAt = 2),
            task("done-yesterday", due = "2026-12-09", completedAt = 3),
        )
        assertTrue(todayView(tasks, today).completed.isEmpty())
        val view = todayView(tasks, today, includeCompleted = true)
        assertEquals(listOf("done-late", "done-early"), view.completed.ids())
        assertEquals(1, view.openCount)
    }

    @Test
    fun lateTasksTickedOffTodayStayInTodayWhenDoneTasksAreShown() {
        val noon = today.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val dayMs = 24L * 60 * 60 * 1000
        val tasks = listOf(
            task("late-done-today", due = "2026-12-08", completedAt = noon),
            task("late-done-yesterday", due = "2026-12-08", completedAt = noon - dayMs),
            task("due-today-done", due = "2026-12-10", completedAt = noon - 1),
            task("late-open", due = "2026-12-09"),
        )
        val view = todayView(tasks, today, includeCompleted = true, zone = ZoneOffset.UTC)
        assertEquals(listOf("late-done-today", "due-today-done"), view.completed.ids())
        assertEquals(listOf("late-open"), view.overdue.ids())
        assertTrue(todayView(tasks, today, zone = ZoneOffset.UTC).completed.isEmpty())

        val upcoming = upcomingView(tasks, today, includeCompleted = true, zone = ZoneOffset.UTC)
        assertEquals(listOf("late-open"), upcoming[0].tasks.ids())
        assertEquals(today, upcoming[1].date)
        assertEquals(listOf("late-done-today", "due-today-done"), upcoming[1].tasks.ids())
        // Without done tasks, today is empty: the late open task stays under Overdue.
        assertTrue(upcomingView(tasks, today, zone = ZoneOffset.UTC)[1].tasks.isEmpty())
    }

    @Test
    fun busyDaysAreDaysWithOpenTasks() {
        val tasks = listOf(task("a", due = "2026-12-11"), task("b", due = "2026-12-12", completedAt = 1), task("c"))
        assertEquals(setOf(LocalDate.parse("2026-12-11")), busyDays(tasks))
    }

    @Test
    fun searchFindsListsByNameInboxFirst() {
        val lists = listOf(
            TaskList("w", "Work", createdAt = 2, updatedAt = 2),
            TaskList("h", "Homework", createdAt = 1, updatedAt = 1),
            TaskList(TaskList.INBOX_ID, "Inbox", createdAt = 0, updatedAt = 0),
        )
        assertEquals(listOf("h", "w"), searchLists(lists, "work", "Inbox").map { it.id })
        assertEquals(listOf(TaskList.INBOX_ID), searchLists(lists, "box", "Inbox").map { it.id })
        assertTrue(searchLists(lists, " ", "Inbox").isEmpty())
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
    fun sortByNamePutsAccentedLettersWithTheirBaseLetter() {
        val tasks = listOf(
            task("zebra", title = "Zebra"),
            task("eclair", title = "Éclair"),
            task("fig", title = "fig"),
            task("egg", title = "egg"),
        )
        assertEquals(listOf("eclair", "egg", "fig", "zebra"), sortTasks(tasks, TaskSort.TITLE).ids())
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

    @Test
    fun prioritiesAreNumberedOneToFourWithOneMostImportant() {
        assertEquals(listOf(1, 2, 3, 4), listOf(Priority.HIGH, Priority.MEDIUM, Priority.LOW, Priority.NONE).map { it.level })
    }

    @Test
    fun aTodayWidgetListsLateThenTodaysOpenTasks() {
        val tasks = listOf(
            task("today", due = "2026-12-10", created = 2),
            task("late", due = "2026-12-08", created = 1),
            task("done", due = "2026-12-10", completedAt = 5),
            task("tomorrow", due = "2026-12-11"),
        )
        assertEquals(listOf("late", "today"), widgetTasks(tasks, null, today, TaskSort.DUE).ids())
    }

    @Test
    fun aListWidgetListsThatListsOpenTasksInTheChosenOrder() {
        val tasks = listOf(
            task("b", title = "Bread", listId = "shop", created = 1),
            task("a", title = "apples", listId = "shop", created = 2),
            task("done", title = "Cheese", listId = "shop", completedAt = 3),
            task("other", title = "Avocado", listId = "work"),
        )
        assertEquals(listOf("a", "b"), widgetTasks(tasks, "shop", today, TaskSort.TITLE).ids())
    }

    @Test
    fun timedTasksComeFirstInTimeOrderThenTheRestByPriority() {
        val tasks = listOf(
            task("p1", due = "2026-12-10", priority = 3, created = 1),
            task("at-14", due = "2026-12-10", time = 14 * 60, created = 2),
            task("at-9", due = "2026-12-10", time = 9 * 60, priority = 0, created = 3),
            task("p4", due = "2026-12-10", created = 4),
            task("late-at-8", due = "2026-12-09", time = 8 * 60, created = 5),
            task("late-any", due = "2026-12-09", priority = 3, created = 6),
        )
        val view = todayView(tasks, today)
        assertEquals(listOf("at-9", "at-14", "p1", "p4"), view.today.ids())
        // Late tasks: by day, then time, then priority; a time comes before "any time that day".
        assertEquals(listOf("late-at-8", "late-any"), view.overdue.ids())
        val upcoming = upcomingView(tasks, today, minDays = 1)
        assertEquals(listOf("at-9", "at-14", "p1", "p4"), upcoming.first { it.date == today }.tasks.ids())
        // Sorting a list by due date also puts earlier times first.
        assertEquals(listOf("late-at-8", "late-any", "at-9", "at-14", "p1", "p4"), sortTasks(tasks, TaskSort.DUE).ids())
    }

    @Test
    fun widgetsRedrawWhenATimePassesOrAtMidnight() {
        val zone = ZoneOffset.UTC
        val now = today.atTime(10, 0).toInstant(zone).toEpochMilli()
        val midnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(midnight, nextWidgetChange(emptyList(), now, zone))
        val tasks = listOf(
            task("past", due = "2026-12-10", time = 9 * 60),
            task("later", due = "2026-12-10", time = 15 * 60),
            task("soon", due = "2026-12-10", time = 11 * 60 + 30),
            task("done", due = "2026-12-10", time = 10 * 60 + 30, completedAt = 1),
            task("tomorrow", due = "2026-12-11", time = 8 * 60),
        )
        // Just after 11:30, when "soon" turns late.
        assertEquals(today.atTime(11, 31).toInstant(zone).toEpochMilli(), nextWidgetChange(tasks, now, zone))
    }
}
