package app.plainwright.task.model

import app.plainwright.task.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ChosenDaysAndRemindersTest {
    private val monday: LocalDate = LocalDate.of(2026, 12, 21)
    private val zone: ZoneId = ZoneOffset.UTC

    @Test
    fun chosenDaysGoRoundTheWeek() {
        val rule = Repeat.onDays(setOf(MONDAY, THURSDAY), 1, monday)
        val days = generateSequence(monday) { rule.step(it) }.take(5).toList()
        assertEquals(listOf(21, 24, 28, 31, 4), days.map { it.dayOfMonth })
        // Every other week: both days of this week, then the week after next.
        val other = Repeat.onDays(setOf(TUESDAY, SUNDAY), 2, monday)
        assertEquals(listOf(22, 27, 5, 10), generateSequence(monday.plusDays(1)) { other.step(it) }.take(4).map { it.dayOfMonth }.toList())
    }

    @Test
    fun aLateTaskSkipsToTheNextChosenDay() {
        val rule = Repeat.onDays(setOf(MONDAY, THURSDAY), 1, monday)
        assertEquals(LocalDate.of(2026, 12, 31), rule.next(monday, today = LocalDate.of(2026, 12, 29)))
        assertEquals(LocalDate.of(2026, 12, 24), rule.next(monday, today = monday))
        assertEquals(LocalDate.of(2027, 1, 4), rule.next(LocalDate.of(2020, 1, 6), today = LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun chosenDaysAreStoredAndReadBack() {
        val rule = Repeat.onDays(setOf(THURSDAY, MONDAY), 2, monday)
        assertEquals("days:2:14", rule.encode())
        assertEquals(rule, Repeat.parse("days:2:14"))
        for (bad in listOf("days", "days:1", "days:1:", "days:0:1", "days:1:8", "days:1:x", "days:x:1")) assertNull(bad, Repeat.parse(bad))
        assertEquals(RepeatUnit.WEEKDAY, Repeat.onDays(setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY), 1, monday).unit)
        assertEquals(RepeatUnit.DAY, Repeat.onDays(java.time.DayOfWeek.entries.toSet(), 1, monday).unit)
    }

    @Test
    fun aTaskStartsOnTheFirstChosenDay() {
        val s = Schedule().withRepeat(Repeat.onDays(setOf(SATURDAY), 1, monday), monday)
        assertEquals(LocalDate.of(2026, 12, 26), s.date)
        assertEquals(monday, Schedule().withRepeat(Repeat.onDays(setOf(MONDAY, SATURDAY), 1, monday), monday).date)
    }

    private val base = Schedule(due = monday.toEpochDay(), time = 600)
    private fun task(s: Schedule) = Task(id = "t", createdAt = 0, updatedAt = 0).withSchedule(s)

    @Test
    fun severalRemindersAreKeptInOrderWithTheClosestFirst() {
        val s = base.toggleReminder(60).toggleReminder(0).toggleReminder(1440)
        assertEquals(listOf(0, 60, 1440), s.reminders)
        assertEquals(0, s.reminder)
        val t = task(s)
        assertEquals("60,1440", t.alsoRemind)
        assertEquals(s, t.schedule)
        assertEquals(listOf(60, 1440), s.toggleReminder(0).reminders)
        assertEquals(emptyList<Int>(), s.withTime(null, monday).reminders)
        assertNull(task(s.withDate(null)).alsoRemind)
        assertEquals(Schedule.MAX_REMINDERS, base.withReminders((0..20).toList()).reminders.size)
    }

    @Test
    fun eachReminderHasItsOwnMoment() {
        val at = monday.atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val t = task(base.withReminders(listOf(0, 60)))
        assertEquals(mapOf("" to at, "/60" to at - 3_600_000), ReminderTimes.all(t, zone))
        assertEquals(at - 3_600_000, ReminderTimes.own(t, zone))
        // Snoozing the first one adds a moment, and the one still to come stays.
        val snoozed = t.copy(snoozedUntil = at - 3_000_000)
        assertEquals(mapOf("" to at, "/60" to at - 3_600_000, ReminderTimes.SNOOZED to at - 3_000_000), ReminderTimes.all(snoozed, zone))
        assertTrue(ReminderTimes.all(t.copy(completedAt = 1), zone).isEmpty())
        assertTrue(ReminderTimes.all(task(base), zone).isEmpty())
    }

    @Test
    fun oneReminderKeepsTheKeyItHadBefore() {
        // The alarm set by an older version is under the task's id alone, so an update neither loses nor repeats it.
        assertEquals(setOf(""), ReminderTimes.all(task(base.withReminder(30)), zone).keys)
    }
}
