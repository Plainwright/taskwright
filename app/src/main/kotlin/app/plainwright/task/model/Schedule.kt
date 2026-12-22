package app.plainwright.task.model

import app.plainwright.task.data.Task
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * When a task is due and what happens then: the day ([due], an epoch day), a time on that day ([time], minutes after
 * midnight), a reminder ([reminder], minutes before that time) and a repeat. Times are clock times where the phone is:
 * a task at 9:00 is at 9:00 wherever you take the phone.
 *
 * The rules that keep it sensible: no day means no time, reminder or repeat; no time means no reminder.
 */
data class Schedule(
    val due: Long? = null,
    val time: Int? = null,
    val reminder: Int? = null,
    val repeat: Repeat? = null,
) {
    val date: LocalDate? get() = due?.let(LocalDate::ofEpochDay)

    /** A new day, keeping the time, reminder and repeat; the repeat counts from the new day. No day clears them all. */
    fun withDate(day: Long?): Schedule {
        if (day == null) return Schedule()
        val date = LocalDate.ofEpochDay(day)
        return copy(due = day, repeat = repeat?.anchoredTo(date))
    }

    /**
     * A new time, or none. A task that gets a time for the first time gets a reminder at that time, as people expect;
     * changing the time keeps whatever reminder was chosen, and removing it removes the reminder. A task with no day
     * is put on [today].
     */
    fun withTime(minutes: Int?, today: LocalDate): Schedule {
        if (minutes == null) return copy(time = null, reminder = null)
        require(minutes in 0 until MINUTES_PER_DAY) { "time must be within the day" }
        val base = if (due == null) withDate(today.toEpochDay()) else this
        return base.copy(time = minutes, reminder = if (time == null) ReminderTimes.AT_TIME else reminder)
    }

    /** A reminder [minutes] before the time, or none. Without a time there is nothing to remind at. */
    fun withReminder(minutes: Int?): Schedule = if (time == null) copy(reminder = null) else copy(reminder = minutes)

    /**
     * A repeat, or none. A task with no day starts today; one set to repeat on weekdays that falls on a weekend
     * moves to the Monday after.
     */
    fun withRepeat(rule: Repeat?, today: LocalDate): Schedule {
        if (rule == null) return copy(repeat = null)
        var start = date ?: today
        if (rule.unit == RepeatUnit.WEEKDAY) start = Repeat.weekdayOnOrAfter(start)
        return copy(due = start.toEpochDay(), repeat = rule.anchoredTo(start))
    }

    companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}

val Task.schedule: Schedule get() = Schedule(due, dueTime, reminder, Repeat.parse(repeatRule))

/**
 * This task with [s] as its day, time, reminder and repeat, tidied by the rules above. A new day, time or reminder
 * ends a snooze: the reminder is at its new time instead.
 */
fun Task.withSchedule(s: Schedule): Task {
    val due = s.due
    val time = if (due == null) null else s.time
    val reminder = if (time == null) null else s.reminder
    val moved = due != this.due || time != dueTime || reminder != this.reminder
    return copy(
        due = due,
        dueTime = time,
        reminder = reminder,
        repeatRule = if (due == null) null else s.repeat?.encode(),
        snoozedUntil = if (moved) null else snoozedUntil,
    )
}

val Task.repeats: Boolean get() = due != null && Repeat.parse(repeatRule) != null

/**
 * Ticks a task off at [now]. A repeating task isn't finished: it moves to its next date (see [Repeat.next]) and its
 * sub-tasks are unticked for next time. Any other task is marked done. Either way a snoozed reminder is over.
 */
fun Task.completed(now: Long, zone: ZoneId = ZoneId.systemDefault()): Task {
    val rule = Repeat.parse(repeatRule)
    val day = due
    if (rule == null || day == null) return copy(completedAt = now, snoozedUntil = null, updatedAt = now)
    val next = rule.next(LocalDate.ofEpochDay(day), today(now, zone))
    return copy(
        due = next.toEpochDay(),
        subtasks = Subtasks.untickAll(subtasks),
        completedAt = null,
        snoozedUntil = null,
        updatedAt = now,
    )
}

/** A clock time, such as "9:00 AM" or "21:05", as the phone is set to show times. */
fun timeText(minutes: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String =
    LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale))

/** True once a task due [due] at [time] is late, seen from [today] at [nowMinute] minutes after midnight. */
fun isLate(due: Long, time: Int?, today: LocalDate, nowMinute: Int): Boolean {
    val t = today.toEpochDay()
    return due < t || (due == t && time != null && time < nowMinute)
}

/** The reminder choices offered, in minutes before the task's time. */
object ReminderTimes {
    const val AT_TIME = 0
    val choices = listOf(AT_TIME, 5, 10, 15, 30, 60, 120, 24 * 60)

    /**
     * The moment a reminder for a task due on [due] at [time] should show, [before] minutes early, where the phone is.
     * A time that doesn't exist on that day, in the hour skipped when clocks go forward, is taken as the time it
     * becomes; a time that happens twice, when clocks go back, is the first of the two.
     */
    fun at(due: Long, time: Int, before: Int, zone: ZoneId): Long =
        LocalDate.ofEpochDay(due).atTime(time / 60, time % 60).atZone(zone).toInstant().toEpochMilli() - before * 60_000L

    /**
     * When [task]'s reminder should show, or null when it has none: no time, no reminder, done, or in the Trash.
     * A snoozed reminder shows when the snooze ends, never earlier than its own time (see [Snooze]).
     */
    fun at(task: Task, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val own = own(task, zone) ?: return null
        val snoozed = task.snoozedUntil
        return if (snoozed != null && snoozed > own) snoozed else own
    }

    /** When [task]'s reminder is set for, leaving any snooze aside; null as for [at]. */
    fun own(task: Task, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (task.completedAt != null || task.deletedAt != null) return null
        val due = task.due ?: return null
        val time = task.dueTime ?: return null
        val before = task.reminder ?: return null
        return at(due, time, before, zone)
    }
}
