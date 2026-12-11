package app.plainwright.task

import android.content.Intent
import app.plainwright.task.ui.Views

/**
 * How widgets and launcher shortcuts open TaskWright: [ACTION_SHOW] opens a page ([EXTRA_VIEW]) and maybe a task
 * ([EXTRA_TASK]) in [MainActivity]; [ACTION_ADD] opens quick add over whatever is on screen, in [AddActivity].
 */
object Launch {
    const val ACTION_SHOW = "app.plainwright.task.action.SHOW"
    const val ACTION_ADD = "app.plainwright.task.action.ADD"
    const val EXTRA_VIEW = "app.plainwright.task.extra.VIEW"
    const val EXTRA_TASK = "app.plainwright.task.extra.TASK"

    private val listId = Regex("[A-Za-z0-9-]{1,64}")

    /** [view] if it names a page TaskWright has, else null. Anything could arrive in an intent. */
    fun safeView(view: String?): String? = when {
        view == null -> null
        view in setOf(Views.TODAY, Views.UPCOMING, Views.BROWSE, Views.SEARCH, Views.COMPLETED) -> view
        Views.listId(view)?.matches(listId) == true -> view
        else -> null
    }

    private fun safeTask(id: String?): String? = id?.takeIf { it.matches(listId) }

    /** What an intent asks [MainActivity] to show, or null when it's an ordinary launch. */
    fun request(intent: Intent?): LaunchRequest? {
        if (intent?.action != ACTION_SHOW) return null
        // Reopened from Recents, the old intent comes back: the page and task were already shown then.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val view = safeView(intent.getStringExtra(EXTRA_VIEW))
        val task = safeTask(intent.getStringExtra(EXTRA_TASK))
        return if (view == null && task == null) null else LaunchRequest(view, task)
    }
}

/** A page to show, a task to open, or both. */
data class LaunchRequest(val view: String?, val taskId: String?)
