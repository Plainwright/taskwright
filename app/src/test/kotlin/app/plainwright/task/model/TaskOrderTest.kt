package app.plainwright.task.model

import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskOrderTest {
    private val now = 1_800_000_000_000

    private fun task(id: String, created: Long, section: String? = null, position: Double? = null, list: String = "work") =
        Task(id, listId = list, title = id, createdAt = created, updatedAt = created, sectionId = section, position = position)

    private fun section(id: String, position: Double, list: String = "work", collapsed: Boolean = false, updated: Long = 1) =
        Section(id, list, id, position, collapsed, 1, updated)

    private fun view(tasks: List<Task>, vararg sections: Section) = listView(tasks, "work", TaskSort.MANUAL, sections.toList())

    /** Drags [id] so the rows read [rows], stores what that gives, and returns the list as it shows then. */
    private fun drag(tasks: List<Task>, sections: List<Section>, rows: List<String>, id: String): List<Task> {
        val groups = listView(tasks, "work", TaskSort.MANUAL, sections).groups
        val drop = TaskOrder.drop(rows, id)
        val others = groups.first { it.section?.id == drop.sectionId }.tasks.filter { it.id != id }
        val places = TaskOrder.place(others, drop.index, tasks.first { it.id == id }, now)
        return tasks.map { t ->
            t.copy(position = places[t.id] ?: t.position, sectionId = if (t.id == id) drop.sectionId else t.sectionId)
        }
    }

    @Test
    fun tasksGoUnderTheirSectionsAndNoneIsLost() {
        val tasks = listOf(task("a", 1), task("b", 2, "s2"), task("c", 3, "s1"), task("d", 4, "gone"))
        val view = view(tasks, section("s2", 2.0), section("s1", 1.0), section("other", 0.0, list = "home"))
        assertEquals(listOf(null, "s1", "s2"), view.groups.map { it.section?.id })
        assertEquals(listOf("a", "d", "c", "b"), view.open.map { it.id })
        assertEquals(
            listOf("a", "d", "section:s1", "c", "section:s2", "b"),
            TaskOrder.rows(view.groups),
        )
    }

    @Test
    fun aFoldedSectionShowsOnlyItsHeading() {
        val view = view(listOf(task("a", 1), task("b", 2, "s")), section("s", 1.0, collapsed = true))
        assertEquals(listOf("a", "section:s"), TaskOrder.rows(view.groups))
        // Dropped right under it, a task becomes its first.
        assertEquals(Drop("s", 0), TaskOrder.drop(listOf("section:s", "a"), "a"))
    }

    @Test
    fun everyDragLandsWhereItWasLetGo() {
        val start = listOf(task("a", 10), task("b", 20), task("c", 30, "s"), task("d", 40, "s"), task("e", 50, "t"))
        val sections = listOf(section("s", 1.0), section("t", 2.0))
        val rows = TaskOrder.rows(listView(start, "work", TaskSort.MANUAL, sections).groups)
        for (id in start.map { it.id }) {
            val rest = rows - id
            for (at in 0..rest.size) {
                val wanted = rest.toMutableList().apply { add(at, id) }
                val after = drag(start, sections, wanted, id)
                assertEquals("$id at $at", wanted, TaskOrder.rows(listView(after, "work", TaskSort.MANUAL, sections).groups))
            }
        }
    }

    @Test
    fun draggingInOneSpotForeverNeverMixesThemUp() {
        // Each drag halves the room between two tasks; it runs out, and then they are spread again.
        var tasks = listOf(task("a", 100), task("b", 100), task("c", 101), task("d", now))
        repeat(200) { i ->
            val order = listView(tasks, "work", TaskSort.MANUAL).open.map { it.id }
            val id = order[if (i % 2 == 0) 2 else 1]
            val wanted = (order - id).toMutableList().apply { add(1, id) }
            tasks = drag(tasks, emptyList(), wanted, id)
            assertEquals(wanted, listView(tasks, "work", TaskSort.MANUAL).open.map { it.id })
        }
        // One added a moment later still comes last.
        assertEquals("new", listView(tasks + task("new", now + 5), "work", TaskSort.MANUAL).open.last().id)
    }

    @Test
    fun movingWithoutDraggingStopsAtTheEnds() {
        val rows = listOf("a", "section:s", "b")
        assertEquals(listOf("section:s", "a", "b"), TaskOrder.shifted(rows, "a", down = true))
        assertNull(TaskOrder.shifted(rows, "a", down = false))
        assertNull(TaskOrder.shifted(rows, "b", down = true))
    }

    @Test
    fun backupsKeepSectionsAndOrder() {
        val lists = listOf(TaskList("work", "Work", 1, 1, 1))
        val sections = listOf(section("s", 1.5, collapsed = true))
        val tasks = listOf(task("a", 1, "s", 2.25), task("b", 2))
        val read = (Backup.read(Backup.write(lists, tasks, "0.3.0", 0, sections)) as ReadResult.Ok).contents
        assertEquals(sections, read.sections)
        assertEquals(tasks, read.tasks)
    }

    @Test
    fun restoringPutsTasksUnderSectionsOfTheirOwnListOnly() {
        val lists = listOf(TaskList("inbox", "Inbox", 0, 0, 0), TaskList("work", "Work", 1, 1, 1))
        val backup = BackupContents(
            lists,
            listOf(task("a", 1, "s"), task("b", 2, "elsewhere"), task("c", 3, "lost"), task("d", 4, "s", list = "deleted")),
            null,
            listOf(section("s", 1.0), section("elsewhere", 1.0, list = "inbox"), section("orphan", 1.0, list = "deleted")),
        )
        for (mode in RestoreMode.entries) {
            val plan = planRestore(mode, emptyList(), emptyList(), backup, "Inbox", now)
            assertEquals(listOf("s", "elsewhere"), plan.sections.map { it.id })
            assertEquals(mapOf("a" to "s", "b" to null, "c" to null, "d" to null), plan.tasks.associate { it.id to it.sectionId })
        }
    }

    @Test
    fun mergingKeepsTheSectionChangedLast() {
        val lists = listOf(TaskList("work", "Work", 1, 1, 1))
        val backup = BackupContents(lists, emptyList(), null, listOf(section("s", 1.0, updated = 5), section("t", 1.0, updated = 5)))
        val phone = listOf(section("s", 9.0, updated = 9), section("t", 9.0, updated = 1))
        val plan = planRestore(RestoreMode.MERGE, lists, emptyList(), backup, "Inbox", now, phone)
        assertEquals(listOf("t"), plan.sections.map { it.id })
        assertTrue(plan.tasks.isEmpty())
    }

    @Test
    fun aBoardHasAColumnForEachSection() {
        val done = task("d", 4, "s1").copy(completedAt = 9)
        val lost = task("e", 5, "gone").copy(completedAt = 9)
        val sections = arrayOf(section("s1", 1.0), section("s2", 2.0))
        val columns = boardColumns(view(listOf(task("a", 1), task("b", 2, "s1"), done), *sections))
        assertEquals(listOf(null, "s1", "s2"), columns.map { it.section?.id })
        assertEquals(listOf("d"), columns[1].done.map { it.id })
        // With nothing outside a section there is no column for that, unless it is the only one.
        assertEquals(listOf("s1", "s2"), boardColumns(view(listOf(task("b", 2, "s1")), *sections)).map { it.section?.id })
        assertEquals(listOf(null), boardColumns(view(emptyList())).map { it.section?.id })
        assertEquals(listOf("e"), boardColumns(view(listOf(lost), *sections)).first().done.map { it.id })
    }

    @Test
    fun aHeldCardGoesBeforeTheFirstCardBelowIt() {
        val ids = listOf("a", "b", "c", "d")
        val visible = listOf("b" to 100f, "c" to 200f)
        assertEquals(1, TaskOrder.placeAt(ids, visible, 50f))
        assertEquals(2, TaskOrder.placeAt(ids, visible, 150f))
        // Below the last one on screen, not at the end of a column that goes on.
        assertEquals(3, TaskOrder.placeAt(ids, visible, 250f))
        assertEquals(0, TaskOrder.placeAt(emptyList(), emptyList(), 10f))
    }
}
