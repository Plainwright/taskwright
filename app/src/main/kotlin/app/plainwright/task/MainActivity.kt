package app.plainwright.task

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.plainwright.common.about.AboutPlainwrightScreen
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.task.model.Labels
import app.plainwright.task.ui.DetailSheet
import app.plainwright.task.ui.DetailViewModel
import app.plainwright.task.ui.HomeMessage
import app.plainwright.task.ui.HomeScreen
import app.plainwright.task.ui.TasksViewModel
import app.plainwright.task.ui.TrashScreen
import app.plainwright.task.ui.Views
import app.plainwright.task.ui.ProvideClock
import app.plainwright.task.ui.ReminderAskHost

/** TaskWright's colour: indigo, with white text on top of it. */
val TaskIndigo = Color(0xFF4F46E5)

/** Pages shown instead of the home screen. A task opens in a sheet over whichever page is showing. */
private object Routes {
    const val HOME = "home"
    const val TRASH = "trash"
    const val ABOUT = "about"
}

class MainActivity : ComponentActivity() {
    /** A page or task a widget or shortcut asked for, waiting to be shown. */
    private var request by mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only a fresh start follows the intent; after a rotation the screen is already where it should be.
        if (savedInstanceState == null) request = Launch.request(intent)
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = TaskIndigo, onAccent = Color.White) {
                ProvideClock { ReminderAskHost { App() } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Launch.request(intent)?.let { request = it }
    }

    /** Every page, with the task sheet over whichever one is showing. */
    @Composable
    private fun App() {
        val tasks: TasksViewModel = viewModel()
        val detail: DetailViewModel = viewModel()
        var route by rememberSaveable { mutableStateOf(Routes.HOME) }
        // The home screen opens on Today, like the apps people know.
        var view by rememberSaveable { mutableStateOf(Views.TODAY) }
        var openTask by rememberSaveable { mutableStateOf<String?>(null) }
        var message by remember { mutableStateOf<HomeMessage?>(null) }

        val asked = request
        LaunchedEffect(asked) {
            if (asked == null) return@LaunchedEffect
            route = Routes.HOME
            asked.view?.let { view = it }
            openTask = asked.taskId
            request = null
        }

        when (route) {
            Routes.TRASH -> TrashScreen(vm = tasks, onBack = { route = Routes.HOME })
            Routes.ABOUT -> {
                BackHandler { route = Routes.HOME }
                AboutPlainwrightScreen(
                    appName = getString(R.string.app_name),
                    versionName = BuildConfig.VERSION_NAME,
                    repo = "taskwright",
                    onBack = { route = Routes.HOME },
                )
            }
            else -> HomeScreen(
                vm = tasks,
                view = view,
                onView = { view = it },
                onOpenTask = { openTask = it },
                onTrash = { route = Routes.TRASH },
                onAbout = { route = Routes.ABOUT },
                message = message,
                onMessageShown = { message = null },
            )
        }

        val taskId = openTask
        if (taskId != null) {
            val lists by tasks.lists.collectAsStateWithLifecycle()
            val all by tasks.tasks.collectAsStateWithLifecycle()
            DetailSheet(
                taskId = taskId,
                vm = detail,
                lists = lists,
                knownLabels = Labels.inUse(all.orEmpty()).map { it.first },
                onClose = { openTask = null },
                onTrashed = { id ->
                    openTask = null
                    message = HomeMessage(setOf(id))
                    route = Routes.HOME
                },
            )
        }
    }
}
