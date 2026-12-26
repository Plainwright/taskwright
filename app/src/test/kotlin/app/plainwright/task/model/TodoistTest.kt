package app.plainwright.task.model

import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TodoistTest {
    /** A Wednesday, 10:30 in the morning. */
    private val now = LocalDateTime.of(2026, 12, 23, 10, 30)
    private val millis = 1_800_000_000_000
    private val head = "TYPE,CONTENT,DESCRIPTION,PRIORITY,INDENT,AUTHOR,RESPONSIBLE,DATE,DATE_LANG,TIMEZONE,DURATION,DURATION_UNIT,DEADLINE,DEADLINE_LANG,IS_COLLAPSED"

    private fun read(vararg rows: String, name: String = "Home [220474322].csv", header: String = head) =
        Todoist.read((listOf(header) + rows).joinToString("\r\n").toByteArray(), name, now, millis)

    private fun day(text: String) = LocalDate.parse(text).toEpochDay()

    @Test
    fun aProjectBecomesAListWithItsSections() {
        val import = read(
            "task,Buy paint,,4,1,Me (1),,,en,Europe/Oslo,,None,,,",
            ",,,,,,,,,,,,,,",
            "section,Kitchen,,,,,,,,,,,,,TRUE",
            "task,Fix the tap,Under the sink,1,1,Me (1),,,en,Europe/Oslo,,None,,,",
        )!!
        val list = import.lists.single()
        assertEquals("Home", list.name)
        assertEquals(listOf("Kitchen" to true), import.sections.map { it.name to it.collapsed })
        val (paint, tap) = import.tasks
        assertEquals(listOf(list.id, list.id), import.tasks.map { it.listId })
        assertNull(paint.sectionId)
        assertEquals(import.sections.single().id, tap.sectionId)
        assertEquals("Under the sink", tap.notes)
        assertTrue("tasks keep their order", paint.createdAt < tap.createdAt)
    }

    @Test
    fun oneIsTheHighestPriorityInTheFile() {
        val import = read("task,a,,1,1", "task,b,,2,1", "task,c,,3,1", "task,d,,4,1", "task,e,,,1")!!
        assertEquals(listOf(Priority.HIGH, Priority.MEDIUM, Priority.LOW, Priority.NONE, Priority.NONE), import.tasks.map { Priority.of(it.priority) })
    }

    @Test
    fun indentedTasksBecomeSubtasksAndNothingIsLost() {
        val task = read("task,Trip,,4,1", "task,Pack @home,Not the red bag,4,2,,,tomorrow", "task,Socks,,4,3", "note,Ask Kim,,,")!!.tasks.single()
        assertEquals(listOf("Pack @home (tomorrow)", "Socks"), Subtasks.parse(task.subtasks).map { it.text })
        assertEquals("Pack: Not the red bag\n\nAsk Kim", task.notes)
    }

    @Test
    fun labelsAreTakenOutOfTheName() {
        val import = read("task,Call Kim @phone @waiting-for,,4,1", "task,Mail a@b.example,,4,1", "task,@home,,4,1")!!
        assertEquals(listOf("Call Kim", "Mail a@b.example", "@home"), import.tasks.map { it.title })
        assertEquals(listOf("phone", "waiting-for"), Labels.parse(import.tasks[0].labels))
        assertEquals("", import.tasks[1].labels)
    }

    private fun check(text: String, due: String, time: Int? = null, repeat: Repeat? = null) {
        val s = Todoist.schedule(text, now)
        assertNotNull(text, s)
        assertEquals(text, day(due), s!!.due)
        assertEquals(text, time, s.time)
        assertEquals(text, repeat, s.repeat)
    }

    @Test
    fun datesTheWayTodoistWritesThem() {
        check("2026-12-30", "2026-12-30")
        check("30 Dec", "2026-12-30")
        check("Jan 5 2027 at 9am", "2027-01-05", 9 * 60)
        check("tomorrow at 17:30", "2026-12-24", 17 * 60 + 30)
        check("every day", "2026-12-23", repeat = Repeat(RepeatUnit.DAY, 1, 23))
        check("every! 3 days", "2026-12-23", repeat = Repeat(RepeatUnit.DAY, 3, 23))
        check("daily at 8am", "2026-12-23", 8 * 60, Repeat(RepeatUnit.DAY, 1, 23))
        check("every mon, thu at 9:00", "2026-12-24", 9 * 60, Repeat(RepeatUnit.DAYS, anchorDay = 24, days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)))
        check("every 31st", "2026-12-31", repeat = Repeat(RepeatUnit.MONTH, 1, 31))
        check("every 5 at 10:00", "2027-01-05", 10 * 60, Repeat(RepeatUnit.MONTH, 1, 5))
        check("every 2 jan", "2027-01-02", repeat = Repeat(RepeatUnit.YEAR, 1, 2))
    }

    @Test
    fun aDateItCantReadStaysAsWords() {
        for (text in listOf("jeden Montag", "every 3rd friday", "every day starting 5 jan", "every 45", "sometime")) assertNull(text, Todoist.schedule(text, now))
        val import = read("task,Bins,Blue one,4,1,,,jeden Montag,de")!!
        assertEquals(1, import.unreadDates)
        assertNull(import.tasks.single().due)
        assertEquals("Blue one\n\nTodoist: jeden Montag", import.tasks.single().notes)
    }

    @Test
    fun deadlinesAndAttachmentsGoInTheDescription() {
        val file = "\"See this [[file {\"\"file_name\"\": \"\"plan.pdf\"\", \"\"file_url\"\": \"\"https:\\/\\/files.example\\/1\"\"}]]\""
        val task = read("task,Plan,,4,1,,,,,,,,2027-01-10,en,", "note,$file,,,")!!.tasks.single()
        assertEquals("Deadline: 2027-01-10\n\nSee this plan.pdf https://files.example/1", task.notes)
    }

    @Test
    fun quotesLinesAndSemicolons() {
        assertEquals(listOf(listOf("a", "b, \"c\"\nd", "")), Todoist.csv("\uFEFFa,\"b, \"\"c\"\"\r\nd\",\r\n\r\n"))
        val import = read("task;One, two;;4;1", header = "TYPE;CONTENT;DESCRIPTION;PRIORITY;INDENT")!!
        assertEquals("One, two", import.tasks.single().title)
    }

    @Test
    fun aBackupHoldsEveryProjectAndTheInboxStaysTheInbox() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, row) in listOf("Inbox [1].csv" to "task,Milk,,4,1", "Work [2].csv" to "task,Report,,4,1", "readme.txt" to "x")) {
                zip.putNextEntry(ZipEntry(name))
                zip.write("$head\n$row\n".toByteArray())
                zip.closeEntry()
            }
        }
        val import = Todoist.read(out.toByteArray(), "2026-12-23 08_00.zip", now, millis)!!
        assertEquals(listOf("Work"), import.lists.map { it.name })
        assertEquals(listOf(TaskList.INBOX_ID, import.lists.single().id), import.tasks.map { it.listId })
    }

    @Test
    fun theSameFileGivesTheSameIdsAndTwinsStayApart() {
        val rows = arrayOf("section,A", "task,Same,,4,1", "task,Same,,4,1")
        val ids = { i: TodoistImport? -> i!!.tasks.map(Task::id) + i.sections.map { it.id } + i.lists.map { it.id } }
        val first = ids(read(*rows))
        assertEquals(first, ids(read(*rows)))
        assertEquals(first.size, first.toSet().size)
    }

    @Test
    fun aBoardStaysABoardAndOtherFilesAreRefused() {
        assertEquals(1, read("meta,view_style=board", "task,a,,4,1")!!.boards.size)
        assertNull(Todoist.read("Name,Price\nTea,3".toByteArray(), "shop.csv", now, millis))
        assertNull(Todoist.read(ByteArray(0), "empty.csv", now, millis))
        assertNull(Todoist.read(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 0), "bad.zip", now, millis))
    }

    @Test
    fun projectNames() {
        assertEquals("Home", Todoist.projectName("Home [220474322].csv"))
        assertEquals("Home", Todoist.projectName("backup/Home.CSV"))
        assertEquals("Plans [draft two]", Todoist.projectName("Plans [draft two].csv"))
        assertEquals("Todoist", Todoist.projectName(".csv"))
    }
}
