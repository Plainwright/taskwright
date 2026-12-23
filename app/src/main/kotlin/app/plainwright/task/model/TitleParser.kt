package app.plainwright.task.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** What a part of a title is about. */
enum class TitlePart { DATE, PRIORITY, LIST, LABEL }

/** What a typed title says about the task, and [found], the parts of the title that say it. */
data class TitleParts(
    /** The title without those parts. */
    val title: String,
    val found: List<Pair<IntRange, TitlePart>> = emptyList(),
    val date: LocalDate? = null,
    /** Minutes after midnight. */
    val time: Int? = null,
    val repeat: Repeat? = null,
    /** A [Priority] value. */
    val priority: Int? = null,
    val listId: String? = null,
    val labels: List<String> = emptyList(),
) {
    /** Where those parts are, in order. */
    val spans: List<IntRange> get() = found.map { it.first }

    /** The title says when. */
    val hasDate: Boolean get() = date != null || time != null || repeat != null

    /** The day, time, reminder and repeat the title asks for, over [base]. */
    fun schedule(base: Schedule, today: LocalDate): Schedule {
        var s = base
        if (date != null) s = s.withDate(date.toEpochDay())
        if (repeat != null) s = s.withRepeat(repeat, today)
        if (time != null) s = s.withTime(time, today)
        return s
    }
}

/**
 * Reads dates, times and repeats out of a task's title as you type it, such as "Call Sam tomorrow 5pm" or "Water plants every
 * mon and thu", and also `p1` to `p4` for a priority, `#List` for one of your lists and `@label` for labels.
 *
 * Only words that hardly mean anything else are taken: "sun cream" and "I sat down" are not days. When a title names two days,
 * the last one counts: "Prepare Friday's talk tomorrow" is due tomorrow. All of it happens on the phone, with plain rules.
 */
object TitleParser {
    private const val DAY = "monday|tuesday|wednesday|thursday|friday|saturday|sunday"
    private const val SHORT_DAY = "mon|tues?|wed|thurs?|thu|fri"
    /** Words of their own, so they need something around them that makes them a day. */
    private const val UNSURE_DAY = "sat|sun"
    private const val MONTH = "january|february|march|april|may|june|july|august|september|october|november|december|" +
        "jan|feb|mar|apr|jun|jul|aug|sept?|oct|nov|dec"
    private const val HALF = """\s?(?:am|pm|a\.m\.|p\.m\.)"""

    /** 17:30, 5pm, 5.30 pm, at 5, at 5.30, noon. A bare 2.10 is as likely a version or a price, so it is left alone. */
    private const val TIME = """(?:at\s+|by\s+)?(?:(?:[01]?\d|2[0-3]):[0-5]\d(?:$HALF)?|(?:1[0-2]|0?[1-9])\.[0-5]\d$HALF|(?:1[0-2]|0?[1-9])$HALF)|at\s+(?:[01]?\d|2[0-3])(?:\.[0-5]\d)?|(?:at\s+)?noon"""
    private const val NUMBER = """\d{1,2}|an?|one|two|three|four|five|six|seven|eight|nine|ten"""
    private const val START = """(?<![\p{L}\p{N}_'’@#/.:-])"""
    private const val END = """(?![\p{L}\p{N}_'’@#/-]|[.:][\p{L}\p{N}])"""

    private fun rule(pattern: String) = Regex("$START(?:$pattern)$END", RegexOption.IGNORE_CASE)

