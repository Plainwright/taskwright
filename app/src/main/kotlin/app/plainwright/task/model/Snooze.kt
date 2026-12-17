package app.plainwright.task.model

import app.plainwright.task.data.Task
import java.time.ZoneId

/** The ways to snooze a reminder. The reminder itself offers the first two; the task sheet offers all three. */
enum class SnoozeChoice {
    TEN_MINUTES,
    ONE_HOUR,
    /** Tomorrow morning at [Snooze.TOMORROW_TIME], on the phone's clock. */
    TOMORROW,
}

/**
 * Snoozing a reminder shows it again later without moving the task: its day and time stay as they are, so a task
 * snoozed past its time is late, as it should be. A snoozed reminder is kept with the task, so it rings after the
 * phone restarts like any other, and ends when the task's day, time or reminder change or the task is completed.
 */
object Snooze {
    /** "Tomorrow" means tomorrow at 9:00, where the phone is. */
    const val TOMORROW_TIME = 9 * 60

    private const val MINUTE = 60_000L

    /** When a reminder snoozed at [now] with [choice] shows again. */
    fun until(choice: SnoozeChoice, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long = when (choice) {
        SnoozeChoice.TEN_MINUTES -> now + 10 * MINUTE
        SnoozeChoice.ONE_HOUR -> now + 60 * MINUTE
        SnoozeChoice.TOMORROW -> ReminderTimes.at(today(now, zone).plusDays(1).toEpochDay(), TOMORROW_TIME, 0, zone)
    }

    /**
     * Whether [task]'s reminder can be snoozed at [now]: it has a reminder, isn't done or in the Trash, and the
     * reminder has already rung or is snoozed now. A reminder still to come isn't snoozed; there's nothing to put off.
     */
    fun canSnooze(task: Task, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val own = ReminderTimes.own(task, zone) ?: return false
        return own <= now || isSnoozed(task, now, zone)
    }

    /** True while [task]'s reminder is snoozed to a time still to come at [now]. */
    fun isSnoozed(task: Task, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val until = task.snoozedUntil ?: return false
        val own = ReminderTimes.own(task, zone) ?: return false
        return until > own && until > now
    }
}
