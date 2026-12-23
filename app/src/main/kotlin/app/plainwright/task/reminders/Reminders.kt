package app.plainwright.task.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import app.plainwright.task.Launch
import app.plainwright.task.MainActivity
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Task
import app.plainwright.task.model.ReminderPlan
import app.plainwright.task.model.ReminderTimes
import app.plainwright.task.model.Snooze
import app.plainwright.task.model.SnoozeChoice
import app.plainwright.task.model.today
import app.plainwright.task.ui.whenText
import app.plainwright.task.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reminders: an alarm for each one a task has, and a notification when it rings, with Complete and two ways to
 * snooze on it. A snoozed reminder is kept with the task (see [Snooze]), so its alarm is set like any other.
 *
 * Alarms are exact when Android lets TaskWright set exact alarms: always on Android 9 to 11, and on Android 12 and
 * newer while "Alarms & reminders" is allowed for TaskWright. Otherwise they are set so they may still ring while the
 * phone sleeps, and Android delivers them at most about an hour late. Alarms are set again after a restart, an update
 * of TaskWright, a change of clock or time zone, and each time TaskWright starts; a reminder missed while the phone
 * was off is shown when it's back on, if it's less than a day old.
 *
 * Everything here that reads tasks blocks: call it off the main thread.
 */
object Reminders {
    const val ACTION_REMIND = "app.plainwright.task.reminder.REMIND"
    const val ACTION_COMPLETE = "app.plainwright.task.reminder.COMPLETE"
    const val ACTION_SNOOZE = "app.plainwright.task.reminder.SNOOZE"
    const val EXTRA_AT = "app.plainwright.task.extra.AT"
    const val EXTRA_KEY = "app.plainwright.task.extra.KEY"
    const val EXTRA_SNOOZE = "app.plainwright.task.extra.SNOOZE"

    private const val CHANNEL = "reminders"
    private const val NOTIFICATION_ID = 1
    private const val PREFS = "reminders"
    private const val SCHEDULED = "s:"
    private const val HANDLED = "h:"
    private val lock = Any()
    private val following = AtomicBoolean(false)

    /**
     * Keeps alarms in step with the tasks for as long as TaskWright runs: whenever a task changes, its alarm is set,
     * moved or cancelled, and the reminder on screen for a task that was completed or trashed goes away. The first
     * pass sets every alarm again, in case they were lost while TaskWright wasn't running.
     */
    @OptIn(FlowPreview::class)
    fun follow(app: TaskWrightApp) {
        if (!following.compareAndSet(false, true)) return
        app.scope.launch(Dispatchers.IO) {
            var first = true
            app.database.tasks().observeTasks().debounce(300).collect { tasks ->
                sync(app, tasks, catchUp = first, force = first)
                first = false
            }
        }
    }

    /**
     * Brings alarms and reminder notifications in line with [tasks] (every task not in the Trash; read now if null).
     * See [ReminderPlan.of] for [catchUp] and [force].
     */
    fun sync(context: Context, tasks: List<Task>? = null, catchUp: Boolean = false, force: Boolean = false) {
        val app = context.applicationContext as TaskWrightApp
        synchronized(lock) {
            val all = tasks ?: app.database.tasks().tasksNow()
            // One entry for each reminder of each task: the task's id and what tells its reminders apart.
            val taskOf = HashMap<String, Task>()
            val wanted = HashMap<String, Long>()
            for (t in all) for ((which, at) in ReminderTimes.all(t)) {
                wanted[t.id + which] = at
                taskOf[t.id + which] = t
            }
            val prefs = prefs(app)
            val (scheduled, handled) = stored(prefs.all)
            val plan = ReminderPlan.of(wanted, scheduled, handled, System.currentTimeMillis(), catchUp, force)

            plan.cancel.forEach { cancelAlarm(app, it) }
            plan.set.forEach { (key, at) -> setAlarm(app, key, taskOf.getValue(key).id, at) }
            // Of several missed reminders of one task, only the last shows.
            plan.show.sortedBy { wanted.getValue(it) }.associateBy { taskOf.getValue(it) }
                .forEach { (task, key) -> show(app, task, wanted.getValue(key)) }
            clearStale(app, wanted.keys.groupBy({ taskOf.getValue(it).id }, { wanted.getValue(it) }))

            if (plan.scheduled != scheduled || plan.handled != handled) {
                prefs.edit {
                    clear()
                    plan.scheduled.forEach { (id, at) -> putLong(SCHEDULED + id, at) }
                    plan.handled.forEach { (id, at) -> putLong(HANDLED + id, at) }
                }
            }
        }
    }