    private val ANY_DAY = "$DAY|$SHORT_DAY|$UNSURE_DAY"
    private val time = rule(TIME)
    private val everyDays = rule("""every\s+((?:$ANY_DAY)s?(?:(?:\s*,\s*(?:and\s+)?|\s+and\s+|\s*&\s*|\s+)(?:$ANY_DAY)s?)*)""")
    private val everyUnit = rule("""every\s+(?:(other|\d{1,2})\s+)?(day|weekday|workday|week|month|year)s?""")
    private val inSome = rule("""in\s+($NUMBER)\s+(minute|min|hour|day|week|month|year)s?""")
    private val iso = rule("""(?:on\s+|by\s+)?(\d{4})-(\d{2})-(\d{2})""")
    private val monthDay = rule("""(?:on\s+|by\s+)?($MONTH)\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(20\d\d))?""")
    private val dayMonth = rule("""(?:on\s+|by\s+)?(?:the\s+)?(\d{1,2})(?:st|nd|rd|th)?\s+(?:of\s+)?($MONTH)(?:,?\s+(20\d\d))?""")
    private val theDay = rule("""(?:on|by)\s+the\s+(\d{1,2})(?:st|nd|rd|th)""")
    private val named = rule("""(?:on\s+|by\s+)?(today|tonight|tomorrow|tmrw?|next\s+week|this\s+weekend|next\s+weekend|next\s+month)""")
    private val weekday = rule("""(?:(next|this|on|by)\s+)?($DAY|$SHORT_DAY)""")
    private val unsureWeekday = rule("""(next|this|on|by)\s+($UNSURE_DAY)""")
    private val unsureBeforeTime = Regex("$START($UNSURE_DAY)(?=\\s+(?:$TIME)$END)", RegexOption.IGNORE_CASE)
    private val priority = rule("p([1-4])")
    private val label = Regex("""(?<!\S)@([\p{L}\p{N}][\p{L}\p{N}_-]*)""")

    private data class Found(val at: IntRange, val date: LocalDate? = null, val time: Int? = null, val repeat: Repeat? = null)

    /**
     * Reads [title], typed at [now]. [lists] are your lists by lower-case name, for `#`. Parts of the title in [ignored], in
     * lower case, are ordinary words: you said so.
     */
    fun parse(title: String, now: LocalDateTime, lists: Map<String, String> = emptyMap(), ignored: Set<String> = emptySet()): TitleParts {
        val today = now.toLocalDate()
        fun free(range: IntRange) = title.substring(range).lowercase() !in ignored
        fun Regex.all() = findAll(title).filter { free(it.range) }

        val found = mutableListOf<Pair<IntRange, TitlePart>>()
        val repeats = everyDays.all().map { days(it, today) } + everyUnit.all().map { unit(it, today) }
        val repeat = repeats.filterNotNull().maxByOrNull { it.at.last }
        repeat?.let { found += it.at to TitlePart.DATE }

        fun isFree(range: IntRange) = found.none { (taken, _) -> taken.first <= range.last && range.first <= taken.last }
        // A repeat says the day itself; a date next to it is where it starts.
        val dates = sequence {
            yieldAll(iso.all().map { m -> Found(m.range, date(m.int(1), m.int(2), m.int(3))) })
            yieldAll(monthDay.all().map { m -> Found(m.range, upcoming(month(m.groupValues[1]), m.int(2), m.groupValues[3], today)) })
            yieldAll(dayMonth.all().map { m -> Found(m.range, upcoming(month(m.groupValues[2]), m.int(1), m.groupValues[3], today)) })
            yieldAll(theDay.all().map { m -> Found(m.range, dayOfMonth(m.int(1), today)) })
            yieldAll(inSome.all().map { inSome(it, now) })
            yieldAll(named.all().map { named(it, today) })
            yieldAll(weekday.all().map { m -> Found(m.range, weekday(m.groupValues[1], m.groupValues[2], today)) })
            yieldAll(unsureWeekday.all().map { m -> Found(m.range, weekday(m.groupValues[1], m.groupValues[2], today)) })
            yieldAll(unsureBeforeTime.all().map { m -> Found(m.range, weekday("", m.groupValues[1], today)) })
        }.filter { it.date != null && isFree(it.at) }.toList()
        val date = dates.maxWithOrNull(compareBy<Found> { it.at.last }.thenBy { it.at.last - it.at.first })
        date?.let { found += it.at to TitlePart.DATE }

        val clock = time.all().filter { isFree(it.range) }.mapNotNull { m -> minutes(m.value)?.let { Found(m.range, time = it) } }.lastOrNull()
        clock?.let { found += it.at to TitlePart.DATE }
        val at = clock?.time ?: date?.time
        // A time with no day is the next time the clock shows it.
        val day = date?.date ?: if (at != null && repeat == null) {
            if (at > now.hour * 60 + now.minute) today else today.plusDays(1)
        } else {
            null
        }

        val flag = priority.all().filter { isFree(it.range) }.lastOrNull()
        flag?.let { found += it.range to TitlePart.PRIORITY }
        val list = listIn(title, lists)?.takeIf { free(it.first) && isFree(it.first) }
        list?.let { found += it.first to TitlePart.LIST }
        val labels = label.all().filter { isFree(it.range) }.toList()
        labels.forEach { found += it.range to TitlePart.LABEL }

        val rest = without(title, found.map { it.first })
        // A title that is nothing but a date is just a title.
        if (rest.isEmpty()) return TitleParts(title.trim())
        return TitleParts(
            title = rest,
            found = found.sortedBy { it.first.first },
            date = day,
            time = at,
            repeat = repeat?.repeat,
            priority = flag?.let { 4 - it.groupValues[1].toInt() },
            listId = list?.second,
            labels = labels.map { it.groupValues[1] }.distinctBy { it.lowercase() },
        )
    }

