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
import app.plainwright.task.ui.DetailScreen
import app.plainwright.task.ui.DetailViewModel
import app.plainwright.task.ui.HomeMessage
import app.plainwright.task.ui.HomeScreen
import app.plainwright.task.ui.TasksViewModel
import app.plainwright.task.ui.TrashScreen
import app.plainwright.task.ui.Views

/** TaskWright's colour: indigo, with white text on top of it. */
val TaskIndigo = Color(0xFF4F46E5)

/** Screens shown on top of the home screen: the Trash, About, or one task ("task/<id>"). */
private object Routes {
    const val HOME = "home"
    const val TRASH = "trash"
    const val ABOUT = "about"
    fun task(id: String) = "task/$id"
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
                var message by remember { mutableStateOf<HomeMessage?>(null) }

                when {
                    route == Routes.TRASH -> TrashScreen(vm = tasks, onBack = { route = Routes.HOME })
                    route == Routes.ABOUT -> {
                        BackHandler { route = Routes.HOME }
                        AboutPlainwrightScreen(
                            appName = getString(R.string.app_name),
                            versionName = BuildConfig.VERSION_NAME,
                            repo = "taskwright",
                            onBack = { route = Routes.HOME },
                        )
                    }
                    route.startsWith("task/") -> {
                        val lists by tasks.lists.collectAsStateWithLifecycle()
                        DetailScreen(
                            taskId = route.removePrefix("task/"),
                            vm = detail,
                            lists = lists,
                            onClose = { route = Routes.HOME },
                            onTrashed = { id ->
                                message = HomeMessage(setOf(id))
                                route = Routes.HOME
                            },
                        )
                    }
                    else -> HomeScreen(
                        vm = tasks,
                        view = view,
                        onView = { view = it },
                        onOpenTask = { route = Routes.task(it) },
                        onTrash = { route = Routes.TRASH },
                        onAbout = { route = Routes.ABOUT },
                        message = message,
                        onMessageShown = { message = null },
                    )
                }
            }
        }
    }
}
