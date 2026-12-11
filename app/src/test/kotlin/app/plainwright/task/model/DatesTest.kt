package app.plainwright.task.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DatesTest {
    // Thursday 10 December 2026.
    private val today = LocalDate.parse("2026-12-10")
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()

    @Test
    fun dueStateSeenFromToday() {
        assertEquals(DueState.NONE, dueState(null, today))
        assertEquals(DueState.OVERDUE, dueState(day("2026-12-09"), today))
        assertEquals(DueState.OVERDUE, dueState(day("2025-01-01"), today))
        assertEquals(DueState.TODAY, dueState(day("2026-12-10"), today))
        assertEquals(DueState.TOMORROW, dueState(day("2026-12-11"), today))
        assertEquals(DueState.LATER, dueState(day("2026-12-12"), today))
    }

    @Test
    fun datesAreNamedTheWayPeopleSayThem() {
        assertEquals(DueLabel.Today, dueLabel(today, today))
        assertEquals(DueLabel.Tomorrow, dueLabel(LocalDate.parse("2026-12-11"), today))
        assertEquals(DueLabel.Yesterday, dueLabel(LocalDate.parse("2026-12-09"), today))
        // Within the coming week, the day's name is enough.
        assertEquals(DueLabel.Weekday(LocalDate.parse("2026-12-12")), dueLabel(LocalDate.parse("2026-12-12"), today))
        assertEquals(DueLabel.Weekday(LocalDate.parse("2026-12-16")), dueLabel(LocalDate.parse("2026-12-16"), today))
        // A week away is a date again, so "Thursday" never means two different days.
        assertEquals(DueLabel.ThisYear(LocalDate.parse("2026-12-17")), dueLabel(LocalDate.parse("2026-12-17"), today))
        assertEquals(DueLabel.ThisYear(LocalDate.parse("2026-12-01")), dueLabel(LocalDate.parse("2026-12-01"), today))
        assertEquals(DueLabel.OtherYear(LocalDate.parse("2027-01-04")), dueLabel(LocalDate.parse("2027-01-04"), today))
    }

    @Test
    fun quickDates() {
        assertEquals(today, QuickDates.today(today))
        assertEquals(LocalDate.parse("2026-12-11"), QuickDates.tomorrow(today))
        assertEquals(LocalDate.parse("2026-12-14"), QuickDates.nextWeek(today))
        // On a Monday, next week is the Monday after, not today.
        assertEquals(LocalDate.parse("2026-12-21"), QuickDates.nextWeek(LocalDate.parse("2026-12-14")))
        // On a Sunday, it's tomorrow.
        assertEquals(LocalDate.parse("2026-12-14"), QuickDates.nextWeek(LocalDate.parse("2026-12-13")))
    }

    @Test
    fun thisWeekendIsTheComingSaturday() {
        assertEquals(LocalDate.parse("2026-12-12"), QuickDates.thisWeekend(today)) // Thursday
        assertEquals(LocalDate.parse("2026-12-12"), QuickDates.thisWeekend(LocalDate.parse("2026-12-11"))) // Friday
        // On the weekend itself, it's the next one.
        assertEquals(LocalDate.parse("2026-12-19"), QuickDates.thisWeekend(LocalDate.parse("2026-12-12")))
        assertEquals(LocalDate.parse("2026-12-19"), QuickDates.thisWeekend(LocalDate.parse("2026-12-13")))
    }

    @Test
    fun theWeekendChoiceIsNextWeekendOnAWeekend() {
        assertEquals(false, QuickDates.isWeekend(today)) // Thursday
        assertEquals(false, QuickDates.isWeekend(LocalDate.parse("2026-12-11"))) // Friday
        assertEquals(true, QuickDates.isWeekend(LocalDate.parse("2026-12-12"))) // Saturday
        assertEquals(true, QuickDates.isWeekend(LocalDate.parse("2026-12-13"))) // Sunday
        assertEquals(false, QuickDates.isWeekend(LocalDate.parse("2026-12-14"))) // Monday
    }

    @Test
    fun todayMovesOnAtMidnightWhereThePhoneIs() {
        val lateEvening = LocalDate.parse("2026-12-10").atTime(23, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(30L * 60 * 1000, millisUntilTomorrow(lateEvening, ZoneOffset.UTC))
        // Two hours ahead of UTC it's already 01:30 on the 11th, so the next day starts in 22 and a half hours.
        assertEquals(22L * 60 * 60 * 1000 + 30L * 60 * 1000, millisUntilTomorrow(lateEvening, ZoneOffset.ofHours(2)))
        val midnight = LocalDate.parse("2026-12-11").atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(24L * 60 * 60 * 1000, millisUntilTomorrow(midnight, ZoneOffset.UTC))
    }

    @Test
    fun dueColoursFollowHowSoon() {
        assertEquals(DueTone.OVERDUE, dueTone(day("2026-12-09"), today))
        assertEquals(DueTone.TODAY, dueTone(day("2026-12-10"), today))
        assertEquals(DueTone.TOMORROW, dueTone(day("2026-12-11"), today))
        assertEquals(DueTone.THIS_WEEK, dueTone(day("2026-12-12"), today))
        assertEquals(DueTone.THIS_WEEK, dueTone(day("2026-12-16"), today))
        assertEquals(DueTone.LATER, dueTone(day("2026-12-17"), today))
    }

    @Test
    fun weekStripStartsOnThePhonesFirstDay() {
        val sundayStart = weekOf(today, java.time.DayOfWeek.SUNDAY)
        assertEquals(LocalDate.parse("2026-12-06"), sundayStart.first())
        assertEquals(LocalDate.parse("2026-12-12"), sundayStart.last())
        assertEquals(7, sundayStart.size)
        val mondayStart = weekOf(today, java.time.DayOfWeek.MONDAY)
        assertEquals(LocalDate.parse("2026-12-07"), mondayStart.first())
        // A Sunday belongs to the week that started the Monday before.
        assertEquals(LocalDate.parse("2026-12-07"), weekOf(LocalDate.parse("2026-12-13"), java.time.DayOfWeek.MONDAY).first())
    }

    @Test
    fun todayFollowsTheTimeZone() {
        val lateEvening = LocalDate.parse("2026-12-10").atTime(23, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(LocalDate.parse("2026-12-10"), today(lateEvening, ZoneOffset.UTC))
        assertEquals(LocalDate.parse("2026-12-11"), today(lateEvening, ZoneOffset.ofHours(2)))
    }

    @Test
    fun trashKeepsTasksThirtyDays() {
        val now = LocalDate.parse("2026-12-10").atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val dayMs = 24L * 60 * 60 * 1000
        assertEquals(30, Trash.daysLeft(now, now))
        assertEquals(30, Trash.daysLeft(now - 1, now))
        assertEquals(1, Trash.daysLeft(now - 29 * dayMs - 1, now))
        assertEquals(0, Trash.daysLeft(now - 30 * dayMs, now))
        assertEquals(0, Trash.daysLeft(now - 45 * dayMs, now))
        assertEquals(now - 30 * dayMs, Trash.cutoff(now))
    }
}
