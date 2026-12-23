package app.plainwright.task.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class TitleParserTest {
    /** A Wednesday, 10:30 in the morning. */
    private val now = LocalDateTime.of(2026, 12, 23, 10, 30)
    private val today: LocalDate = now.toLocalDate()

    private fun parse(title: String) = TitleParser.parse(title, now, mapOf("work" to "w", "home" to "h", "home repairs" to "hr"))

    private fun check(title: String, rest: String, date: String?, time: String? = null) {
        val p = parse(title)
        assertEquals(title, rest, p.title)
        assertEquals(title, date?.let(LocalDate::parse), p.date)
        assertEquals(title, time?.let { it.substringBefore(':').toInt() * 60 + it.substringAfter(':').toInt() }, p.time)
    }

    @Test
    fun daysAndTimes() {
        check("Call Sam tomorrow 5pm", "Call Sam", "2026-12-24", "17:00")
        check("Call Sam tomorrow at 17:30", "Call Sam", "2026-12-24", "17:30")
        check("Tomorrow call Sam", "call Sam", "2026-12-24")
        check("Pay rent today", "Pay rent", "2026-12-23")
        check("Film tonight", "Film", "2026-12-23", "20:00")
        check("Film tonight at 9pm", "Film", "2026-12-23", "21:00")
        check("Dentist friday 9:15 am", "Dentist", "2026-12-25", "09:15")
        check("Dentist on Wed", "Dentist", "2026-12-30")
        check("Dentist next friday", "Dentist", "2027-01-01")
        check("Lunch thu noon", "Lunch", "2026-12-24", "12:00")
        check("Party sat 8pm", "Party", "2026-12-26", "20:00")
        check("Party on sunday", "Party", "2026-12-27")
        check("Report by 4 p.m.", "Report", "2026-12-23", "16:00")
    }

    @Test
    fun datesInWords() {
        check("Taxes jan 5", "Taxes", "2027-01-05")
        check("Taxes on January 5th, 2028", "Taxes", "2028-01-05")
        check("Taxes 31 Dec", "Taxes", "2026-12-31")
        check("Taxes the 5th of may 9am", "Taxes", "2027-05-05", "09:00")
        check("Rent on the 1st", "Rent", "2027-01-01")
        check("Rent on the 31st", "Rent", "2026-12-31")
        check("Leap feb 29", "Leap", "2028-02-29")
        check("Visa 2027-03-01", "Visa", "2027-03-01")
        check("Plan next week", "Plan", "2026-12-28")
        check("Tidy this weekend", "Tidy", "2026-12-26")
        check("Tidy next weekend", "Tidy", "2027-01-02")
        check("Call in 3 days", "Call", "2026-12-26")
        check("Call in two weeks", "Call", "2027-01-06")
        check("Oven in 20 minutes", "Oven", "2026-12-23", "10:50")
        check("Leave in an hour", "Leave", "2026-12-23", "11:30")
    }

    @Test
    fun aTimeAloneIsTheNextTimeTheClockShowsIt() {
        check("Gym 6pm", "Gym", "2026-12-23", "18:00")
        check("Gym 7am", "Gym", "2026-12-24", "07:00")
        check("Gym at 5", "Gym", "2026-12-23", "17:00")
        check("Gym at 8", "Gym", "2026-12-24", "08:00")
        check("Gym at 5:30", "Gym", "2026-12-23", "17:30")
        check("Gym at 05:30", "Gym", "2026-12-24", "05:30")
        check("Gym 5:30", "Gym", "2026-12-24", "05:30")
        check("Gym at 5.30", "Gym", "2026-12-23", "17:30")
        check("Gym 6.15 pm", "Gym", "2026-12-23", "18:15")
        check("Gym 12am", "Gym", "2026-12-24", "00:00")
        check("Gym 12pm", "Gym", "2026-12-23", "12:00")
    }

    @Test
    fun ordinaryWordsStayWords() {
        for (title in listOf(
            "Buy sun cream", "The cat sat down", "Call Tom", "Read 1984", "Buy 5 apples", "May I ask", "March for peace", "Mark homework",
            "Fix version 2.10", "Lunch for 9.50", "Monday.com invoice", "Friday's leftovers", "Meet in 5", "Score 3-2",
            "Room 12:345", "Every now and then", "mail me@monday.org", "Second try", "Fringe tickets", "Sunny day trip", "Wedding gift",
        )) {
            val p = parse(title)
            assertEquals(title, p.title)
            assertFalse(title, p.hasDate)
        }
    }

    @Test
    fun theLastDayCountsAndABareDateIsATitle() {
        check("Prepare friday talk tomorrow", "Prepare friday talk", "2026-12-24")
        check("Tomorrow", "Tomorrow", null)
        check("tomorrow 5pm", "tomorrow 5pm", null)
        check("  Milk   today  and bread ", "Milk and bread", "2026-12-23")
        check("Call Sam, tomorrow", "Call Sam", "2026-12-24")
    }

    @Test
    fun impossibleDatesAreLeftAlone() {
        check("Odd feb 31", "Odd feb 31", null)
        check("Odd 2026-13-40", "Odd 2026-13-40", null)
        check("Odd 25:99", "Odd 25:99", null)
        check("Odd 13pm", "Odd 13pm", null)
    }

    @Test
    fun repeats() {
        fun repeat(title: String) = parse(title).repeat
        assertEquals(Repeat.onDays(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), 1, today), repeat("Water plants every mon and thu"))
        assertEquals(Repeat.onDays(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY), 1, today), repeat("Run every monday, wed & sat 7am"))
        assertEquals(Repeat.starting(RepeatUnit.DAY, 1, today), repeat("Pills every day at 9"))
        assertEquals(Repeat.starting(RepeatUnit.WEEK, 2, today), repeat("Bins every other week"))
        assertEquals(Repeat.starting(RepeatUnit.MONTH, 3, today), repeat("Filter every 3 months"))
        assertEquals(Repeat.starting(RepeatUnit.WEEKDAY, 1, today), repeat("Standup every weekday 9:30"))
        assertNull(repeat("Bins every 0 days"))
        val run = parse("Run every monday, wed & sat 7am")
        assertEquals("Run", run.title)
        val s = run.schedule(Schedule(), today)
        // Wednesday itself is one of the days.
        assertEquals(today, s.date)
        assertEquals(7 * 60, s.time)
        assertEquals(LocalDate.parse("2026-12-24"), parse("Water every mon and thu").schedule(Schedule(), today).date)
        assertEquals(LocalDate.parse("2027-01-15"), parse("Rent every month jan 15").schedule(Schedule(), today).date)
    }

    @Test
    fun prioritiesListsAndLabels() {
        val p = parse("Fix tap p1 #Home repairs @quick @Weekend tomorrow")
        assertEquals("Fix tap", p.title)
        assertEquals(Priority.HIGH.value, p.priority)
        assertEquals("hr", p.listId)
        assertEquals(listOf("quick", "Weekend"), p.labels)
        assertEquals("h", parse("Tidy #home").listId)
        val none = parse("Fix #tap p5 a@b.c #homework")
        assertEquals("Fix #tap p5 a@b.c #homework", none.title)
        assertNull(none.listId)
        assertNull(none.priority)
        assertEquals(Priority.NONE.value, parse("Someday p4").priority)
    }

    @Test
    fun wordsYouKeepAsTextAreNotRead() {
        val p = TitleParser.parse("Watch Tomorrow 5pm", now, ignored = setOf("tomorrow"))
        assertEquals("Watch Tomorrow", p.title)
        assertEquals(17 * 60, p.time)
        assertFalse(TitleParser.parse("Watch Tomorrow", now, ignored = setOf("tomorrow")).hasDate)
    }

    @Test
    fun spansCoverExactlyWhatWasRead() {
        val title = "Call Sam tomorrow at 5pm p2"
        assertEquals(listOf("tomorrow", "at 5pm", "p2"), parse(title).spans.map { title.substring(it) })
    }
}