    /** An alarm rang: shows [id]'s reminder, the one with [key], if [at] is still its time and it hasn't been shown. */
    suspend fun remind(context: Context, id: String, key: String, at: Long) {
        val app = context.applicationContext as TaskWrightApp
        val task = app.database.tasks().get(id)
        synchronized(lock) {
            val prefs = prefs(app)
            val handled = prefs.getLong(HANDLED + key, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }
            val current = task?.let { ReminderTimes.all(it)[key.removePrefix(id)] }
            if (task != null && ReminderPlan.shouldShow(at, current, handled)) show(app, task, at)
            prefs.edit {
                // Only this alarm is done with; a newer one set for another time stays on the books.
                if (prefs.getLong(SCHEDULED + key, Long.MIN_VALUE) == at) remove(SCHEDULED + key)
                if (current == at) putLong(HANDLED + key, at)
            }
        }
    }

    /** Complete, from a reminder: ticks the task off (or moves a repeating one on) and takes the reminder away. */
    suspend fun complete(context: Context, id: String) {
        val app = context.applicationContext as TaskWrightApp
        val now = System.currentTimeMillis()
        app.database.tasks().complete(listOf(id), now)
        notifications(app)?.cancel(id, NOTIFICATION_ID)
        sync(app)
        Widgets.refreshAll(app)
    }

    /**
     * Snoozes [id]'s reminder with [choice], from the reminder or the task sheet: it goes away now and shows again
     * then. Nothing happens when the task was completed, trashed or deleted meanwhile.
     */
    suspend fun snooze(context: Context, id: String, choice: SnoozeChoice) {
        val app = context.applicationContext as TaskWrightApp
        val now = System.currentTimeMillis()
        val dao = app.database.tasks()
        val task = dao.get(id)
        if (task != null && ReminderTimes.own(task) != null) dao.setSnoozedUntil(id, Snooze.until(choice, now), now)
        notifications(app)?.cancel(id, NOTIFICATION_ID)
        sync(app)
    }

