package app.plainwright.task.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RepeatTest {
    private fun d(s: String) = LocalDate.parse(s)

    /** Steps [n] times from [start], as completing a task on its due date each time would. */
    private fun steps(rule: Repeat, start: String, n: Int): List<String> {
        var due = d(start)
        return (1..n).map {
            due = rule.next(due, due)
            due.toString()
        }
    }

    @Test
    fun rulesAreStoredAsTextAndReadBack() {
        listOf(
            Repeat(RepeatUnit.DAY),
            Repeat(RepeatUnit.WEEKDAY, 2),
            Repeat(RepeatUnit.WEEK, 3),
            Repeat(RepeatUnit.MONTH, 1, 31),
            Repeat(RepeatUnit.YEAR, 4, 29),
        ).forEach { assertEquals(it, Repeat.parse(it.encode())) }
        assertEquals("week:2", Repeat(RepeatUnit.WEEK, 2).encode())
        assertEquals("month:1:31", Repeat(RepeatUnit.MONTH, 1, 31).encode())
    }

    @Test
    fun anythingUnreadableMeansNoRepeat() {
        assertNull(Repeat.parse(null))
        assertNull(Repeat.parse(""))
        assertNull(Repeat.parse("fortnight:1"))
        assertNull(Repeat.parse("day:0"))
        assertNull(Repeat.parse("day:100"))
        assertNull(Repeat.parse("month:1:32"))
        assertNull(Repeat.parse("day:x"))
        // Older or shorter forms still read.
        assertEquals(Repeat(RepeatUnit.DAY), Repeat.parse("day"))
    }

    @Test
    fun daysAndWeeks() {
        assertEquals(listOf("2026-12-11", "2026-12-12", "2026-12-13"), steps(Repeat(RepeatUnit.DAY), "2026-12-10", 3))
        assertEquals(listOf("2026-12-13", "2026-12-16"), steps(Repeat(RepeatUnit.DAY, 3), "2026-12-10", 2))
        // Across the year end, and keeping the day of the week.
        assertEquals(listOf("2026-12-31", "2027-01-07"), steps(Repeat(RepeatUnit.WEEK), "2026-12-24", 2))
        assertEquals(listOf("2027-01-07", "2027-01-21"), steps(Repeat(RepeatUnit.WEEK, 2), "2026-12-24", 2))
    }

    @Test
    fun weekdaysSkipTheWeekend() {
        // Thursday, Friday, then Monday.
        assertEquals(listOf("2026-12-11", "2026-12-14", "2026-12-15"), steps(Repeat(RepeatUnit.WEEKDAY), "2026-12-10", 3))
        // Every 2 weekdays from Thursday: Monday, then Wednesday.
        assertEquals(listOf("2026-12-14", "2026-12-16"), steps(Repeat(RepeatUnit.WEEKDAY, 2), "2026-12-10", 2))
        // From a Saturday, the next weekday is Monday.
        assertEquals(d("2026-12-14"), Repeat(RepeatUnit.WEEKDAY).step(d("2026-12-12")))
    }

    @Test
    fun theThirtyFirstFallsBackToTheMonthsLastDayAndReturns() {
        val rule = Repeat.starting(RepeatUnit.MONTH, 1, d("2027-01-31"))
        assertEquals(
            listOf("2027-02-28", "2027-03-31", "2027-04-30", "2027-05-31", "2027-06-30"),
            steps(rule, "2027-01-31", 5),
        )
        // In a leap year February has its 29th.
        assertEquals(listOf("2028-02-29", "2028-03-31"), steps(Repeat.starting(RepeatUnit.MONTH, 1, d("2028-01-31")), "2028-01-31", 2))
        // The 30th: February's last day, then back to the 30th.
        assertEquals(listOf("2027-02-28", "2027-03-30"), steps(Repeat.starting(RepeatUnit.MONTH, 1, d("2027-01-30")), "2027-01-30", 2))
    }

    @Test
    fun everyFewMonthsAcrossMonthEndsAndYears() {
        val rule = Repeat.starting(RepeatUnit.MONTH, 2, d("2026-12-31"))
        assertEquals(listOf("2027-02-28", "2027-04-30", "2027-06-30", "2027-08-31"), steps(rule, "2026-12-31", 4))
        val quarterly = Repeat.starting(RepeatUnit.MONTH, 3, d("2027-11-30"))
        assertEquals(listOf("2028-02-29", "2028-05-30"), steps(quarterly, "2027-11-30", 2))
        // A plain day of the month is never moved.
        assertEquals(listOf("2027-01-15", "2027-02-15", "2027-03-15"), steps(Repeat.starting(RepeatUnit.MONTH, 1, d("2026-12-15")), "2026-12-15", 3))
    }

    @Test
    fun theTwentyNinthOfFebruaryInOtherYears() {
        val rule = Repeat.starting(RepeatUnit.YEAR, 1, d("2028-02-29"))
        assertEquals(
            listOf("2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29", "2033-02-28"),
            steps(rule, "2028-02-29", 5),
        )
        // Every 4 years lands on leap years, and 2100 isn't one.
        assertEquals(listOf("2032-02-29", "2036-02-29"), steps(Repeat.starting(RepeatUnit.YEAR, 4, d("2028-02-29")), "2028-02-29", 2))
        assertEquals(d("2100-02-28"), Repeat.starting(RepeatUnit.YEAR, 4, d("2096-02-29")).step(d("2096-02-29")))
        // Any other day of the year simply moves on a year.
        assertEquals(listOf("2027-12-10", "2028-12-10"), steps(Repeat.starting(RepeatUnit.YEAR, 1, d("2026-12-10")), "2026-12-10", 2))
    }

    @Test
    fun aLateTaskSkipsTheDatesItMissed() {
        // Due Monday Dec 7, every week, completed on Wednesday Dec 16: next is Monday Dec 21.
        assertEquals(d("2026-12-21"), Repeat(RepeatUnit.WEEK).next(d("2026-12-07"), d("2026-12-16")))
        // Every day, done late: tomorrow, never today or before.
        assertEquals(d("2026-12-17"), Repeat(RepeatUnit.DAY).next(d("2026-12-10"), d("2026-12-16")))
        // Every 3 days keeps its rhythm from the due date: Dec 10, 13, 16, 19.
        assertEquals(d("2026-12-19"), Repeat(RepeatUnit.DAY, 3).next(d("2026-12-10"), d("2026-12-17")))
        assertEquals(d("2026-12-19"), Repeat(RepeatUnit.DAY, 3).next(d("2026-12-10"), d("2026-12-16")))
        // Monthly on the 31st, months late, still lands on the right day.
        assertEquals(d("2027-04-30"), Repeat.starting(RepeatUnit.MONTH, 1, d("2026-10-31")).next(d("2026-10-31"), d("2027-03-31")))
        // Years late, every day: still just tomorrow.
        assertEquals(d("2026-12-17"), Repeat(RepeatUnit.DAY).next(d("2010-01-01"), d("2026-12-16")))
        assertEquals(d("2026-12-21"), Repeat(RepeatUnit.WEEK).next(d("2010-01-04"), d("2026-12-16")))
        // A weekday task late on a Saturday moves to Monday.
        assertEquals(d("2026-12-14"), Repeat(RepeatUnit.WEEKDAY).next(d("2026-12-09"), d("2026-12-12")))
    }

    @Test
    fun completingEarlyMovesToTheDateAfterTheCurrentOne() {
        // Due next Monday, done today (Wednesday): the Monday after.
        assertEquals(d("2026-12-28"), Repeat(RepeatUnit.WEEK).next(d("2026-12-21"), d("2026-12-16")))
        assertEquals(d("2027-02-28"), Repeat.starting(RepeatUnit.MONTH, 1, d("2027-01-31")).next(d("2027-01-31"), d("2026-12-16")))
    }

    @Test
    fun theNextDateIsAlwaysAfterTodayAndTheDueDate() {
        val today = d("2026-12-16")
        RepeatUnit.entries.forEach { unit ->
            listOf(1, 2, 5).forEach { every ->
                listOf("2024-02-29", "2026-01-31", "2026-12-15", "2026-12-16", "2026-12-17", "2027-05-31").forEach { due ->
                    val rule = if (unit == RepeatUnit.DAYS) Repeat.onDays(setOf(DayOfWeek.TUESDAY, DayOfWeek.SUNDAY), every, d(due)) else Repeat.starting(unit, every, d(due))
                    val next = rule.next(d(due), today)
                    assertTrue("$rule from $due", next.isAfter(today) && next.isAfter(d(due)))
                }
            }
        }
    }

    @Test
    fun weekdayHelpers() {
        assertTrue(Repeat.isWeekend(d("2026-12-12")))
        assertTrue(Repeat.isWeekend(d("2026-12-13")))
        assertEquals(d("2026-12-14"), Repeat.weekdayOnOrAfter(d("2026-12-12")))
        assertEquals(d("2026-12-14"), Repeat.weekdayOnOrAfter(d("2026-12-13")))
        assertEquals(d("2026-12-11"), Repeat.weekdayOnOrAfter(d("2026-12-11")))
    }
}