    private fun MatchResult.int(group: Int) = groupValues[group].toIntOrNull() ?: 0

    private fun without(title: String, spans: List<IntRange>): String {
        val rest = StringBuilder()
        title.forEachIndexed { i, c -> rest.append(if (spans.any { i in it }) ' ' else c) }
        return rest.replace(Regex("\\s+"), " ").replace(Regex(" ([,.;:!?])"), "$1").trim().trimEnd(',', ';', '-', '–').trim()
    }

    /** The longest list name that follows a "#". List names may have spaces. */
    private fun listIn(title: String, lists: Map<String, String>): Pair<IntRange, String>? {
        val lower = title.lowercase()
        if (lower.length != title.length) return null
        return lower.indices.reversed().firstNotNullOfOrNull { at ->
            if (lower[at] != '#' || at > 0 && !lower[at - 1].isWhitespace()) return@firstNotNullOfOrNull null
            lists.entries
                .filter { (name, _) -> name.isNotEmpty() && lower.startsWith(name, at + 1) && lower.getOrNull(at + 1 + name.length)?.isLetterOrDigit() != true }
                .maxByOrNull { it.key.length }
                ?.let { at..at + it.key.length to it.value }
        }
    }

    private fun date(year: Int, month: Int, day: Int): LocalDate? = runCatching { LocalDate.of(year, month, day) }.getOrNull()

    private fun month(name: String): Int = MONTHS.indexOf(name.lowercase().take(3)) + 1

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** That day this year, or next year once it has passed. */
    private fun upcoming(month: Int, day: Int, year: String, today: LocalDate): LocalDate? {
        if (year.isNotEmpty()) return date(year.toInt(), month, day)
        val from = if (month == 2 && day == 29) 8 else 1
        return (0..from).firstNotNullOfOrNull { n -> date(today.year + n, month, day)?.takeIf { !it.isBefore(today) } }
    }

    private fun dayOfMonth(day: Int, today: LocalDate): LocalDate? = if (day !in 1..31) null else (0L..2L).firstNotNullOfOrNull { n ->
        val month = YearMonth.from(today).plusMonths(n)
        if (month.isValidDay(day)) month.atDay(day).takeIf { !it.isBefore(today) } else null
    }

    private fun dayNamed(name: String): DayOfWeek = when (name.lowercase().take(2)) {
        "mo" -> DayOfWeek.MONDAY
        "tu" -> DayOfWeek.TUESDAY
        "we" -> DayOfWeek.WEDNESDAY
        "th" -> DayOfWeek.THURSDAY
        "fr" -> DayOfWeek.FRIDAY
        "sa" -> DayOfWeek.SATURDAY
        else -> DayOfWeek.SUNDAY
    }

