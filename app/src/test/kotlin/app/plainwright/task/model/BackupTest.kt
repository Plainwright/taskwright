package app.plainwright.task.model

import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BackupTest {
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()
    private val now = 1_765_324_800_000 // 2025-12-10T00:00:00Z

    private val lists = listOf(
        TaskList(TaskList.INBOX_ID, "Inbox", createdAt = 0, updatedAt = 0),
        TaskList("work", "Work ✓", color = 6, createdAt = 1, updatedAt = 2),
        TaskList("home", "Home \"sweet\" home", color = 2, createdAt = 3, updatedAt = 4),
    )
    private val tasks = listOf(
        // Every field set: a day, a time, a reminder, a repeat, a snooze, sub-tasks and a priority.
        Task(
            id = "a",
            listId = "work",
            title = "Pay rent",
            notes = "line one\n\"quoted\" and ünïcode ✓",
            subtasks = "[ ] Transfer\n[x] Check balance",
            due = day("2026-12-31"),
            dueTime = 9 * 60 + 30,
            reminder = 15,
            repeatRule = "month:1:31",
            snoozedUntil = now + 600_000,
            priority = 3,
            createdAt = 10,
            updatedAt = 20,
        ),
        // Done, no time.
        Task("b", TaskList.INBOX_ID, "Milk", due = day("2026-02-28"), completedAt = 30, createdAt = 11, updatedAt = 31),
        // In the Trash, every weekday at midnight.
        Task(
            "c", "home", "Water plants", due = day("2026-12-14"), dueTime = 0, reminder = 0, repeatRule = "weekday:2",
            createdAt = 12, updatedAt = 40, deletedAt = 41,
        ),
        // No date at all, every year on the 29th (ignored without a day).
        Task("d", "home", "", createdAt = 13, updatedAt = 50, priority = 1),
    )

    @Test
    fun roundTripKeepsEveryListTaskAndField() {
        val text = Backup.write(lists, tasks, "0.2.0", now = now)
        val result = Backup.read(text)
        assertTrue(result is ReadResult.Ok)
        val contents = (result as ReadResult.Ok).contents
        assertEquals(lists, contents.lists)
        assertEquals(tasks, contents.tasks)
        assertEquals(now, contents.exportedAt)
        assertTrue(text.contains("\"format\": \"plainwright-backup\""))
        assertTrue(text.contains("\"formatVersion\": 1"))
        assertTrue(text.contains("\"app\": \"taskwright\""))
        assertTrue(text.contains("\"appVersion\": \"0.2.0\""))
        assertTrue(text.contains("\"exportedAt\": \"2025-12-10T00:00:00Z\""))
        // Days and times are written the way people read them.
        assertTrue(text.contains("\"due\": \"2026-12-31\""))
        assertTrue(text.contains("\"time\": \"09:30\""))
        assertTrue(text.contains("\"time\": \"00:00\""))
        assertTrue(text.contains("\"repeat\": \"month:1:31\""))
    }

    @Test
    fun aRoundTripThroughARestoreGivesTheSameTasks() {
        val contents = (Backup.read(Backup.write(lists, tasks, "0.2.0", now)) as ReadResult.Ok).contents
        val plan = planRestore(RestoreMode.REPLACE, emptyList(), emptyList(), contents, "Inbox", now)
        assertEquals(lists, plan.lists)
        assertEquals(tasks, plan.tasks)
        // And the reminder is where it was: 15 minutes before 9:30 on Dec 31, unless snoozed later.
        val restored = plan.tasks.first { it.id == "a" }
        assertEquals(ReminderTimes.at(day("2026-12-31"), 570, 15, ZoneOffset.UTC), ReminderTimes.own(restored, ZoneOffset.UTC))
    }

    @Test
    fun fileNameHasTheDate() {
        assertEquals("TaskWright backup 2025-12-10.json", Backup.fileName(now, ZoneOffset.UTC))
    }

    @Test
    fun mergeAddsMissingThingsAndKeepsTheNewerCopy() {
        val phoneLists = listOf(
            TaskList(TaskList.INBOX_ID, "Inbox", createdAt = 0, updatedAt = 0),
            TaskList("work", "Work, renamed later", createdAt = 1, updatedAt = 99),
        )
        val phone = listOf(
            Task("a", "work", "phone, older", createdAt = 1, updatedAt = 5),
            Task("b", title = "phone, newer", createdAt = 2, updatedAt = 50),
            Task("c", title = "same", createdAt = 3, updatedAt = 30),
            Task("x", title = "only on phone", createdAt = 4, updatedAt = 1),
        )
        val backup = BackupContents(
            lists = listOf(
                TaskList("work", "Work", createdAt = 1, updatedAt = 2),
                TaskList("home", "Home", createdAt = 3, updatedAt = 4),
            ),
            tasks = listOf(
                Task("a", "work", "backup, newer", createdAt = 1, updatedAt = 10),
                Task("b", title = "backup, older", createdAt = 2, updatedAt = 20),
                Task("c", title = "same", createdAt = 3, updatedAt = 30),
                Task("n", "home", "new", createdAt = 5, updatedAt = 60),
            ),
            exportedAt = null,
        )
        val plan = planRestore(RestoreMode.MERGE, phoneLists, phone, backup, "Inbox", now)
        assertEquals(1, plan.added)
        assertEquals(1, plan.updated)
        assertEquals(2, plan.unchanged)
        // The phone's Work was renamed after the backup, so it stays; Home is new.
        assertEquals(listOf("home"), plan.lists.map { it.id })
        assertEquals(listOf("backup, newer", "new"), plan.tasks.map { it.title })
        // Merge never deletes: "x" isn't in the backup and isn't touched.
        assertTrue(plan.tasks.none { it.id == "x" })
    }

    @Test
    fun mergingTheSameBackupTwiceChangesNothing() {
        val contents = BackupContents(lists, tasks, now)
        val first = planRestore(RestoreMode.MERGE, emptyList(), emptyList(), contents, "Inbox", now)
        assertEquals(4, first.added)
        val second = planRestore(RestoreMode.MERGE, first.lists, first.tasks, contents, "Inbox", now)
        assertEquals(RestorePlan(RestoreMode.MERGE, emptyList(), emptyList(), 0, 0, 4), second)
    }

    @Test
    fun replaceTakesTheBackupAsItIsAndAlwaysHasAnInbox() {
        val phone = listOf(Task("x", title = "only on phone", createdAt = 4, updatedAt = 1))
        val backup = BackupContents(
            lists = listOf(TaskList("home", "Home", createdAt = 3, updatedAt = 4)),
            tasks = listOf(Task("n", "home", "new", createdAt = 5, updatedAt = 60)),
            exportedAt = null,
        )
        val plan = planRestore(RestoreMode.REPLACE, lists, phone, backup, "Inbox", now)
        assertEquals(listOf("home", TaskList.INBOX_ID), plan.lists.map { it.id })
        assertEquals("Inbox", plan.lists.last().name)
        assertEquals(listOf("n"), plan.tasks.map { it.id })
        assertEquals(1, plan.added)
    }

    @Test
    fun aTaskWhoseListIsGoneGoesToTheInbox() {
        val backup = BackupContents(
            lists = emptyList(),
            tasks = listOf(Task("n", "deleted-list", "orphan", createdAt = 5, updatedAt = 60)),
            exportedAt = null,
        )
        for (mode in RestoreMode.entries) {
            val plan = planRestore(mode, emptyList(), emptyList(), backup, "Inbox", now)
            assertEquals(TaskList.INBOX_ID, plan.tasks.single().listId)
        }
        // Merging into a phone that has the list keeps it there.
        val plan = planRestore(RestoreMode.MERGE, listOf(TaskList("deleted-list", "Back", createdAt = 0, updatedAt = 0)), emptyList(), backup, "Inbox", now)
        assertEquals("deleted-list", plan.tasks.single().listId)
    }

    @Test
    fun aSnoozeThatHasEndedIsDropped() {
        val task = Task("a", due = day("2025-12-09"), dueTime = 540, reminder = 0, createdAt = 1, updatedAt = 2)
        val backup = BackupContents(emptyList(), listOf(task.copy(snoozedUntil = now - 1), task.copy(id = "b", snoozedUntil = now + 1)), null)
        val plan = planRestore(RestoreMode.MERGE, emptyList(), emptyList(), backup, "Inbox", now)
        assertNull(plan.tasks.first { it.id == "a" }.snoozedUntil)
        assertEquals(now + 1, plan.tasks.first { it.id == "b" }.snoozedUntil)
    }

    @Test
    fun partsThatDontMakeSenseAreLeftOut() {
        val text = """
            {"format": "plainwright-backup", "formatVersion": 1, "app": "taskwright", "somethingNew": [1, 2],
             "lists": [{"id": "l", "name": "L", "color": 42}, {"id": "", "name": "no id"}],
             "tasks": [
               {"id": "bad-day", "due": "31/12/2026", "time": "09:00", "reminder": 0, "repeat": "week:1", "createdAt": 1, "updatedAt": 1},
               {"id": "bad-time", "due": "2026-12-31", "time": "25:99", "reminder": 0, "createdAt": 1, "updatedAt": 1},
               {"id": "odd", "due": "2026-12-31", "time": "08:15", "reminder": -5, "repeat": "fortnight", "priority": 9,
                "listId": "", "createdAt": 1, "updatedAt": 1, "futureField": true},
               {"id": "", "title": "no id"},
               {"id": "twice", "title": "older", "createdAt": 1, "updatedAt": 1},
               {"id": "twice", "title": "newer", "createdAt": 1, "updatedAt": 2}
             ]}
        """.trimIndent()
        val contents = (Backup.read(text) as ReadResult.Ok).contents
        assertEquals(listOf(TaskList("l", "L", color = 0, createdAt = 0, updatedAt = 0)), contents.lists)
        val byId = contents.tasks.associateBy { it.id }
        assertEquals(setOf("bad-day", "bad-time", "odd", "twice"), byId.keys)
        // No day means no time, reminder or repeat either.
        with(byId.getValue("bad-day")) { assertNull(due); assertNull(dueTime); assertNull(reminder); assertNull(repeatRule) }
        // No time means no reminder.
        with(byId.getValue("bad-time")) { assertEquals(day("2026-12-31"), due); assertNull(dueTime); assertNull(reminder) }
        with(byId.getValue("odd")) {
            assertEquals(8 * 60 + 15, dueTime)
            assertNull(reminder)
            assertNull(repeatRule)
            assertEquals(3, priority)
            assertEquals(TaskList.INBOX_ID, listId)
        }
        assertEquals("newer", byId.getValue("twice").title)
    }

    @Test
    fun rejectsFilesThatArentTaskWrightBackups() {
        assertEquals(ReadResult.NotABackup, Backup.read(""))
        assertEquals(ReadResult.NotABackup, Backup.read("not json at all"))
        assertEquals(ReadResult.NotABackup, Backup.read("[1, 2, 3]"))
        assertEquals(ReadResult.NotABackup, Backup.read("""{"tasks": []}"""))
        assertEquals(ReadResult.NotABackup, Backup.read("""{"format": "something-else", "app": "taskwright", "formatVersion": 1}"""))
        assertEquals(
            ReadResult.OtherApp("notewright"),
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 1, "app": "notewright", "notes": []}"""),
        )
        assertEquals(
            ReadResult.NewerFormat,
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 2, "app": "taskwright", "tasks": []}"""),
        )
        assertEquals(ReadResult.Damaged, Backup.read("""{"format": "plainwright-backup", "app": "taskwright"}"""))
        assertEquals(ReadResult.Damaged, Backup.read("""{"format": "plainwright-backup", "formatVersion": 0, "app": "taskwright"}"""))
        assertEquals(
            ReadResult.Damaged,
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 1, "app": "taskwright", "tasks": [{"title": "no id"}]}"""),
        )
        assertEquals(
            ReadResult.Damaged,
            Backup.read("""{"format": "plainwright-backup", "formatVersion": 1, "app": "taskwright", "tasks": "oops"}"""),
        )
        // Cut off halfway, as a copy that didn't finish would be.
        val whole = Backup.write(lists, tasks, "0.2.0", now)
        assertEquals(ReadResult.Damaged, Backup.read(whole.substring(0, whole.length / 2)))
    }

    @Test
    fun anEmptyBackupReadsAsEmpty() {
        val contents = (Backup.read(Backup.write(emptyList(), emptyList(), "0.2.0", now)) as ReadResult.Ok).contents
        assertTrue(contents.lists.isEmpty())
        assertTrue(contents.tasks.isEmpty())
    }
}