    /** True when reminders can show: notifications are allowed for TaskWright and its reminder channel is on. */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = notifications(context) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        val channel = manager.getNotificationChannel(CHANNEL)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** True when alarms can ring at the exact minute. Android 12 and newer ask for "Alarms & reminders" for that. */
    fun canBeExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }

    /** Android's page for turning TaskWright's notifications on. */
    fun notificationSettings(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** Android's "Alarms & reminders" page for TaskWright, or null before Android 12, which doesn't need it. */
    fun exactAlarmSettings(context: Context): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
        } else {
            null
        }

    private fun setAlarm(context: Context, key: String, id: String, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = alarmIntent(context, key, id, at)
        if (canBeExact(context)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
                return
            } catch (_: SecurityException) {
                // "Alarms & reminders" was turned off a moment ago: fall back to an alarm that needs no permission.
            } catch (_: IllegalStateException) {
                // Android's limit on alarms; this one is set again on a later pass.
                return
            }
        }
        try {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } catch (_: IllegalStateException) {
            // As above.
        }
    }

    private fun cancelAlarm(context: Context, key: String) {
        val intent = PendingIntent.getBroadcast(
            context, 0, remindIntent(context, key), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(intent)
        intent.cancel()
    }

    /** One alarm per reminder: [key] is in the intent's address, so setting it again replaces the old one. */
    private fun remindIntent(context: Context, key: String): Intent =
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMIND).setData("taskwright://remind/$key".toUri())

    private fun alarmIntent(context: Context, key: String, id: String, at: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        remindIntent(context, key).putExtra(Launch.EXTRA_TASK, id).putExtra(EXTRA_KEY, key).putExtra(EXTRA_AT, at),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /**
     * Shows [task]'s reminder: its name, when it's due and its list, the description when it has one; tap to open the
     * task, Complete to tick it off from there, or snooze it for 10 minutes or an hour.
     */
    private fun show(context: Context, task: Task, at: Long) {
        if (!canNotify(context)) return
        val manager = notifications(context) ?: return
        ensureChannel(context, manager)
        val app = context.applicationContext as TaskWrightApp
        val res = context.resources
        val title = task.title.ifBlank { res.getString(R.string.untitled_task) }
        val due = task.due ?: return
        val now = System.currentTimeMillis()
        val list = app.database.tasks().listsNow().firstOrNull { it.id == task.listId }
        val text = listOf(
            whenText(res, due, task.dueTime, today(now), DateFormat.is24HourFormat(context)),
            Widgets.listTitle(context, list),
        ).joinToString(" · ")

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .setAction(Launch.ACTION_SHOW)
                .setData("taskwright://task/${task.id}".toUri())
                .putExtra(Launch.EXTRA_TASK, task.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val complete = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_COMPLETE)
                .setData("taskwright://complete/${task.id}".toUri())
                .putExtra(Launch.EXTRA_TASK, task.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun snooze(choice: SnoozeChoice) = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_SNOOZE)
                .setData("taskwright://snooze/${choice.name}/${task.id}".toUri())
                .putExtra(Launch.EXTRA_TASK, task.id)
                .putExtra(EXTRA_SNOOZE, choice.name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notes = task.notes.trim()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.task_indigo))
            .setContentTitle(title)
            .setContentText(text)
            .apply { if (notes.isNotEmpty()) setStyle(NotificationCompat.BigTextStyle().bigText("$text\n$notes")) }
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(at)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(R.drawable.ic_notification_done, res.getString(R.string.complete), complete)
            .addAction(R.drawable.ic_notification_snooze, res.getString(R.string.snooze_10_min), snooze(SnoozeChoice.TEN_MINUTES))
            .addAction(R.drawable.ic_notification_snooze, res.getString(R.string.snooze_1_hour), snooze(SnoozeChoice.ONE_HOUR))
            .addExtras(bundleOf(EXTRA_AT to at))
            .build()
        try {
            manager.notify(task.id, NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notifications were turned off between the check and now; the task is still in Today.
        }
    }

    /** Takes away reminders whose task was completed, trashed or deleted, or whose time has changed since. */
    private fun clearStale(context: Context, wanted: Map<String, List<Long>>) {
        val manager = notifications(context) ?: return
        val shown = manager.activeNotifications
            .filter { it.id == NOTIFICATION_ID && it.tag != null }
            .associate { it.tag to it.notification.extras.getLong(EXTRA_AT) }
        // A reminder on screen may stay while its time is one of its task's.
        val current = shown.mapNotNull { (id, at) -> wanted[id]?.let { id to (if (at in it) at else it.first()) } }.toMap()
        ReminderPlan.stale(shown, current).forEach { manager.cancel(it, NOTIFICATION_ID) }
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL) != null) return
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.reminders_channel), NotificationManager.IMPORTANCE_HIGH)
        channel.description = context.getString(R.string.reminders_channel_description)
        manager.createNotificationChannel(channel)
    }

    private fun notifications(context: Context): NotificationManager? = context.getSystemService(NotificationManager::class.java)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The alarms set and reminders handled, as stored: `s:<task>` and `h:<task>` to a time. */
    private fun stored(all: Map<String, *>): Pair<Map<String, Long>, Map<String, Long>> {
        val scheduled = HashMap<String, Long>()
        val handled = HashMap<String, Long>()
        all.forEach { (key, value) ->
            val at = value as? Long ?: return@forEach
            when {
                key.startsWith(SCHEDULED) -> scheduled[key.removePrefix(SCHEDULED)] = at
                key.startsWith(HANDLED) -> handled[key.removePrefix(HANDLED)] = at
            }
        }
        return scheduled to handled
    }
}
