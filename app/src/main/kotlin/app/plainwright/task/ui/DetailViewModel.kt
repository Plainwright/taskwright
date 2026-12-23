package app.plainwright.task.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Task
import app.plainwright.task.model.Labels
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.SnoozeChoice
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.Subtasks
import app.plainwright.task.model.schedule
import app.plainwright.task.model.today
import app.plainwright.task.model.withSchedule
import app.plainwright.task.reminders.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** A sub-task row while it's being edited; [key] keeps focus steady while the text changes. */
data class EditSubtask(val key: Long, val text: String, val done: Boolean)

data class DetailState(
    /** The task as it was loaded, or null while loading or when it no longer exists. */
    val task: Task? = null,
    val missing: Boolean = false,
    val title: String = "",
    val notes: String = "",
    val subtasks: List<EditSubtask> = emptyList(),
    /** The day, time, reminder and repeat. */
    val schedule: Schedule = Schedule(),
    val priority: Int = 0,
    val listId: String = "",
    val labels: List<String> = emptyList(),
    val completedAt: Long? = null,
    /** When the snoozed reminder shows again, or null; see [app.plainwright.task.model.Snooze]. */
    val snoozedUntil: Long? = null,
) {
    val due: Long? get() = schedule.due
}

/** Edits one task and saves as you type. There is no Save button: leaving the screen keeps every change. */
class DetailViewModel(app: Application) : AndroidViewModel(app) {
    private val tw = app as TaskWrightApp
    private val dao = tw.database.tasks()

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
                    schedule = task.schedule,
                    priority = task.priority,
                    listId = task.listId,
                    labels = Labels.parse(task.labels),
                    completedAt = task.completedAt,
                    snoozedUntil = task.snoozedUntil,
                )
            }
        }
    }

    /**
     * Snoozes the reminder with [choice], or stops snoozing it when [choice] is null. Saved straight away, after any
     * change still waiting, and the reminder on screen goes away.
     */
    fun snooze(choice: SnoozeChoice?) {
        val id = _state.value.task?.id ?: return
        saveNow()
        viewModelScope.launch {
            writeLock.withLock {
                withContext(Dispatchers.IO) {
                    if (choice != null) {
                        Reminders.snooze(tw, id, choice)
                    } else {
                        dao.setSnoozedUntil(id, null, System.currentTimeMillis())
                        Reminders.sync(tw)
                    }
                }
                val until = dao.get(id)?.snoozedUntil
                if (openId == id) _state.update { it.copy(snoozedUntil = until) }
            }
        }
    }

    fun setTitle(value: String) = change { it.copy(title = value.replace('\n', ' ')) }
    fun setNotes(value: String) = change { it.copy(notes = value) }
    fun setSchedule(value: Schedule) = change { it.copy(schedule = value) }
    fun toggleReminder(minutes: Int) = change { it.copy(schedule = it.schedule.toggleReminder(minutes)) }
    fun clearReminders() = change { it.copy(schedule = it.schedule.withReminders(emptyList())) }
    fun setLabels(value: List<String>) = change { it.copy(labels = value) }
    fun setPriority(value: Int) = change { it.copy(priority = value) }
    fun setList(value: String) = change { it.copy(listId = value) }

    /**
     * Ticks the task off, or back on. A repeating task moves to its next date instead, with its sub-tasks unticked;
     * the date it moved to is returned so the sheet can say so.
     */
    fun toggleCompleted(): Long? {
        val s = _state.value
        val rule = s.schedule.repeat
        val due = s.schedule.due
        if (s.completedAt == null && rule != null && due != null) {
            val next = rule.next(LocalDate.ofEpochDay(due), today(System.currentTimeMillis())).toEpochDay()
            change { it.copy(schedule = it.schedule.copy(due = next), subtasks = it.subtasks.map { st -> st.copy(done = false) }) }
            return next
        }
        change { it.copy(completedAt = if (it.completedAt == null) System.currentTimeMillis() else null) }
        return null
    }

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
        _state.update { old ->
            val new = block(old)
            // A new day, time or reminder, or ticking the task off, ends a snooze, as it does when saved.
            val a = old.schedule
            val b = new.schedule
            val moved = a.due != b.due || a.time != b.time || a.reminders != b.reminders
            if (moved || new.completedAt != null) new.copy(snoozedUntil = null) else new
        }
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
                    priority = s.priority,
                    listId = s.listId,
                    labels = Labels.format(s.labels),
                    // In another list it comes last, under no section.
                    sectionId = stored.sectionId.takeIf { stored.listId == s.listId },
                    position = if (stored.listId == s.listId) stored.position else System.currentTimeMillis().toDouble(),
                    completedAt = s.completedAt,
                    snoozedUntil = if (s.completedAt != null) null else stored.snoozedUntil,
                    updatedAt = System.currentTimeMillis(),
                ).withSchedule(s.schedule),
            )
        }
    }
}