    /** The coming one, never today; "next Friday" is Friday of next week, which starts on Monday. */
    private fun weekday(before: String, name: String, today: LocalDate): LocalDate {
        val day = dayNamed(name)
        return if (before.equals("next", ignoreCase = true)) {
            today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(day))
        } else {
            today.with(TemporalAdjusters.next(day))
        }
    }

    private fun named(m: MatchResult, today: LocalDate): Found = when (m.groupValues[1].lowercase().replace(Regex("\\s+"), " ")) {
        "today" -> Found(m.range, today)
        "tonight" -> Found(m.range, today, time = 20 * 60)
        "next week" -> Found(m.range, QuickDates.nextWeek(today))
        "this weekend" -> Found(m.range, today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)))
        "next weekend" -> Found(m.range, QuickDates.nextWeek(today).with(TemporalAdjusters.next(DayOfWeek.SATURDAY)))
        "next month" -> Found(m.range, today.plusMonths(1))
        else -> Found(m.range, today.plusDays(1))
    }

    private val NUMBERS = listOf("a", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

    private fun inSome(m: MatchResult, now: LocalDateTime): Found {
        val word = m.groupValues[1].lowercase()
        val n = (word.toIntOrNull() ?: if (word == "an") 1 else maxOf(1, NUMBERS.indexOf(word))).toLong()
        val today = now.toLocalDate()
        fun moment(at: LocalDateTime) = Found(m.range, at.toLocalDate(), time = at.hour * 60 + at.minute)
        return when (m.groupValues[2].lowercase()) {
            "minute", "min" -> moment(now.plusMinutes(n))
            "hour" -> moment(now.plusHours(n))
            "day" -> Found(m.range, today.plusDays(n))
            "week" -> Found(m.range, today.plusWeeks(n))
            "month" -> Found(m.range, today.plusMonths(n))
            else -> Found(m.range, today.plusYears(n))
        }
    }

    private fun days(m: MatchResult, today: LocalDate): Found {
        val days = Regex(ANY_DAY, RegexOption.IGNORE_CASE).findAll(m.groupValues[1]).map { dayNamed(it.value) }.toSortedSet()
        return Found(m.range, repeat = Repeat.onDays(days, 1, today))
    }

    private fun unit(m: MatchResult, today: LocalDate): Found? {
        val every = if (m.groupValues[1].equals("other", ignoreCase = true)) 2 else m.groupValues[1].toIntOrNull() ?: 1
        if (every !in 1..Repeat.MAX_EVERY) return null
        val unit = when (m.groupValues[2].lowercase()) {
            "day" -> RepeatUnit.DAY
            "weekday", "workday" -> RepeatUnit.WEEKDAY
            "week" -> RepeatUnit.WEEK
            "month" -> RepeatUnit.MONTH
            else -> RepeatUnit.YEAR
        }
        return Found(m.range, repeat = Repeat.starting(unit, every, today))
    }

    /** "at 5" or "at 5:30" with no am or pm is the one people more likely mean: 1 to 6 is the afternoon. */
    private fun minutes(text: String): Int? {
        val t = text.lowercase().replace(Regex("^(at|by)\\s+"), "").replace(".m.", "m")
        if (t == "noon") return 12 * 60
        val said = text.length > t.length
        val m = Regex("""(\d{1,2})(?:[:.](\d{2}))?\s?(am|pm)?""").matchEntire(t) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        when (m.groupValues[3]) {
            "am" -> { if (hour !in 1..12) return null; hour %= 12 }
            "pm" -> { if (hour !in 1..12) return null; hour = hour % 12 + 12 }
            // 05:30 is written the 24-hour way, so it stays the morning.
            else -> if (said && hour in 1..6 && !t.startsWith("0")) hour += 12
        }
        return if (hour in 0..23 && minute in 0..59) hour * 60 + minute else null
    }
}
