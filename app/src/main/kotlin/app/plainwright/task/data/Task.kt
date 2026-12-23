package app.plainwright.task.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One task. [due] is the day it's due as an epoch day (see [java.time.LocalDate.toEpochDay]), or null for no date.
 * Sub-tasks are kept in [subtasks] as plain text, one per line, `[ ] text` or `[x] text`
 * (see [app.plainwright.task.model.Subtasks]). [dueTime], [reminder] and [repeatRule] arrived in 0.0.6 (database
 * version 2); see [app.plainwright.task.model.Schedule] for how they fit together. [snoozedUntil] arrived in 0.2.0
 * (database version 3), [sectionId] and [position] in 0.3.0 (database version 4), [alsoRemind] and [labels] in 0.4.0 (database
 * version 5).
 */
@Entity(tableName = "tasks", indices = [Index("listId"), Index("deletedAt")])
data class Task(
    @PrimaryKey val id: String,
    val listId: String = TaskList.INBOX_ID,
    val title: String = "",
    val notes: String = "",
    val subtasks: String = "",
    val due: Long? = null,
    /** A time on the due day, in minutes after midnight where the phone is, or null for any time that day. */
    val dueTime: Int? = null,
    /** How many minutes before [dueTime] a reminder shows (0 is at the time), or null for no reminder. */
    val reminder: Int? = null,
    /** How the task repeats, such as `week:1` (see [app.plainwright.task.model.Repeat]), or null when it doesn't. */
    val repeatRule: String? = null,
    /**
     * When a snoozed reminder shows again, or null when it isn't snoozed (see [app.plainwright.task.model.Snooze]).
     * Changing the task's day, time or reminder, or completing it, ends the snooze.
     */
    val snoozedUntil: Long? = null,
    /** 0 none, 1 low, 2 medium, 3 high; see [app.plainwright.task.model.Priority]. */
    val priority: Int = 0,
    /** When the task was ticked off, or null while it's still to do. */
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** When the task went to the Trash, or null for a normal task. */
    val deletedAt: Long? = null,
    /** The [Section] of its list the task is under, or null for none. */
    val sectionId: String? = null,
    /** Its place in your own order, or null if it was never moved; see [app.plainwright.task.model.place]. */
    val position: Double? = null,
    /** More reminders than [reminder], in minutes before [dueTime], such as `60,1440`, or null for none. */
    val alsoRemind: String? = null,
    /** Its labels, one per line; see [app.plainwright.task.model.Labels]. */
    @ColumnInfo(defaultValue = "")
    val labels: String = "",
)

/** A list of tasks. Inbox always exists; the others are the user's own. */
@Entity(tableName = "lists")
data class TaskList(
    @PrimaryKey val id: String,
    val name: String,
    /** 0 is no colour; 1 to 8 pick one of [app.plainwright.task.ui.ListColors]. */
    val color: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val isInbox: Boolean get() = id == INBOX_ID

    companion object {
        const val INBOX_ID = "inbox"
    }
}
