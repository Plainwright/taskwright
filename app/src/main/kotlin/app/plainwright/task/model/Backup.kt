package app.plainwright.task.model

import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A TaskWright backup: one JSON file with every list and every task, done and trashed ones included, with their
 * dates, times, reminders, repeats and sub-tasks.
 *
 * The layout is shared by all Plainwright apps: `format` is always "plainwright-backup", `app` says which app
 * wrote it, and `formatVersion` goes up only when an older app could no longer read the file correctly.
 * Adding a field doesn't need a new version, because readers skip fields they don't know.
 */
object Backup {
    const val FORMAT = "plainwright-backup"
    const val FORMAT_VERSION = 1
    const val APP = "taskwright"
    const val MIME_TYPE = "application/json"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    /** The name the system file picker suggests, like "TaskWright backup 2026-12-18.json". */
    fun fileName(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        "TaskWright backup ${Instant.ofEpochMilli(now).atZone(zone).toLocalDate()}.json"

    fun write(
        lists: List<TaskList>,
        tasks: List<Task>,
        appVersion: String,
        now: Long,
        sections: List<Section> = emptyList(),
    ): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            format = FORMAT,
            formatVersion = FORMAT_VERSION,
            app = APP,
            appVersion = appVersion,
            exportedAt = Instant.ofEpochMilli(now).toString(),
            lists = lists.map { it.toBackup() },
            sections = sections.map { BackupSection(it.id, it.listId, it.name, it.position, it.collapsed, it.createdAt, it.updatedAt) },
            tasks = tasks.map { it.toBackup() },
        ),
    )

    /** Reads a backup file. Never throws: a file it can't use comes back as one of the [ReadResult] failures. */
    fun read(text: String): ReadResult {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (e: Exception) {
            null
        } ?: return if (text.contains("\"$FORMAT\"")) ReadResult.Damaged else ReadResult.NotABackup

        if (root.string("format") != FORMAT) return ReadResult.NotABackup
        val app = root.string("app")
        if (app != APP) return ReadResult.OtherApp(app.orEmpty())
        val version = root["formatVersion"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
            ?: return ReadResult.Damaged
        if (version > FORMAT_VERSION) return ReadResult.NewerFormat
        if (version < 1) return ReadResult.Damaged

        val file = try {
            json.decodeFromJsonElement(BackupFile.serializer(), root)
        } catch (e: Exception) {
            return ReadResult.Damaged
        }
        // Something without an id can't be matched to anything; if an id shows up twice, the newer copy counts.
        val lists = file.lists
            .filter { it.id.isNotBlank() }
            .map { it.toList() }
            .groupBy { it.id }
            .map { (_, copies) -> copies.maxBy { it.updatedAt } }
        val tasks = file.tasks
            .filter { it.id.isNotBlank() }
            .map { it.toTask() }
            .groupBy { it.id }
            .map { (_, copies) -> copies.maxBy { it.updatedAt } }
        val exportedAt = runCatching { Instant.parse(file.exportedAt).toEpochMilli() }.getOrNull()
        val sections = file.sections
            .filter { it.id.isNotBlank() && it.listId.isNotBlank() && it.name.isNotBlank() }
            .map { Section(it.id, it.listId, it.name, it.position, it.collapsed, it.createdAt, it.updatedAt) }
            .groupBy { it.id }
            .map { (_, copies) -> copies.maxBy { it.updatedAt } }
        return ReadResult.Ok(BackupContents(lists, tasks, exportedAt, sections))
    }

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()

    private fun TaskList.toBackup() = BackupList(
        id = id,
        name = name,
        color = color,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun BackupList.toList() = TaskList(
        id = id,
        name = name,
        color = if (color in 0..MAX_COLOR) color else 0,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun Task.toBackup() = BackupTask(
        id = id,
        listId = listId,
        title = title,
        notes = notes,
        subtasks = subtasks,
        due = due?.let { LocalDate.ofEpochDay(it).toString() },
        time = dueTime?.let { LocalTime.of(it / 60, it % 60).format(timeFormat) },
        reminder = reminder,
        repeat = repeatRule,
        snoozedUntil = snoozedUntil,
        priority = priority,
        completedAt = completedAt,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        sectionId = sectionId,
        position = position,
        alsoRemind = schedule.reminders.filter { it != reminder },
        labels = Labels.parse(labels),
    )

    /** A part that doesn't make sense is left out, never a crash: a day that isn't a date means no day, and so on. */
    private fun BackupTask.toTask(): Task {
        val day = due?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
        val minutes = time?.let { runCatching { LocalTime.parse(it).let { t -> t.hour * 60 + t.minute } }.getOrNull() }
        val schedule = Schedule(
            due = day,
            time = minutes,
            reminder = reminder?.takeIf { it in 0..MAX_REMINDER },
            repeat = Repeat.parse(repeat),
            alsoRemind = alsoRemind.filter { it in 0..MAX_REMINDER },
        ).let { it.withReminders(it.reminders) }
        return Task(
            id = id,
            listId = listId.ifBlank { TaskList.INBOX_ID },
            title = title,
            notes = notes,
            subtasks = subtasks,
            priority = priority.coerceIn(0, 3),
            completedAt = completedAt,
            createdAt = createdAt,
            updatedAt = updatedAt,
            deletedAt = deletedAt,
            sectionId = sectionId?.ifBlank { null },
            position = position,
            labels = Labels.format(labels),
        ).withSchedule(schedule).let { it.copy(snoozedUntil = snoozedUntil.takeIf { _ -> it.reminder != null }) }
    }

    private const val MAX_COLOR = 8

    /** A reminder at most a week before; anything earlier isn't one TaskWright could have set. */
    private const val MAX_REMINDER = 7 * 24 * 60
}

/** What a backup holds. [exportedAt] is when it was made, if the file says so. */
data class BackupContents(
    val lists: List<TaskList>,
    val tasks: List<Task>,
    val exportedAt: Long?,
    val sections: List<Section> = emptyList(),
)

sealed interface ReadResult {
    data class Ok(val contents: BackupContents) : ReadResult
    /** Not JSON, or JSON that isn't a Plainwright backup. */
    data object NotABackup : ReadResult
    /** A backup from another Plainwright app, named by [app]. */
    data class OtherApp(val app: String) : ReadResult
    /** Written by a newer TaskWright in a layout this one doesn't know. */
    data object NewerFormat : ReadResult
    /** Looks like a TaskWright backup but parts are missing or broken. */
    data object Damaged : ReadResult
}

/** How a backup goes onto the phone. */
enum class RestoreMode {
    /** Adds the backup to what's on the phone, keeping whichever copy of a task or list changed last. */
    MERGE,
    /** Deletes every task and list on the phone first, then puts in the backup's. */
    REPLACE,
}

/**
 * What restoring a backup will do: write [lists], [sections] and [tasks] (after deleting everything first, when [mode] is
 * [RestoreMode.REPLACE]), and how many tasks were [added], [updated] or [unchanged].
 */
data class RestorePlan(
    val mode: RestoreMode,
    val lists: List<TaskList>,
    val tasks: List<Task>,
    val added: Int,
    val updated: Int,
    val unchanged: Int,
    val sections: List<Section> = emptyList(),
)

/**
 * Works out a restore, apart from Android so every case can be tested.
 *
 * Merge never deletes anything. A list, section or task the phone doesn't have is added. One on both keeps the copy that
 * changed last (by `updatedAt`); when the phone's copy is as new or newer, it stays as it is.
 *
 * Replace puts the backup's lists and tasks in place of everything on the phone. The Inbox is always there: the
 * backup's if it has one, otherwise a new one named [inboxName].
 *
 * Either way, a restored task whose list is nowhere to be found goes to the Inbox, one whose section isn't in its list is
 * under none, and a snooze that has already
 * ended at [now] is dropped. Reminders come from each task's day, time and reminder, so they are set again from the
 * restored tasks; one whose time has passed doesn't ring again.
 */
fun planRestore(
    mode: RestoreMode,
    phoneLists: List<TaskList>,
    phoneTasks: List<Task>,
    backup: BackupContents,
    inboxName: String,
    now: Long = System.currentTimeMillis(),
    phoneSections: List<Section> = emptyList(),
): RestorePlan {
    /** [sectionLists] is the list each section there will be is in. */
    fun Task.tidy(listIds: Set<String>, sectionLists: Map<String, String>): Task {
        val list = if (listId in listIds) listId else TaskList.INBOX_ID
        return copy(
            listId = list,
            sectionId = sectionId?.takeIf { sectionLists[it] == list },
            snoozedUntil = snoozedUntil?.takeIf { it > now },
        )
    }

    if (mode == RestoreMode.REPLACE) {
        val lists = backup.lists.toMutableList()
        if (lists.none { it.isInbox }) lists += TaskList(TaskList.INBOX_ID, inboxName, createdAt = 0, updatedAt = 0)
        val ids = lists.map { it.id }.toSet()
        val sections = backup.sections.filter { it.listId in ids }
        val sectionLists = sections.associate { it.id to it.listId }
        return RestorePlan(mode, lists, backup.tasks.map { it.tidy(ids, sectionLists) }, backup.tasks.size, 0, 0, sections)
    }

    val myLists = phoneLists.associateBy { it.id }
    val lists = backup.lists.filter { list -> myLists[list.id].let { it == null || list.updatedAt > it.updatedAt } }
    val listIds = myLists.keys + lists.map { it.id } + TaskList.INBOX_ID
    val mySections = phoneSections.associateBy { it.id }
    val sections = backup.sections.filter { section ->
        section.listId in listIds && mySections[section.id].let { it == null || section.updatedAt > it.updatedAt }
    }
    val sectionLists = phoneSections.associate { it.id to it.listId } + sections.associate { it.id to it.listId }
    val myTasks = phoneTasks.associateBy { it.id }
    val tasks = mutableListOf<Task>()
    var added = 0
    var updated = 0
    var unchanged = 0
    for (task in backup.tasks) {
        val mine = myTasks[task.id]
        when {
            mine == null -> { tasks += task.tidy(listIds, sectionLists); added++ }
            task.updatedAt > mine.updatedAt -> { tasks += task.tidy(listIds, sectionLists); updated++ }
            else -> unchanged++
        }
    }
    return RestorePlan(mode, lists, tasks, added, updated, unchanged, sections)
}

@Serializable
private data class BackupFile(
    val format: String,
    val formatVersion: Int,
    val app: String,
    val appVersion: String = "",
    val exportedAt: String = "",
    val lists: List<BackupList> = emptyList(),
    /** Added in TaskWright 0.3.0; older backups simply don't have it. */
    val sections: List<BackupSection> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
)

/** One heading inside the list [listId]. Tasks point at it by its id; they show smallest [position] first. */
@Serializable
private data class BackupSection(
    val id: String,
    val listId: String = "",
    val name: String = "",
    val position: Double = 0.0,
    val collapsed: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

/** One list. Times are milliseconds since 1970 (UTC), exactly as the phone stores them. */
@Serializable
private data class BackupList(
    /** "inbox" for the Inbox. */
    val id: String,
    val name: String = "",
    /** 0 is no colour; 1 to 8 are TaskWright's list colours. */
    val color: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

/**
 * One task. Moments (`createdAt` and the like) are milliseconds since 1970 (UTC), exactly as the phone stores them;
 * the day and time are as they show on the phone's clock, so a task at 9:00 is at 9:00 wherever it's restored.
 */
@Serializable
private data class BackupTask(
    val id: String,
    /** The list's id; "inbox" for the Inbox. */
    val listId: String = TaskList.INBOX_ID,
    val title: String = "",
    /** The description. */
    val notes: String = "",
    /** One sub-task per line: "[ ] open" or "[x] done". */
    val subtasks: String = "",
    /** The day it's due, such as "2026-12-18", or null. */
    val due: String? = null,
    /** A time that day, 24-hour, such as "09:30", or null for any time that day. */
    val time: String? = null,
    /** How many minutes before the time the reminder shows (0 is at the time), or null for no reminder. */
    val reminder: Int? = null,
    /**
     * How it repeats, or null: "day:N", "weekday:N", "week:N" (every N of those), or "month:N:D", "year:N:D" (every
     * N months or years, on day D of the month). Since TaskWright 0.4.0 also "days:N:135": every N weeks on those days, where
     * 1 is Monday.
     */
    val repeat: String? = null,
    /** When a snoozed reminder shows again, or null. */
    val snoozedUntil: Long? = null,
    /** 0 none, then 1 low (Priority 3), 2 medium (Priority 2), 3 high (Priority 1). */
    val priority: Int = 0,
    /** When it was ticked off, or null. */
    val completedAt: Long? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    /** When it went to the Trash, or null. */
    val deletedAt: Long? = null,
    /** The section it is under, or null. Added in TaskWright 0.3.0. */
    val sectionId: String? = null,
    /** Its place in your own order, or null if it was never moved. Added in TaskWright 0.3.0. */
    val position: Double? = null,
    /** More reminders, in minutes before the time as well. Added in TaskWright 0.4.0. */
    val alsoRemind: List<Int> = emptyList(),
    /** Added in TaskWright 0.4.0. */
    val labels: List<String> = emptyList(),
)
