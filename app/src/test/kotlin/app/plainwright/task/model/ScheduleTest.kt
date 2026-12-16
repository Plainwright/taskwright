package app.plainwright.task.model

import app.plainwright.task.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class ScheduleTest {
    // Wednesday 16 December 2026.
    private val today = LocalDate.parse("2026-12-16")
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()
    private fun at(s: String, zone: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(s), ZoneId.of(zone)).toInstant().toEpochMilli()
    private fun task(due: String? = null, time: Int? = null, reminder: Int? = null, repeat: Repeat? = null, subtasks: String = "") = Task(
        id = "t", due = due?.let(::day), dueTime = time, reminder = reminder, repeatRule = repeat?.encode(),
        subtasks = subtasks, createdAt = 0, updatedAt = 0,
    )

    @Test
    fun aFirstTimeBringsAReminderAtThatTime() {
        val s = Schedule(due = day("2026-12-18")).withTime(9 * 60, today)
        assertEquals(9 * 60, s.time)
        assertEquals(ReminderTimes.AT_TIME, s.reminder)
        // Changing the time keeps the reminder that was chosen, even none.
        assertEquals(15, s.withReminder(15).withTime(10 * 60, today).reminder)
        assertNull(s.withReminder(null).withTime(10 * 60, today).reminder)
    }

    @Test
    fun aTimeWithoutADayStartsToday() {
        val s = Schedule().withTime(18 * 60, today)
        assertEquals(today.toEpochDay(), s.due)
    }

    @Test
    fun removingTheTimeRemovesTheReminder() {
        val s = Schedule(due = day("2026-12-18"), time = 540, reminder = 10).withTime(null, today)
        assertNull(s.time)
        assertNull(s.reminder)
        assertEquals(day("2026-12-18"), s.due)
        // A reminder needs a time.
        assertNull(Schedule(due = day("2026-12-18")).withReminder(5).reminder)
    }

    @Test
    fun noDateClearsEverything() {
        val s = Schedule(day("2026-12-18"), 540, 0, Repeat(RepeatUnit.WEEK)).withDate(null)
        assertEquals(Schedule(), s)
    }

    @Test
    fun aNewDateKeepsTheTimeAndTheRepeatCountsFromIt() {
        val monthly = Repeat.starting(RepeatUnit.MONTH, 1, LocalDate.parse("2027-01-31"))
        val s = Schedule(day("2027-01-31"), 540, 0, monthly).withDate(day("2027-01-15"))
        assertEquals(540, s.time)
        assertEquals(0, s.reminder)
        assertEquals(15, s.repeat?.anchorDay)
    }

    @Test
    fun aRepeatWithoutADayStartsTodayAndWeekdaysSkipTheWeekend() {
        assertEquals(today.toEpochDay(), Schedule().withRepeat(Repeat(RepeatUnit.DAY), today).due)
        // On a Saturday, "every weekday" starts on Monday.
        val saturday = LocalDate.parse("2026-12-19")
        assertEquals(day("2026-12-21"), Schedule().withRepeat(Repeat(RepeatUnit.WEEKDAY), saturday).due)
        assertEquals(day("2026-12-21"), Schedule(due = day("2026-12-20")).withRepeat(Repeat(RepeatUnit.WEEKDAY), today).due)
        // The repeat takes the task's day of the month.
        assertEquals(31, Schedule(due = day("2027-01-31")).withRepeat(Repeat(RepeatUnit.MONTH), today).repeat?.anchorDay)
        assertNull(Schedule(due = day("2027-01-31"), repeat = Repeat(RepeatUnit.DAY)).withRepeat(null, today).repeat)
    }

    @Test
    fun aTaskKeepsOnlyWhatMakesSense() {
        val t = task().withSchedule(Schedule(due = null, time = 540, reminder = 0, repeat = Repeat(RepeatUnit.DAY)))
        assertNull(t.due)
        assertNull(t.dueTime)
        assertNull(t.reminder)
        assertNull(t.repeatRule)
        val u = task().withSchedule(Schedule(due = day("2026-12-18"), time = null, reminder = 5))
        assertNull(u.reminder)
        val v = task().withSchedule(Schedule(day("2026-12-18"), 600, 15, Repeat(RepeatUnit.WEEK, 2)))
        assertEquals(Schedule(day("2026-12-18"), 600, 15, Repeat(RepeatUnit.WEEK, 2)), v.schedule)
    }

    @Test
    fun completingAPlainTaskFinishesIt() {
        val now = at("2026-12-16T10:00", "Europe/London")
        val done = task(due = "2026-12-16").completed(now, ZoneId.of("Europe/London"))
        assertEquals(now, done.completedAt)
        assertEquals(day("2026-12-16"), done.due)
    }

    @Test
    fun completingARepeatingTaskMovesItOnAndUnticksItsSubtasks() {
        val zone = ZoneId.of("Europe/London")
        val now = at("2026-12-16T10:00", "Europe/London")
        val t = task(due = "2026-12-16", time = 540, reminder = 0, repeat = Repeat(RepeatUnit.DAY), subtasks = "[x] Feed the cat\n[ ] Water")
        val moved = t.completed(now, zone)
        assertNull(moved.completedAt)
        assertEquals(day("2026-12-17"), moved.due)
        assertEquals(540, moved.dueTime)
        assertEquals(0, moved.reminder)
        assertEquals("[ ] Feed the cat\n[ ] Water", moved.subtasks)
        assertTrue(t.repeats)
    }

    @Test
    fun todayDependsOnWhereThePhoneIs() {
        // 16 Dec 2026 at 23:30 in New York is already 17 Dec in Tokyo.
        val now = at("2026-12-16T23:30", "America/New_York")
        val t = task(due = "2026-12-16", repeat = Repeat(RepeatUnit.DAY))
        assertEquals(day("2026-12-17"), t.completed(now, ZoneId.of("America/New_York")).due)
        assertEquals(day("2026-12-18"), t.completed(now, ZoneId.of("Asia/Tokyo")).due)
    }

    @Test
    fun aTaskWithoutADateNeverRepeats() {
        val t = task(repeat = Repeat(RepeatUnit.DAY))
        assertFalse(t.repeats)
        assertTrue(t.completed(5L).completedAt == 5L)
    }

    @Test
    fun timesAsThePhoneShowsThem() {
        assertEquals("9:00 AM", timeText(540, false, Locale.US))
        assertEquals("12:00 PM", timeText(720, false, Locale.US))
        assertEquals("12:30 AM", timeText(30, false, Locale.US))
        assertEquals("09:00", timeText(540, true, Locale.US))
        assertEquals("21:05", timeText(21 * 60 + 5, true, Locale.US))
        assertEquals("23:59", timeText(1439, true, Locale.US))
    }

    @Test
    fun lateOnceTheTimeHasPassed() {
        val t = today.toEpochDay()
        assertFalse(isLate(t, 540, today, 539))
        assertFalse(isLate(t, 540, today, 540))
        assertTrue(isLate(t, 540, today, 541))
        // A task for any time today isn't late until tomorrow.
        assertFalse(isLate(t, null, today, 1439))
        assertTrue(isLate(t - 1, null, today, 0))
        assertFalse(isLate(t + 1, 0, today, 1439))
    }
}
