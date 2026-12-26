package app.plainwright.task.data

import android.content.Context
import androidx.core.content.edit
import app.plainwright.task.model.TaskSort

/** How lists are sorted and what's been asked already, remembered between visits. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var sort: TaskSort
        get() = TaskSort.entries.firstOrNull { it.name == prefs.getString(SORT, null) } ?: TaskSort.DUE
        set(value) = prefs.edit { putString(SORT, value.name) }

    var showCompleted: Boolean
        get() = prefs.getBoolean(SHOW_COMPLETED, false)
        set(value) = prefs.edit { putBoolean(SHOW_COMPLETED, value) }

    /** The ids of the lists shown as a board, their sections side by side. */
    var boards: Set<String>
        get() = prefs.getStringSet(BOARDS, null).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet(BOARDS, value) }

    /** True once TaskWright has asked to show notifications, the first time a reminder was set. Never asked twice. */
    var askedNotifications: Boolean
        get() = prefs.getBoolean(ASKED_NOTIFICATIONS, false)
        set(value) = prefs.edit { putBoolean(ASKED_NOTIFICATIONS, value) }

    /** True once TaskWright has explained "Alarms & reminders" and offered to open it. Never asked twice. */
    var askedExactAlarms: Boolean
        get() = prefs.getBoolean(ASKED_EXACT_ALARMS, false)
        set(value) = prefs.edit { putBoolean(ASKED_EXACT_ALARMS, value) }

    private companion object {
        const val SORT = "sort"
        const val SHOW_COMPLETED = "show_completed"
        const val BOARDS = "boards"
        const val ASKED_NOTIFICATIONS = "asked_notifications"
        const val ASKED_EXACT_ALARMS = "asked_exact_alarms"
    }
}
