package app.plainwright.task.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtasksTest {
    @Test
    fun parsesAndFormatsPlainText() {
        val items = listOf(Subtask("Buy paint"), Subtask("Tape the edges", done = true))
        val text = Subtasks.format(items)
        assertEquals("[ ] Buy paint\n[x] Tape the edges", text)
        assertEquals(items, Subtasks.parse(text))
    }

    @Test
    fun emptyItemsAreNotKept() {
        assertEquals("[ ] One", Subtasks.format(listOf(Subtask(" "), Subtask("One"), Subtask(""))))
        assertEquals(emptyList<Subtask>(), Subtasks.parse(""))
    }

    @Test
    fun linesWithoutATickAreOpen() {
        assertEquals(listOf(Subtask("loose line"), Subtask("Done", true)), Subtasks.parse("loose line\n[X] Done"))
    }

    @Test
    fun progressCountsDoneOutOfAll() {
        assertEquals(1 to 3, Subtasks.progress("[x] a\n[ ] b\n[ ] c"))
        assertEquals(0 to 0, Subtasks.progress(""))
    }

    @Test
    fun untickingAllStartsAfresh() {
        assertEquals("[ ] Paint\n[ ] Tape", Subtasks.untickAll("[x] Paint\n[ ] Tape"))
        assertEquals("", Subtasks.untickAll(""))
    }
}
