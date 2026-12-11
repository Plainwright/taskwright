package app.plainwright.task.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** The day [now] falls on, where the phone is. */
fun today(now: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

/** The day [millis] falls on, where the phone is. */
fun dayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

/** How long from [now] until the next day starts where the phone is, so "today" can move on at midnight. */
fun millisUntilTomorrow(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
    val tomorrow = today(now, zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return (tomorrow - now).coerceAtLeast(1)
}

/** Where a due date stands, seen from [today]. */
enum class DueState { NONE, OVERDUE, TODAY, TOMORROW, LATER }

fun dueState(due: Long?, today: LocalDate): DueState {
    if (due == null) return DueState.NONE
    val t = today.toEpochDay()
    return when {
        due < t -> DueState.OVERDUE
        due == t -> DueState.TODAY
        due == t + 1 -> DueState.TOMORROW
        else -> DueState.LATER
    }
}

/** Which colour a due date is shown in: late, today, tomorrow, later this week, or further away. */
enum class DueTone { OVERDUE, TODAY, TOMORROW, THIS_WEEK, LATER }

fun dueTone(due: Long, today: LocalDate): DueTone {
    val t = today.toEpochDay()
    return when {
        due < t -> DueTone.OVERDUE
        due == t -> DueTone.TODAY
        due == t + 1 -> DueTone.TOMORROW
        due < t + 7 -> DueTone.THIS_WEEK
        else -> DueTone.LATER
    }
}

/** How a task row or a day heading names a date, the way people say it. */
sealed interface DueLabel {
    data object Today : DueLabel
    data object Tomorrow : DueLabel
    data object Yesterday : DueLabel
    /** Within the coming week: the day's name is enough. */
    data class Weekday(val date: LocalDate) : DueLabel
    /** Further away or longer ago this year: shown without the year. */
    data class ThisYear(val date: LocalDate) : DueLabel
    /** Another year: shown with the year. */
    data class OtherYear(val date: LocalDate) : DueLabel
}

fun dueLabel(date: LocalDate, today: LocalDate): DueLabel = when {
    date == today -> DueLabel.Today
    date == today.plusDays(1) -> DueLabel.Tomorrow
    date == today.minusDays(1) -> DueLabel.Yesterday
    date.isAfter(today) && date.isBefore(today.plusDays(7)) -> DueLabel.Weekday(date)
    date.year == today.year -> DueLabel.ThisYear(date)
    else -> DueLabel.OtherYear(date)
}

/** The quick choices offered next to the calendar. */
object QuickDates {
    fun today(today: LocalDate): LocalDate = today
    fun tomorrow(today: LocalDate): LocalDate = today.plusDays(1)
    /** The coming Saturday; on a weekend, the Saturday after, which is why it's then called "Next weekend". */
    fun thisWeekend(today: LocalDate): LocalDate = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
    /** True on Saturday and Sunday, when the weekend choice means next weekend rather than this one. */
    fun isWeekend(today: LocalDate): Boolean = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY
    /** The Monday after [today]: the start of next week. */
    fun nextWeek(today: LocalDate): LocalDate = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
}

/** The seven days of the week that holds [date], starting on [firstDay] (Sunday or Monday, as the phone prefers). */
fun weekOf(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = date.with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until 7L).map { start.plusDays(it) }
}

/** Tasks stay in the Trash for [KEEP_DAYS] days, then they are deleted for good. */
object Trash {
    const val KEEP_DAYS = 30
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Tasks that went to the Trash before this moment are due to be deleted. */
    fun cutoff(now: Long): Long = now - KEEP_DAYS * DAY_MS

    /** Days until a task that went to the Trash at [deletedAt] is deleted, rounded up. */
    fun daysLeft(deletedAt: Long, now: Long): Int {
        val ms = deletedAt + KEEP_DAYS * DAY_MS - now
        return if (ms <= 0) 0 else ((ms + DAY_MS - 1) / DAY_MS).toInt().coerceAtMost(KEEP_DAYS)
    }
}
