package app.plainwright.task.data

import android.content.Context
import androidx.core.content.edit
import app.plainwright.task.model.TaskSort

/** How lists are sorted, remembered between visits. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var sort: TaskSort
        get() = TaskSort.entries.firstOrNull { it.name == prefs.getString(SORT, null) } ?: TaskSort.DUE
        set(value) = prefs.edit { putString(SORT, value.name) }

    var showCompleted: Boolean
        get() = prefs.getBoolean(SHOW_COMPLETED, false)
        set(value) = prefs.edit { putBoolean(SHOW_COMPLETED, value) }

    private companion object {
        const val SORT = "sort"
        const val SHOW_COMPLETED = "show_completed"
    }
}
