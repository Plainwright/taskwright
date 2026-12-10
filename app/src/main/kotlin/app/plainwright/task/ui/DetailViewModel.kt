package app.plainwright.task.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Task
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.Subtasks
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A sub-task row while it's being edited; [key] keeps focus steady while the text changes. */
data class EditSubtask(val key: Long, val text: String, val done: Boolean)

data class DetailState(
    /** The task as it was loaded, or null while loading or when it no longer exists. */
    val task: Task? = null,
    val missing: Boolean = false,
    val title: String = "",
    val notes: String = "",
    val subtasks: List<EditSubtask> = emptyList(),
    val due: Long? = null,
    val priority: Int = 0,
    val listId: String = "",
    val completedAt: Long? = null,
)

/** Edits one task and saves as you type. There is no Save button: leaving the screen keeps every change. */
class DetailViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as TaskWrightApp).database.tasks()

    private val _state = MutableStateFlow(DetailState())
    val state: StateFlow<DetailState> = _state.asStateFlow()

    private var openId: String? = null
    private var nextKey = 0L
    private var saveJob: Job? = null
    private var dirty = false
    /** Saves run one at a time, in order, so an older copy never overwrites a newer one. */
    private val writeLock = Mutex()

    fun open(id: String) {
        if (openId == id) return
        saveNow()
        openId = id
        dirty = false
        _state.value = DetailState()
        viewModelScope.launch {
            val task = dao.get(id)
            if (openId != id) return@launch
            _state.value = if (task == null || task.deletedAt != null) {
                DetailState(missing = true)
            } else {
                DetailState(
                    task = task,
                    title = task.title,
                    notes = task.notes,
                    subtasks = Subtasks.parse(task.subtasks).map { EditSubtask(nextKey++, it.text, it.done) },
                    due = task.due,
                    priority = task.priority,
                    listId = task.listId,
                    completedAt = task.completedAt,
                )
            }
        }
    }

    fun setTitle(value: String) = change { it.copy(title = value.replace('\n', ' ')) }
    fun setNotes(value: String) = change { it.copy(notes = value) }
    fun setDue(value: Long?) = change { it.copy(due = value) }
    fun setPriority(value: Int) = change { it.copy(priority = value) }
    fun setList(value: String) = change { it.copy(listId = value) }
    fun toggleCompleted() = change { it.copy(completedAt = if (it.completedAt == null) System.currentTimeMillis() else null) }

    fun setSubtaskText(key: Long, text: String) =
        change { s -> s.copy(subtasks = s.subtasks.map { if (it.key == key) it.copy(text = text) else it }) }

    fun toggleSubtask(key: Long) =
        change { s -> s.copy(subtasks = s.subtasks.map { if (it.key == key) it.copy(done = !it.done) else it }) }

    /** Adds an empty sub-task after [afterKey], or at the end, and returns its key. */
    fun addSubtask(afterKey: Long?): Long {
        val item = EditSubtask(nextKey++, "", false)
        change { s ->
            val index = s.subtasks.indexOfFirst { it.key == afterKey }
            val items = s.subtasks.toMutableList()
            if (index >= 0) items.add(index + 1, item) else items.add(item)
            s.copy(subtasks = items)
        }
        return item.key
    }

    fun removeSubtask(key: Long) = change { s -> s.copy(subtasks = s.subtasks.filterNot { it.key == key }) }

    /** Saves straight away, for example when leaving the screen or the app going to the background. */
    fun saveNow() {
        saveJob?.cancel()
        if (!dirty) return
        dirty = false
        val s = _state.value
        viewModelScope.launch { persist(s) }
    }

    /** Leaves the task, keeping every change. */
    fun close() {
        saveNow()
        openId = null
        _state.value = DetailState()
    }

    /** Sends the task to the Trash and leaves it. */
    fun moveToTrash(): String? {
        val id = _state.value.task?.id ?: return null
        saveNow()
        openId = null
        _state.value = DetailState()
        viewModelScope.launch { writeLock.withLock { dao.moveToTrash(listOf(id), System.currentTimeMillis()) } }
        return id
    }

    private fun change(block: (DetailState) -> DetailState) {
        if (_state.value.task == null) return
        _state.update(block)
        dirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            saveNow()
        }
    }

    private suspend fun persist(s: DetailState) {
        val base = s.task ?: return
        writeLock.withLock {
            // Start from what's stored, so a change made elsewhere (like the Trash) isn't undone.
            val stored = dao.get(base.id) ?: return
            dao.upsert(
                stored.copy(
                    title = s.title.trim(),
                    notes = s.notes,
                    subtasks = Subtasks.format(s.subtasks.map { Subtask(it.text, it.done) }),
                    due = s.due,
                    priority = s.priority,
                    listId = s.listId,
                    completedAt = s.completedAt,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }
}
