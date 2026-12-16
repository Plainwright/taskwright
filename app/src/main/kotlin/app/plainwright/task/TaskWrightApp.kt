package app.plainwright.task

import android.app.Application
import android.content.res.Configuration
import app.plainwright.task.data.Settings
import app.plainwright.task.data.TaskDatabase
import app.plainwright.task.reminders.Reminders
import app.plainwright.task.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the one database and settings store the whole app shares. */
class TaskWrightApp : Application() {
    val database: TaskDatabase by lazy { TaskDatabase.create(this) }
    val settings: Settings by lazy { Settings(this) }

    /** Work that outlives any one screen, such as keeping home-screen widgets and reminders up to date. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var nightMode = 0

    override fun onCreate() {
        super.onCreate()
        nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        Widgets.follow(this)
        Reminders.follow(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Before Android 12 a widget's colours are worked out here, so redraw them when dark mode turns on or off.
        val night = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (night != nightMode) {
            nightMode = night
            scope.launch(Dispatchers.IO) { Widgets.refreshAll(this@TaskWrightApp) }
        }
    }
}
