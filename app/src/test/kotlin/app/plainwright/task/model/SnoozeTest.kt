package app.plainwright.task.model

import app.plainwright.task.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SnoozeTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()
    private fun at(s: String) = ZonedDateTime.of(LocalDateTime.parse(s), zone).toInstant().toEpochMilli()
    private val minute = 60_000L

    /** Due Dec 16 at 9:00, reminding at the time. */
    private val task = Task("t", title = "Call", due = day("2026-12-16"), dueTime = 540, reminder = 0, createdAt = 0, updatedAt = 0)

    @Test
    fun snoozeTimes() {
        val now = at("2026-12-16T09:00:30")
        assertEquals(now + 10 * minute, Snooze.until(SnoozeChoice.TEN_MINUTES, now, zone))
        assertEquals(now + 60 * minute, Snooze.until(SnoozeChoice.ONE_HOUR, now, zone))
        assertEquals(at("2026-12-17T09:00"), Snooze.until(SnoozeChoice.TOMORROW, now, zone))
        // Just before midnight, tomorrow is the next day; just after, it's the day after that.
        assertEquals(at("2026-12-17T09:00"), Snooze.until(SnoozeChoice.TOMORROW, at("2026-12-16T23:59"), zone))
        assertEquals(at("2026-12-18T09:00"), Snooze.until(SnoozeChoice.TOMORROW, at("2026-12-17T00:01"), zone))
    }

    @Test
    fun aSnoozedReminderShowsWhenTheSnoozeEnds() {
        val until = at("2026-12-16T09:10")
        val snoozed = task.copy(snoozedUntil = until)
        assertEquals(until, ReminderTimes.at(snoozed, zone))
        assertEquals(at("2026-12-16T09:00"), ReminderTimes.own(snoozed, zone))
        // A snooze never brings a reminder forward.
        assertEquals(at("2026-12-16T09:00"), ReminderTimes.at(task.copy(snoozedUntil = at("2026-12-16T08:00")), zone))
        // Done or in the Trash, nothing shows, snoozed or not.
        assertNull(ReminderTimes.at(snoozed.copy(completedAt = 1), zone))
        assertNull(ReminderTimes.at(snoozed.copy(deletedAt = 1), zone))
    }

    @Test
    fun aSnoozedReminderGetsItsAlarmAndRingsAgainAfterARestart() {
        val shownAt = at("2026-12-16T09:00")
        val until = at("2026-12-16T09:10")
        val snoozed = task.copy(snoozedUntil = until)
        // The 9:00 reminder rang and was shown; snoozing at 9:01 sets an alarm for 9:10.
        val wanted = mapOf("t" to ReminderTimes.at(snoozed, zone)!!)
        val plan = ReminderPlan.of(wanted, emptyMap(), mapOf("t" to shownAt), at("2026-12-16T09:01"), catchUp = false, force = false)
        assertEquals(mapOf("t" to until), plan.set)
        // The phone restarts at 9:05: the alarm is set again.
        val afterBoot = ReminderPlan.of(wanted, plan.scheduled, plan.handled, at("2026-12-16T09:05"), catchUp = true, force = true)
        assertEquals(mapOf("t" to until), afterBoot.set)
        // The phone was off from 9:05 to 9:30: the snoozed reminder shows as soon as it's back.
        val late = ReminderPlan.of(wanted, plan.scheduled, plan.handled, at("2026-12-16T09:30"), catchUp = true, force = true)
        assertEquals(setOf("t"), late.show)
        // When it rings, it shows: it's the task's reminder time now, and wasn't shown for that time.
        assertTrue(ReminderPlan.shouldShow(until, ReminderTimes.at(snoozed, zone), shownAt))
    }

    @Test
    fun stoppingASnoozeDoesntShowTheOldReminderAgain() {
        val handled = mapOf("t" to at("2026-12-16T09:00"))
        val scheduled = mapOf("t" to at("2026-12-16T09:10"))
        val wanted = mapOf("t" to ReminderTimes.at(task, zone)!!)
        val plan = ReminderPlan.of(wanted, scheduled, handled, at("2026-12-16T09:02"), catchUp = false, force = false)
        assertEquals(setOf("t"), plan.cancel)
        assertTrue(plan.show.isEmpty())
        assertTrue(plan.set.isEmpty())
    }

    @Test
    fun aSnoozeEndsWhenTheTaskMovesOrIsDone() {
        val snoozed = task.copy(snoozedUntil = at("2026-12-16T09:10"))
        // A new day, time or reminder ends it.
        assertNull(snoozed.withSchedule(snoozed.schedule.withDate(day("2026-12-17"))).snoozedUntil)
        assertNull(snoozed.withSchedule(snoozed.schedule.withTime(600, LocalDate.of(2026, 12, 16))).snoozedUntil)
        assertNull(snoozed.withSchedule(snoozed.schedule.withReminder(15)).snoozedUntil)
        assertNull(snoozed.withSchedule(Schedule()).snoozedUntil)
        // Saving the same schedule, as the task sheet does when the title changes, keeps it.
        assertEquals(snoozed.snoozedUntil, snoozed.withSchedule(snoozed.schedule).snoozedUntil)
        // So does a new repeat: the reminder is still at the same time.
        val repeating = snoozed.withSchedule(snoozed.schedule.withRepeat(Repeat(RepeatUnit.DAY), LocalDate.of(2026, 12, 16)))
        assertEquals(snoozed.snoozedUntil, repeating.snoozedUntil)
        // Completing ends it, for a repeating task (which moves on) and any other.
        assertNull(snoozed.completed(at("2026-12-16T09:05"), zone).snoozedUntil)
        assertNull(repeating.completed(at("2026-12-16T09:05"), zone).snoozedUntil)
    }

    @Test
    fun snoozeIsOfferedOnceTheReminderHasRung() {
        assertFalse(Snooze.canSnooze(task, at("2026-12-16T08:59"), zone))
        assertTrue(Snooze.canSnooze(task, at("2026-12-16T09:00"), zone))
        assertTrue(Snooze.canSnooze(task, at("2026-12-17T12:00"), zone))
        // Snoozed to a time still to come.
        val snoozed = task.copy(snoozedUntil = at("2026-12-16T09:10"))
        assertTrue(Snooze.isSnoozed(snoozed, at("2026-12-16T09:05"), zone))
        assertFalse(Snooze.isSnoozed(snoozed, at("2026-12-16T09:11"), zone))
        // No reminder, or done: nothing to snooze.
        assertFalse(Snooze.canSnooze(task.copy(reminder = null), at("2026-12-16T10:00"), zone))
        assertFalse(Snooze.canSnooze(task.copy(completedAt = 1), at("2026-12-16T10:00"), zone))
    }
}
