package app.plainwright.task

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Labels
import app.plainwright.task.model.Sharing
import app.plainwright.task.ui.LocalToday
import app.plainwright.task.ui.QuickAddSheet
import app.plainwright.task.ui.TasksViewModel
import app.plainwright.task.ui.Views
import app.plainwright.task.ui.ProvideClock
import app.plainwright.task.ui.ReminderAskHost
import app.plainwright.task.widget.Widgets

/**
 * Quick add on its own, floating over whatever is on screen: opened by the widgets' +, the "Add task" shortcut,
 * and "Add to TaskWright" in other apps' share menus. Shared text arrives already filled in.
 */
class AddActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sharing = intent?.action == Intent.ACTION_SEND
        val shared = if (sharing) {
            Sharing.fromShared(intent.getStringExtra(Intent.EXTRA_SUBJECT), intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
        } else {
            null
        }
        val view = Launch.safeView(intent?.getStringExtra(Launch.EXTRA_VIEW))
        setContent {
            PlainwrightTheme(accent = TaskIndigo, onAccent = Color.White) {
                ProvideClock { ReminderAskHost {
                    val vm: TasksViewModel = viewModel()
                    val lists by vm.lists.collectAsStateWithLifecycle()
                    val tasks by vm.tasks.collectAsStateWithLifecycle()
                    val today = LocalToday.current
                    QuickAddSheet(
                        today = today,
                        lists = lists,
                        knownLabels = Labels.inUse(tasks.orEmpty()).map { it.first },
                        initialDue = if (view == Views.TODAY) today.toEpochDay() else null,
                        initialListId = view?.let(Views::listId) ?: TaskList.INBOX_ID,
                        initialTitle = shared?.title.orEmpty(),
                        initialNotes = shared?.notes.orEmpty(),
                        // Shared text is one task; from the home screen, add as many as you like.
                        keepOpen = !sharing,
                        onAdd = { title, notes, schedule, priority, listId, labels ->
                            // A list deleted since the widget was drawn can't take tasks; the Inbox always can.
                            val list = lists.firstOrNull { it.id == listId }
                            val target = list?.id ?: TaskList.INBOX_ID
                            vm.addTask(title, notes, schedule, priority, target, labels = labels)
                            Toast.makeText(this, getString(R.string.added_to, Widgets.listTitle(this, list)), Toast.LENGTH_SHORT).show()
                            if (sharing) finish()
                        },
                        onDismiss = ::finish,
                    )
                } }
            }
        }
    }

    companion object {
        /** Shares [text] with another app, leaving TaskWright's own "Add to TaskWright" out of the choices. */
        fun share(context: Context, subject: String, text: String) {
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .putExtra(Intent.EXTRA_TEXT, text)
            val chooser = Intent.createChooser(send, null)
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, AddActivity::class.java)))
            context.startActivity(chooser)
        }
    }
}
