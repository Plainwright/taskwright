package app.plainwright.task.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** What a repeating task repeats by. */
enum class RepeatUnit(val key: String) {
    DAY("day"),
    /** Monday to Friday; Saturday and Sunday are skipped. */
    WEEKDAY("weekday"),
    WEEK("week"),
    MONTH("month"),
    YEAR("year"),
    /** Chosen days of the week, such as Monday and Thursday. */
    DAYS("days"),
}

/**
 * How a task repeats: every [every] days, weekdays, weeks, months or years, counted from its due date.
 *
 * [anchorDay] is the day of the month the task was set on, for months and years. A task set on the 31st moves to the
 * last day of shorter months (Feb 28, Apr 30) and back to the 31st when the month has one; one set on Feb 29 is on
 * Feb 28 in other years. It is ignored for days, weekdays and weeks.
 *
 * With [RepeatUnit.DAYS] it repeats on each of [days], every [every] weeks; a week starts on Monday.
 *
 * Stored as text, such as `week:2`, `month:1:31` or `days:1:14` (Monday is 1, so that is Monday and Thursday), so the database needs only one column.
 */
data class Repeat(
    val unit: RepeatUnit,
    val every: Int = 1,
    val anchorDay: Int = 1,
    val days: Set<DayOfWeek> = emptySet(),
) {
    init {
        require(every in 1..MAX_EVERY) { "every must be 1 to $MAX_EVERY" }
        require(anchorDay in 1..31) { "anchorDay must be 1 to 31" }
        require((unit == RepeatUnit.DAYS) == days.isNotEmpty()) { "days go with RepeatUnit.DAYS" }
    }

    fun encode(): String = when (unit) {
        RepeatUnit.MONTH, RepeatUnit.YEAR -> "${unit.key}:$every:$anchorDay"
        RepeatUnit.DAYS -> "${unit.key}:$every:${days.sorted().joinToString("") { it.value.toString() }}"
        else -> "${unit.key}:$every"
    }

    /** The same rule, counted from [date]: a month or year repeat keeps that day of the month from now on. */
    fun anchoredTo(date: LocalDate): Repeat = copy(anchorDay = date.dayOfMonth)

    /** One step on from [date]. Months and years land on [anchorDay], or the month's last day when it is shorter. */
    fun step(date: LocalDate): LocalDate = when (unit) {
        RepeatUnit.DAY -> date.plusDays(every.toLong())
        RepeatUnit.WEEK -> date.plusWeeks(every.toLong())
        RepeatUnit.WEEKDAY -> {
            var d = date
            repeat(every) { d = nextWeekday(d) }
            d
        }
        RepeatUnit.MONTH -> onAnchor(date.withDayOfMonth(1).plusMonths(every.toLong()))
        RepeatUnit.YEAR -> onAnchor(date.withDayOfMonth(1).plusYears(every.toLong()))
        RepeatUnit.DAYS -> {
            val later = days.filter { it > date.dayOfWeek }.minOrNull()
            if (later != null) {
                date.with(TemporalAdjusters.next(later))
            } else {
                date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(every.toLong()).with(TemporalAdjusters.nextOrSame(days.min()))
            }
        }
    }

    private fun onAnchor(firstOfMonth: LocalDate): LocalDate =
        firstOfMonth.withDayOfMonth(minOf(anchorDay, firstOfMonth.lengthOfMonth()))

    /**
     * The date a repeating task moves to when it is completed: the first date in its pattern after its current due
     * date, and after [today] too, so a late task skips the dates it missed and never lands on a day already here.
     * Completing it early moves it to the date after its current one.
     */
    fun next(due: LocalDate, today: LocalDate): LocalDate {
        val after = if (due.isAfter(today)) due else today
        var d = due
        // Whole steps can be skipped at once for days and weeks, so a task years late doesn't loop for long.
        val days = when (unit) {
            RepeatUnit.DAY -> every.toLong()
            RepeatUnit.WEEK -> 7L * every
            else -> 0L
        }
        if (days > 0) {
            val behind = ChronoUnit.DAYS.between(d, after)
            if (behind > days) d = d.plusDays((behind / days - 1) * days)
        }
        do {
            d = step(d)
        } while (!d.isAfter(after))
        return d
    }

    companion object {
        const val MAX_EVERY = 99

        /** Reads a stored rule; anything it doesn't understand means no repeat, never a crash. */
        fun parse(text: String?): Repeat? {
            if (text.isNullOrBlank()) return null
            val parts = text.split(':')
            val unit = RepeatUnit.entries.firstOrNull { it.key == parts[0] } ?: return null
            // A missing part takes its default; a part that's there but isn't a number spoils the rule.
            if (unit == RepeatUnit.DAYS) return parseDays(parts)
            val every = parts.getOrNull(1)?.let { it.toIntOrNull() ?: return null } ?: 1
            val anchor = parts.getOrNull(2)?.let { it.toIntOrNull() ?: return null } ?: 1
            if (every !in 1..MAX_EVERY || anchor !in 1..31) return null
            return Repeat(unit, every, anchor)
        }

        private fun parseDays(parts: List<String>): Repeat? {
            val every = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..MAX_EVERY } ?: return null
            val days = parts.getOrNull(2)?.map { it.digitToIntOrNull()?.takeIf { d -> d in 1..7 } ?: return null }.orEmpty()
            return if (days.isEmpty()) null else Repeat(RepeatUnit.DAYS, every, days = days.map { DayOfWeek.of(it) }.toSet())
        }

        /** Every [every] weeks on [days]. Monday to Friday is every weekday, and all seven is every day. */
        fun onDays(days: Set<DayOfWeek>, every: Int, date: LocalDate): Repeat = when {
            every == 1 && days == WORK_DAYS -> starting(RepeatUnit.WEEKDAY, 1, date)
            days.size == 7 && every == 1 -> starting(RepeatUnit.DAY, 1, date)
            else -> Repeat(RepeatUnit.DAYS, every, days = days)
        }

        private val WORK_DAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

        /** A new rule starting on [date]. */
        fun starting(unit: RepeatUnit, every: Int, date: LocalDate): Repeat = Repeat(unit, every, date.dayOfMonth)

        fun isWeekend(date: LocalDate): Boolean = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY

        /** [date] itself if it's a weekday, else the Monday after. */
        fun weekdayOnOrAfter(date: LocalDate): LocalDate = if (isWeekend(date)) nextWeekday(date) else date

        private fun nextWeekday(date: LocalDate): LocalDate {
            var d = date.plusDays(1)
            while (isWeekend(d)) d = d.plusDays(1)
            return d
        }
    }
}
