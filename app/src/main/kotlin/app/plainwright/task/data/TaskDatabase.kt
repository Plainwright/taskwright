package app.plainwright.task.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The tasks and lists, stored only on this phone.
 * Version 2 (TaskWright 0.0.6) adds a task's time, reminder and repeat; existing tasks keep everything and get none.
 * Version 3 (TaskWright 0.2.0) adds when a snoozed reminder shows again; existing tasks aren't snoozed.
 * Version 4 (TaskWright 0.3.0) adds sections and your own order; existing tasks are in no section, in the order they were
 * added.
 * Version 5 (TaskWright 0.4.0) adds more reminders and labels; existing tasks have none.
 */
@Database(
    entities = [Task::class, TaskList::class, Section::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class TaskDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    companion object {
        fun create(context: Context): TaskDatabase =
            Room.databaseBuilder(context, TaskDatabase::class.java, "tasks.db").build()
    }
}
