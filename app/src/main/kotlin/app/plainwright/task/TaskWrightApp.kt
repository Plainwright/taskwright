package app.plainwright.task

import android.app.Application
import app.plainwright.task.data.Settings
import app.plainwright.task.data.TaskDatabase

/** Holds the one database and settings store the whole app shares. */
class TaskWrightApp : Application() {
    val database: TaskDatabase by lazy { TaskDatabase.create(this) }
    val settings: Settings by lazy { Settings(this) }
}
