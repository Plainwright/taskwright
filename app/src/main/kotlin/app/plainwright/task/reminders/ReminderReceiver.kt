package app.plainwright.task.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.plainwright.task.Launch
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.model.SnoozeChoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** A reminder's alarm ringing, and Complete or Snooze tapped on a reminder. Only TaskWright itself can send these. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Launch.EXTRA_TASK) ?: return
        val app = context.applicationContext as TaskWrightApp
        val pending = goAsync()
        app.scope.launch(Dispatchers.IO) {
            try {
                when (intent.action) {
                    Reminders.ACTION_REMIND -> {
                        // An alarm set before 0.4.0 has no key; then the task had one reminder, whose key is the task's id.
                        val key = intent.getStringExtra(Reminders.EXTRA_KEY) ?: id
                        Reminders.remind(app, id, key, intent.getLongExtra(Reminders.EXTRA_AT, 0L))
                        // Gives the next reminders waiting beyond the soonest ones their alarms.
                        Reminders.sync(app)
                    }
                    Reminders.ACTION_COMPLETE -> Reminders.complete(app, id)
                    Reminders.ACTION_SNOOZE -> {
                        val choice = SnoozeChoice.entries.firstOrNull { it.name == intent.getStringExtra(Reminders.EXTRA_SNOOZE) }
                        if (choice != null) Reminders.snooze(app, id, choice)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Sets every reminder's alarm again when they may have been lost or moved: after the phone restarts, after TaskWright
 * is updated, when the clock or time zone changes (a task at 9:00 stays at 9:00 on the clock), and when
 * "Alarms & reminders" is allowed, so they ring on the minute from then on. Reminders missed while the phone was off
 * are shown, if they're less than a day old.
 *
 * Not exported: these broadcasts come from Android itself, which can reach it; other apps can't.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in actions) return
        val app = context.applicationContext as TaskWrightApp
        val pending = goAsync()
        app.scope.launch(Dispatchers.IO) {
            try {
                Reminders.sync(app, catchUp = true, force = true)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val actions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, from Android 12 on.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
