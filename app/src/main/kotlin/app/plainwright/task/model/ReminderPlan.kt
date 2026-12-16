package app.plainwright.task.model

/**
 * What to do so the phone's alarms match the tasks' reminders. Worked out from:
 * - [wanted]: each task that should remind, and when (see [ReminderTimes.at]);
 * - [scheduled]: the alarms set before, and for when;
 * - [handled]: reminders already shown, or skipped on purpose, and for which time.
 *
 * The result is the alarms to [set] and [cancel], the missed reminders to [show] now, and the new [scheduled] and
 * [handled] to keep. Kept apart from Android so every case can be tested.
 */
data class ReminderPlan(
    val set: Map<String, Long>,
    val cancel: Set<String>,
    val show: Set<String>,
    val scheduled: Map<String, Long>,
    val handled: Map<String, Long>,
) {
    companion object {
        /** A reminder missed while the phone was off is still shown if it's no older than this. */
        const val MISSED_WINDOW_MS = 24L * 60 * 60 * 1000

        /**
         * At most this many alarms are set at once, the soonest first; Android refuses an app more than 500. Later
         * reminders get theirs as the earlier ones ring.
         */
        const val MAX_ALARMS = 100

        /**
         * [catchUp] is for when alarms may have been lost: after a restart, an update, a clock or time-zone change,
         * or TaskWright being started again. Then a reminder whose alarm should already have rung, and that wasn't
         * shown, is shown now. [force] sets every alarm again, even ones that look unchanged.
         *
         * A reminder that was already in the past when it was set (say, a time earlier today) is never shown: it's
         * marked handled straight away, so a later catch-up doesn't bring it up as missed.
         */
        fun of(
            wanted: Map<String, Long>,
            scheduled: Map<String, Long>,
            handled: Map<String, Long>,
            now: Long,
            catchUp: Boolean,
            force: Boolean,
            maxAlarms: Int = MAX_ALARMS,
        ): ReminderPlan {
            val soonest = wanted.entries.filter { it.value > now }.sortedBy { it.value }.take(maxAlarms).map { it.key }.toSet()
            val set = HashMap<String, Long>()
            val cancel = HashSet<String>()
            val show = HashSet<String>()
            val newScheduled = HashMap(scheduled)
            // Forget tasks that no longer have a reminder: done, in the Trash, deleted, or reminder turned off.
            val newHandled = HashMap(handled.filterKeys { it in wanted })

            for (id in scheduled.keys) {
                if (id !in wanted) {
                    cancel += id
                    newScheduled.remove(id)
                }
            }
            for ((id, at) in wanted) {
                if (at > now) {
                    if (id in soonest) {
                        if (force || scheduled[id] != at) set[id] = at
                        newScheduled[id] = at
                    } else if (id in scheduled) {
                        // Pushed back past the soonest ones: its alarm waits for a later pass.
                        cancel += id
                        newScheduled.remove(id)
                    }
                } else if (scheduled[id] == at) {
                    // Its alarm has rung, or is about to. On a catch-up, show it now if it never did.
                    if (catchUp && newHandled[id] != at) {
                        if (now - at <= MISSED_WINDOW_MS) show += id
                        newHandled[id] = at
                        newScheduled.remove(id)
                    }
                } else {
                    // Already past when it was set, or moved into the past: there's no alarm to wait for.
                    if (id in scheduled) {
                        cancel += id
                        newScheduled.remove(id)
                    }
                    newHandled[id] = at
                }
            }
            return ReminderPlan(set, cancel, show, newScheduled, newHandled)
        }

        /** Whether an alarm for [at] should show its reminder: it's still the task's reminder time, and not shown yet. */
        fun shouldShow(at: Long, current: Long?, handled: Long?): Boolean = current == at && handled != at

        /** Reminder notifications to take away: their task is done, in the Trash, gone, or its time has changed. */
        fun stale(shown: Map<String, Long>, wanted: Map<String, Long>): Set<String> =
            shown.filter { (id, at) -> wanted[id] != at }.keys
    }
}
