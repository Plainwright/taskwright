package app.plainwright.task.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharingTest {
    @Test
    fun aSubjectBecomesTheTitleAndTheTextTheDescription() {
        val shared = Sharing.fromShared("Recipe: lentil soup", "https://example.org/soup")
        assertEquals("Recipe: lentil soup", shared.title)
        assertEquals("https://example.org/soup", shared.notes)
    }

    @Test
    fun withoutASubjectTheFirstLineIsTheTitle() {
        val shared = Sharing.fromShared(null, "  Call the plumber\nAsk about the boiler\nBefore Friday ")
        assertEquals("Call the plumber", shared.title)
        assertEquals("Ask about the boiler\nBefore Friday", shared.notes)
        assertEquals(SharedText("https://example.org", ""), Sharing.fromShared("", "https://example.org"))
    }

    @Test
    fun theSameTextTwiceIsNotRepeated() {
        assertEquals(SharedText("Buy milk", ""), Sharing.fromShared("Buy milk", "Buy milk"))
    }

    @Test
    fun aVeryLongFirstLineIsCutAndKeptWholeBelow() {
        val long = "word ".repeat(80).trim()
        val shared = Sharing.fromShared(null, long)
        assertTrue(shared.title.length <= Sharing.MAX_TITLE)
        assertTrue(shared.title.endsWith("…"))
        assertEquals(long, shared.notes)
    }

    @Test
    fun nothingSharedGivesNothing() {
        assertEquals(SharedText("", ""), Sharing.fromShared(null, "   "))
    }

    @Test
    fun aTaskAsText() {
        val text = Sharing.task(
            title = "Paint the shed",
            details = listOf("Saturday", "Priority 1", ""),
            notes = "Green, two coats\n",
            subtasks = listOf(Subtask("Buy paint", done = true), Subtask("Tape the edges"), Subtask(" ")),
        )
        assertEquals(
            "Paint the shed\nSaturday · Priority 1\n\nGreen, two coats\n\n[x] Buy paint\n[ ] Tape the edges",
            text,
        )
        assertEquals("[x] Done already", Sharing.task("Done already", emptyList(), "", emptyList(), done = true))
        assertEquals("Tidy up", Sharing.task("Tidy up", emptyList(), " ", listOf(Subtask(" "))))
    }

    @Test
    fun aPageAsAChecklist() {
        val text = Sharing.page(
            title = "Today · Thursday, Dec 10",
            groups = listOf("Overdue" to listOf("Pay rent — Dec 8"), null to listOf("Water the plants", "Call mum"), "Empty" to emptyList()),
            emptyText = "Nothing to do",
        )
        assertEquals(
            "Today · Thursday, Dec 10\n\nOverdue\n[ ] Pay rent — Dec 8\n\n[ ] Water the plants\n[ ] Call mum",
            text,
        )
        assertEquals("Inbox\n\nNothing to do", Sharing.page("Inbox", listOf(null to emptyList()), "Nothing to do"))
    }

    @Test
    fun aLineShowsItsDateAfterADash() {
        assertEquals("Pay rent — Dec 8", Sharing.line("Pay rent", "Dec 8"))
        assertEquals("Call mum", Sharing.line("Call mum", null))
    }
}
