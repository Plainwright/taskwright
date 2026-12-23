package app.plainwright.task.model

import app.plainwright.task.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelsTest {
    private fun task(id: String, vararg labels: String, done: Boolean = false) =
        Task(id = id, title = id, labels = Labels.format(labels.toList()), completedAt = if (done) 5 else null, createdAt = 1, updatedAt = 1)

    private val tasks = listOf(task("a", "errand", "Home"), task("b", "Errand", done = true), task("c"), task("d", "errand"))

    @Test
    fun namesAreTidiedAndNeverTwice() {
        assertEquals("in-town\nHome", Labels.format(listOf("@in town", "Home", "home", " ", "@")))
        assertEquals(listOf("in-town", "Home"), Labels.parse("in-town\nHome"))
        assertEquals(emptyList<String>(), Labels.parse(""))
        assertEquals(listOf("errand", "Home"), Labels.add(listOf("errand"), listOf("ERRAND", "home"), listOf("errand", "Home")))
    }

    @Test
    fun labelsInUseCountOpenTasksWhateverTheCase() {
        assertEquals(listOf("errand" to 2, "Home" to 1), Labels.inUse(tasks))
        val view = labelView(tasks, "ERRAND")
        assertEquals(listOf("a", "d"), view.open.map { it.id })
        assertEquals(listOf("b"), view.completed.map { it.id })
    }

    @Test
    fun renamingAndRemovingTouchOnlyThatLabel() {
        assertEquals("shop\nHome", Labels.renamed(tasks[0], "Errand", "shop"))
        assertEquals("Home", Labels.renamed(tasks[0], "errand", null))
        // Renamed to one it already has, it has it once.
        assertEquals("home", Labels.renamed(tasks[0], "errand", "home"))
    }

    @Test
    fun searchFindsLabels() {
        assertEquals(listOf("a", "d", "b"), searchTasks(tasks, "@errand").map { it.id })
    }

    @Test
    fun backupsKeepLabelsRemindersAndChosenDays() {
        val full = task("x", "errand", "Home").withSchedule(
            Schedule(due = 20_000, time = 540, repeat = Repeat.parse("days:1:14")).withReminders(listOf(0, 60, 1440)),
        )
        val text = Backup.write(emptyList(), listOf(full), "0.4.0", now = 0)
        val read = Backup.read(text)
        assertTrue(read is ReadResult.Ok)
        assertEquals(full, (read as ReadResult.Ok).contents.tasks.single())
    }
}
