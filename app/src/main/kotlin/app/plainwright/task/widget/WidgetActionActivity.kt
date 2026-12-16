package app.plainwright.task.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import app.plainwright.task.Launch
import app.plainwright.task.MainActivity
import app.plainwright.task.TaskWrightApp
import kotlinx.coroutines.launch

/**
 * What a tap on a widget row does, with nothing on screen: tick the task off (or move a repeating one to its next
 * date), or open it in TaskWright.
 * A widget row can only start one kind of thing, so both go through here.
 */
class WidgetActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val taskId = intent?.getStringExtra(Launch.EXTRA_TASK)
        when (intent?.action) {
            ACTION_COMPLETE -> if (taskId != null) {
                val app = application as TaskWrightApp
                // A repeating task moves on to its next date, as it does in the app; its reminder follows.
                app.scope.launch { app.database.tasks().complete(listOf(taskId), System.currentTimeMillis()) }
                // The widget redraws itself when the task changes.
                Widgets.follow(app)
            }
            ACTION_OPEN -> startActivity(
                Intent(this, MainActivity::class.java)
                    .setAction(Launch.ACTION_SHOW)
                    .putExtra(Launch.EXTRA_VIEW, intent.getStringExtra(Launch.EXTRA_VIEW))
                    .putExtra(Launch.EXTRA_TASK, taskId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
        finish()
    }

    companion object {
        const val ACTION_COMPLETE = "app.plainwright.task.widget.COMPLETE"
        const val ACTION_OPEN = "app.plainwright.task.widget.OPEN"
    }
}
