package app.plainwright.task.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.withSchedule
import app.plainwright.task.model.Trash
import app.plainwright.task.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** Every task and list, and everything done to them outside the task screen. */
class TasksViewModel(app: Application) : AndroidViewModel(app) {
    private val tw = app as TaskWrightApp
    private val dao = tw.database.tasks()
    private val settings = tw.settings

    /** Null until the tasks have loaded, so empty states don't flash. */
    val tasks: StateFlow<List<Task>?> =
        dao.observeTasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lists: StateFlow<List<TaskList>> =
        dao.observeLists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trash: StateFlow<List<Task>?> =
        dao.observeTrash().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sort = MutableStateFlow(settings.sort)
    val sort: StateFlow<TaskSort> = _sort.asStateFlow()
    private val _showCompleted = MutableStateFlow(settings.showCompleted)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    init {
        viewModelScope.launch {
            dao.ensureList(TaskList.INBOX_ID, app.getString(R.string.inbox))
            dao.deleteTrashedBefore(Trash.cutoff(System.currentTimeMillis()))
        }
    }

    fun setSort(value: TaskSort) {
        _sort.value = value
        settings.sort = value
        // List widgets follow the same order.
        tw.scope.launch(Dispatchers.IO) { Widgets.refreshAll(tw) }
    }

    fun setShowCompleted(value: Boolean) {
        _showCompleted.value = value
        settings.showCompleted = value
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    /** Adds a task. It's saved even if the screen closes straight away, as quick add over another app does. */
    fun addTask(title: String, notes: String, schedule: Schedule, priority: Int, listId: String) = tw.scope.launch {
        val now = System.currentTimeMillis()
        dao.upsert(
            Task(
                id = UUID.randomUUID().toString(),
                listId = listId,
                title = title.trim(),
                notes = notes.trim(),
                priority = priority,
                createdAt = now,
                updatedAt = now,
            ).withSchedule(schedule),
        )
    }

    /** Ticks tasks off; a repeating task moves to its next date instead. */
    fun complete(ids: Set<String>) = launch { dao.complete(ids.toList(), System.currentTimeMillis()) }

    /** Marks tasks as not done again. */
    fun reopen(ids: Set<String>) = launch { dao.setCompleted(ids.toList(), null, System.currentTimeMillis()) }

    /** Undo for completing or moving tasks: puts their dates, repeats, sub-tasks and done state back as in [before]. */
    fun putBack(before: List<Task>) = launch { dao.putBack(before, System.currentTimeMillis()) }

    fun setDue(ids: Set<String>, due: Long?) = launch { dao.setDue(ids.toList(), due, System.currentTimeMillis()) }

    fun setSchedule(id: String, schedule: Schedule) = launch { dao.setSchedule(id, schedule, System.currentTimeMillis()) }

    fun setPriority(ids: Set<String>, priority: Int) =
        launch { dao.setPriority(ids.toList(), priority, System.currentTimeMillis()) }

    fun setList(ids: Set<String>, listId: String) = launch { dao.setList(ids.toList(), listId, System.currentTimeMillis()) }

    fun moveToTrash(ids: Set<String>) = launch { dao.moveToTrash(ids.toList(), System.currentTimeMillis()) }

    fun restore(ids: Set<String>) = launch { dao.restore(ids.toList()) }

    fun deleteForever(ids: Set<String>) = launch { dao.deleteForever(ids.toList()) }

    fun emptyTrash() = launch { dao.emptyTrash() }

    /** Makes a new list and returns its id straight away, so the app can open it. */
    fun createList(name: String, color: Int): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        launch { dao.upsertList(TaskList(id = id, name = name.trim(), color = color, createdAt = now, updatedAt = now)) }
        return id
    }

    fun updateList(list: TaskList, name: String, color: Int) = launch {
        dao.upsertList(list.copy(name = name.trim(), color = color, updatedAt = System.currentTimeMillis()))
    }

    fun deleteList(id: String) = launch { dao.deleteList(id, System.currentTimeMillis()) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
