package app.plainwright.task

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import app.plainwright.task.ui.DetailSheet
import app.plainwright.task.ui.DetailViewModel
import app.plainwright.task.ui.HomeMessage
import app.plainwright.task.ui.HomeScreen
import app.plainwright.task.ui.SearchScreen
import app.plainwright.task.ui.TasksViewModel
import app.plainwright.task.ui.TrashScreen
import app.plainwright.task.ui.Views

/** TaskWright's colour: indigo, with white text on top of it. */
val TaskIndigo = Color(0xFF4F46E5)

/** Pages shown instead of the home screen. A task opens in a sheet over whichever page is showing. */
private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val TRASH = "trash"
    const val ABOUT = "about"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = TaskIndigo, onAccent = Color.White) {
                val tasks: TasksViewModel = viewModel()
                val detail: DetailViewModel = viewModel()
                var route by rememberSaveable { mutableStateOf(Routes.HOME) }
                // The home screen opens on Today, like the apps people know.
                var view by rememberSaveable { mutableStateOf(Views.TODAY) }
                var openTask by rememberSaveable { mutableStateOf<String?>(null) }
                var message by remember { mutableStateOf<HomeMessage?>(null) }

                fun goHome(target: String) {
                    view = target
                    route = Routes.HOME
                }

                when (route) {
                    Routes.TRASH -> TrashScreen(vm = tasks, onBack = { route = Routes.HOME })
                    Routes.SEARCH -> SearchScreen(
                        vm = tasks,
                        onBack = { route = Routes.HOME },
                        onOpenTask = { openTask = it },
                        onView = ::goHome,
                    )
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
                        onSearch = {
                            tasks.setQuery("")
                            route = Routes.SEARCH
                        },
                        onTrash = { route = Routes.TRASH },
                        onAbout = { route = Routes.ABOUT },
                        message = message,
                        onMessageShown = { message = null },
                    )
                }

                val taskId = openTask
                if (taskId != null) {
                    val lists by tasks.lists.collectAsStateWithLifecycle()
                    DetailSheet(
                        taskId = taskId,
                        vm = detail,
                        lists = lists,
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
    }
}
