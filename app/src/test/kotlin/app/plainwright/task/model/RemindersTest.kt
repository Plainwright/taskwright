package app.plainwright.task.model

import app.plainwright.task.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RemindersTest {
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()
    private fun inZone(millis: Long, zone: String) = Instant.ofEpochMilli(millis).atZone(ZoneId.of(zone))
    private fun at(s: String, zone: String) = ZonedDateTime.of(LocalDateTime.parse(s), ZoneId.of(zone)).toInstant().toEpochMilli()
    private val minute = 60_000L
    private val hour = 60 * minute

    @Test
    fun aReminderRingsAtTheClockTimeWhereThePhoneIs() {
        val due = day("2026-12-16")
        assertEquals(at("2026-12-16T09:00", "Europe/London"), ReminderTimes.at(due, 540, 0, ZoneId.of("Europe/London")))
        // The same task is 9:00 on the clock in New York too: a different moment.
        assertEquals(at("2026-12-16T09:00", "America/New_York"), ReminderTimes.at(due, 540, 0, ZoneId.of("America/New_York")))
        // Half-hour and quarter-hour zones.
        assertEquals("09:00+05:30", inZone(ReminderTimes.at(due, 540, 0, ZoneId.of("Asia/Kolkata")), "Asia/Kolkata").toOffsetDateTime().toString().substring(11))
        assertEquals(at("2026-12-16T09:00", "Asia/Kathmandu"), ReminderTimes.at(due, 540, 0, ZoneId.of("Asia/Kathmandu")))
    }

    @Test
    fun earlierRemindersCanCrossMidnight() {
        val zone = ZoneId.of("Europe/Berlin")
        // 00:10 with 15 minutes' notice rings at 23:55 the day before.
        assertEquals(at("2026-12-31T23:55", "Europe/Berlin"), ReminderTimes.at(day("2027-01-01"), 10, 15, zone))
        // A day before.
        assertEquals(at("2026-12-15T09:00", "Europe/Berlin"), ReminderTimes.at(day("2026-12-16"), 540, 24 * 60, zone))
    }

    @Test
    fun clocksGoingForwardAndBack() {
        val ny = ZoneId.of("America/New_York")
        // 14 Mar 2027: 2:00 jumps to 3:00, so 2:30 doesn't exist; it rings at 3:30, when that time would have been.
        val gap = ReminderTimes.at(day("2027-03-14"), 150, 0, ny)
        assertEquals(LocalDateTime.parse("2027-03-14T03:30"), inZone(gap, "America/New_York").toLocalDateTime())
        // 7 Nov 2027: 1:30 happens twice; it rings the first time.
        val overlap = ReminderTimes.at(day("2027-11-07"), 90, 0, ny)
        assertEquals("-04:00", inZone(overlap, "America/New_York").offset.toString())
        // 9:00 either side of the change is 9:00 on the clock: 23 hours apart in spring, 25 in autumn.
        assertEquals(23 * hour, ReminderTimes.at(day("2027-03-14"), 540, 0, ny) - ReminderTimes.at(day("2027-03-13"), 540, 0, ny))
        assertEquals(25 * hour, ReminderTimes.at(day("2027-11-07"), 540, 0, ny) - ReminderTimes.at(day("2027-11-06"), 540, 0, ny))
        // Lord Howe Island moves its clocks by half an hour.
        val lh = ZoneId.of("Australia/Lord_Howe")
        assertEquals(LocalDateTime.parse("2027-10-03T02:45"), inZone(ReminderTimes.at(day("2027-10-03"), 135, 0, lh), "Australia/Lord_Howe").toLocalDateTime())
    }

    @Test
    fun aDayThatNeverHappenedStillRings() {
        // Samoa skipped 30 December 2011 when it crossed the date line; 9:00 that day rings at 9:00 the day after.
        val apia = ZoneId.of("Pacific/Apia")
        val at = ReminderTimes.at(day("2011-12-30"), 540, 0, apia)
        assertEquals(LocalDateTime.parse("2011-12-31T09:00"), inZone(at, "Pacific/Apia").toLocalDateTime())
    }

    @Test
    fun onlyOpenTasksWithATimeAndAReminderRemind() {
        val zone = ZoneId.of("UTC")
        val base = Task(id = "t", due = day("2026-12-16"), dueTime = 540, reminder = 10, createdAt = 0, updatedAt = 0)
        assertEquals(at("2026-12-16T08:50", "UTC"), ReminderTimes.at(base, zone))
        assertNull(ReminderTimes.at(base.copy(reminder = null), zone))
        assertNull(ReminderTimes.at(base.copy(dueTime = null), zone))
        assertNull(ReminderTimes.at(base.copy(due = null), zone))
        assertNull(ReminderTimes.at(base.copy(completedAt = 1), zone))
        assertNull(ReminderTimes.at(base.copy(deletedAt = 1), zone))
    }

    @Test
    fun theChoicesAreInOrder() {
        assertEquals(ReminderTimes.choices.sorted(), ReminderTimes.choices)
        assertEquals(ReminderTimes.AT_TIME, ReminderTimes.choices.first())
    }

    // The plan that keeps alarms in step.

    private val now = 1_000_000_000_000L

    @Test
    fun futureRemindersGetAnAlarmOnce() {
        val p = ReminderPlan.of(mapOf("a" to now + hour), emptyMap(), emptyMap(), now, catchUp = false, force = false)
        assertEquals(mapOf("a" to now + hour), p.set)
        assertEquals(mapOf("a" to now + hour), p.scheduled)
        // Nothing changed: nothing to do.
        val again = ReminderPlan.of(mapOf("a" to now + hour), p.scheduled, p.handled, now, catchUp = false, force = false)
        assertTrue(again.set.isEmpty() && again.cancel.isEmpty() && again.show.isEmpty())
        // Forced, as when TaskWright starts: set again.
        assertEquals(mapOf("a" to now + hour), ReminderPlan.of(mapOf("a" to now + hour), p.scheduled, p.handled, now, false, force = true).set)
        // Moved to another time: the alarm moves.
        assertEquals(mapOf("a" to now + 2 * hour), ReminderPlan.of(mapOf("a" to now + 2 * hour), p.scheduled, p.handled, now, false, false).set)
    }

    @Test
    fun completedOrTrashedTasksLoseTheirAlarm() {
        val p = ReminderPlan.of(emptyMap(), mapOf("a" to now + hour), mapOf("a" to now - hour), now, catchUp = false, force = false)
        assertEquals(setOf("a"), p.cancel)
        assertTrue(p.scheduled.isEmpty())
        assertTrue(p.handled.isEmpty())
    }

    @Test
    fun aReminderSetForATimeAlreadyPastNeverShows() {
        val p = ReminderPlan.of(mapOf("a" to now - minute), emptyMap(), emptyMap(), now, catchUp = false, force = false)
        assertTrue(p.set.isEmpty() && p.show.isEmpty())
        assertEquals(mapOf("a" to now - minute), p.handled)
        // Not even later, when TaskWright catches up after a restart.
        val later = ReminderPlan.of(mapOf("a" to now - minute), p.scheduled, p.handled, now + hour, catchUp = true, force = true)
        assertTrue(later.show.isEmpty())
    }

    @Test
    fun aReminderMissedWhileThePhoneWasOffShowsWhenItsBack() {
        // The alarm was set for 10 minutes ago, and never rang: the phone was off.
        val scheduled = mapOf("a" to now - 10 * minute)
        val p = ReminderPlan.of(scheduled, scheduled, emptyMap(), now, catchUp = true, force = true)
        assertEquals(setOf("a"), p.show)
        assertEquals(mapOf("a" to now - 10 * minute), p.handled)
        assertTrue(p.scheduled.isEmpty())
        // Shown once only.
        assertTrue(ReminderPlan.of(scheduled, p.scheduled, p.handled, now + minute, catchUp = true, force = true).show.isEmpty())
    }

    @Test
    fun aMissedReminderOlderThanADayIsLeftOut() {
        val scheduled = mapOf("a" to now - 25 * hour)
        val p = ReminderPlan.of(scheduled, scheduled, emptyMap(), now, catchUp = true, force = true)
        assertTrue(p.show.isEmpty())
        assertEquals(scheduled, p.handled)
    }

    @Test
    fun anAlarmAboutToRingIsLeftToRing() {
        // Its time has just come and the alarm is on its way; an ordinary pass leaves it alone.
        val scheduled = mapOf("a" to now - 1)
        val p = ReminderPlan.of(scheduled, scheduled, emptyMap(), now, catchUp = false, force = false)
        assertTrue(p.show.isEmpty() && p.cancel.isEmpty())
        assertEquals(scheduled, p.scheduled)
        assertTrue(p.handled.isEmpty())
    }

    @Test
    fun aRemindersShownOnceItsAlarmRings() {
        assertTrue(ReminderPlan.shouldShow(at = 5, current = 5, handled = null))
        assertTrue(ReminderPlan.shouldShow(at = 5, current = 5, handled = 3))
        // Already shown (say, caught up after a restart).
        assertTrue(!ReminderPlan.shouldShow(at = 5, current = 5, handled = 5))
        // The task moved, was completed or trashed since the alarm was set.
        assertTrue(!ReminderPlan.shouldShow(at = 5, current = 9, handled = null))
        assertTrue(!ReminderPlan.shouldShow(at = 5, current = null, handled = null))
    }

    @Test
    fun remindersOnScreenGoWhenTheirTaskIsDoneOrMoved() {
        val shown = mapOf("done" to 1L, "moved" to 2L, "same" to 3L)
        val wanted = mapOf("moved" to 20L, "same" to 3L)
        assertEquals(setOf("done", "moved"), ReminderPlan.stale(shown, wanted))
    }

    @Test
    fun onlyTheSoonestRemindersGetAlarms() {
        val wanted = mapOf("c" to now + 3 * hour, "a" to now + hour, "b" to now + 2 * hour)
        val p = ReminderPlan.of(wanted, emptyMap(), emptyMap(), now, catchUp = false, force = false, maxAlarms = 2)
        assertEquals(setOf("a", "b"), p.set.keys)
        // "a" rang and was handled: "c" moves up.
        val handled = mapOf("a" to now + hour)
        val later = ReminderPlan.of(wanted, mapOf("b" to now + 2 * hour), handled, now + hour + 1, false, false, maxAlarms = 2)
        assertEquals(setOf("c"), later.set.keys)
        // A sooner reminder pushes the last one out, and its alarm is cancelled.
        val sooner = ReminderPlan.of(wanted + ("d" to now + 30 * minute), p.scheduled, p.handled, now, false, false, maxAlarms = 2)
        assertEquals(setOf("d"), sooner.set.keys)
        assertEquals(setOf("b"), sooner.cancel)
    }
}
