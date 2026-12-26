package app.plainwright.task.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import app.plainwright.task.BuildConfig
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Backup
import app.plainwright.task.model.BackupContents
import app.plainwright.task.model.Drop
import app.plainwright.task.model.Labels
import app.plainwright.task.model.ReadResult
import app.plainwright.task.model.ReminderTimes
import app.plainwright.task.model.RestoreMode
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.planRestore
import app.plainwright.task.model.SectionGroup
import app.plainwright.task.model.TaskOrder
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.withSchedule
import app.plainwright.task.model.Todoist
import app.plainwright.task.model.Trash
import app.plainwright.task.reminders.Reminders
import app.plainwright.task.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.OutputStream
import java.time.LocalDateTime
import java.util.UUID

/** A backup that has been read and waits for the person to pick merge or replace, or to cancel. */
data class PendingRestore(val contents: BackupContents)

/** Every task and list, everything done to them outside the task screen, and backups. */
class TasksViewModel(app: Application) : AndroidViewModel(app) {
    private val tw = app as TaskWrightApp
    private val db = tw.database
    private val dao = db.tasks()
    private val settings = tw.settings

    /** Null until the tasks have loaded, so empty states don't flash. */
    val tasks: StateFlow<List<Task>?> =
        dao.observeTasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lists: StateFlow<List<TaskList>> =
        dao.observeLists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Every list's sections, in order. */
    val sections: StateFlow<List<Section>> =
        dao.observeSections().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trash: StateFlow<List<Task>?> =
        dao.observeTrash().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sort = MutableStateFlow(settings.sort)
    val sort: StateFlow<TaskSort> = _sort.asStateFlow()
    private val _showCompleted = MutableStateFlow(settings.showCompleted)
    val showCompleted: StateFlow<Boolean> = _showCompleted.asStateFlow()
    private val _boards = MutableStateFlow(settings.boards)

    /** The ids of the lists shown as a board. */
    val boards: StateFlow<Set<String>> = _boards.asStateFlow()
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

    /** Shows list [listId] as a board, or as a list again. */
    fun setBoard(listId: String, board: Boolean) {
        val value = if (board) _boards.value + listId else _boards.value - listId
        _boards.value = value
        settings.boards = value
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    /** Adds a task. It's saved even if the screen closes straight away, as quick add over another app does. */
    fun addTask(
        title: String,
        notes: String,
        schedule: Schedule,
        priority: Int,
        listId: String,
        sectionId: String? = null,
        labels: List<String> = emptyList(),
    ) = tw.scope.launch {
        val now = System.currentTimeMillis()
        dao.upsert(
            Task(
                id = UUID.randomUUID().toString(),
                listId = listId,
                sectionId = sectionId,
                title = title.trim(),
                notes = notes.trim(),
                priority = priority,
                labels = Labels.format(labels),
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

    fun setLabels(id: String, labels: List<String>) = launch { dao.setLabels(id, Labels.format(labels), System.currentTimeMillis()) }

    /** Calls a label [to] on every task that has it, or takes it off them when that is null. The tasks stay. */
    fun renameLabel(from: String, to: String?) = launch { dao.renameLabel(from, to, System.currentTimeMillis()) }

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

    // Sections, and your own order

    /** Adds a section at the end of list [listId]. */
    fun addSection(listId: String, name: String) = launch {
        val now = System.currentTimeMillis()
        val last = dao.allSections().filter { it.listId == listId }.maxOfOrNull { it.position } ?: 0.0
        dao.upsertSections(listOf(Section(UUID.randomUUID().toString(), listId, name.trim(), last + 1, false, now, now)))
    }

    fun renameSection(id: String, name: String) = launch { dao.renameSection(id, name.trim(), System.currentTimeMillis()) }

    fun setCollapsed(id: String, collapsed: Boolean) = launch { dao.setCollapsed(id, collapsed) }

    /** Swaps a section with the one above it, or [down] with the one below. */
    fun moveSection(section: Section, down: Boolean) = launch {
        val all = dao.allSections().filter { it.listId == section.listId }
        val from = all.indexOfFirst { it.id == section.id }
        val to = if (down) from + 1 else from - 1
        if (from < 0 || to !in all.indices) return@launch
        val now = System.currentTimeMillis()
        // Numbered again from the start, so two with the same place can't stick together.
        val order = all.toMutableList().apply { add(to, removeAt(from)) }
        dao.upsertSections(order.mapIndexed { i, s -> s.copy(position = i + 1.0, updatedAt = now) })
    }

    /** Deletes a section; its tasks stay in the list. */
    fun deleteSection(id: String) = launch { dao.deleteSection(id) }

    fun setSection(taskId: String, sectionId: String?) = launch { dao.setSection(taskId, sectionId, System.currentTimeMillis()) }

    /** Task [id] was dragged so that the list's rows now read [rows] (see [TaskOrder.rows]); [groups] is how it was. */
    fun arrange(rows: List<String>, id: String, groups: List<SectionGroup>) {
        put(id, TaskOrder.drop(rows, id), groups)
    }

    /**
     * Task [id] was let go at [drop], among the open tasks of that section. A list not in your own order puts it where
     * its order says, so then only the section changes.
     */
    fun drop(id: String, drop: Drop, groups: List<SectionGroup>) {
        if (_sort.value == TaskSort.MANUAL) return put(id, drop, groups)
        val from = groups.firstOrNull { g -> g.tasks.any { it.id == id } } ?: return
        if (from.section?.id != drop.sectionId) setSection(id, drop.sectionId)
    }

    private fun put(id: String, drop: Drop, groups: List<SectionGroup>) {
        val moved = groups.firstNotNullOfOrNull { g -> g.tasks.firstOrNull { it.id == id } } ?: return
        val others = groups.firstOrNull { it.section?.id == drop.sectionId }?.tasks.orEmpty().filter { it.id != id }
        val now = System.currentTimeMillis()
        launch { dao.arrange(id, drop.sectionId, TaskOrder.place(others, drop.index, moved, now), now) }
    }

    // Backups

    private val _backupMessages = Channel<String>(Channel.BUFFERED)

    /** One line to show after a backup or restore, ready to read. */
    val backupMessages: Flow<String> = _backupMessages.receiveAsFlow()

    private val _restoredReminders = Channel<Unit>(Channel.CONFLATED)

    /**
     * Sent when a restore brought reminders still to come, so TaskWright can ask for what reminders need, as it does
     * the first time a reminder is set; on a new phone it hasn't asked yet.
     */
    val restoredReminders: Flow<Unit> = _restoredReminders.receiveAsFlow()

    private val _pendingRestore = MutableStateFlow<PendingRestore?>(null)

    /** A backup read and checked, waiting for the person to confirm how to restore it. */
    val pendingRestore: StateFlow<PendingRestore?> = _pendingRestore.asStateFlow()

    /** Writes every list and task, done and trashed ones too, into the file the person just created. */
    fun backUp(uri: Uri) = launch {
        val app = getApplication<Application>()
        val message = try {
            val lists = dao.allLists()
            val tasks = dao.allTasks()
            val sections = dao.allSections()
            val bytes = withContext(Dispatchers.Default) {
                Backup.write(lists, tasks, BuildConfig.VERSION_NAME, System.currentTimeMillis(), sections).toByteArray(Charsets.UTF_8)
            }
            withContext(Dispatchers.IO) { openForWriting(uri).use { it.write(bytes) } }
            app.resources.getQuantityString(R.plurals.backup_saved, tasks.size, tasks.size)
        } catch (e: Exception) {
            app.getString(R.string.backup_failed)
        } catch (e: OutOfMemoryError) {
            app.getString(R.string.backup_failed)
        }
        _backupMessages.send(message)
    }

    /**
     * Reads a backup the person picked. Nothing changes yet: a good backup waits in [pendingRestore] for them to
     * choose merge or replace; anything else is explained in a message.
     */
    fun openBackup(uri: Uri) = launch {
        val app = getApplication<Application>()
        // Reading and checking the file happen off the main thread, so a big backup can't freeze the app.
        val read = try {
            val text = withContext(Dispatchers.IO) { readText(uri) }
            withContext(Dispatchers.Default) { Backup.read(text) }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
        val message = when (read) {
            null -> app.getString(R.string.restore_cant_open)
            ReadResult.NotABackup -> app.getString(R.string.restore_not_backup)
            is ReadResult.OtherApp -> app.getString(R.string.restore_other_app)
            ReadResult.NewerFormat -> app.getString(R.string.restore_newer)
            ReadResult.Damaged -> app.getString(R.string.restore_damaged)
            is ReadResult.Ok -> if (read.contents.tasks.isEmpty() && read.contents.lists.none { !it.isInbox }) {
                app.getString(R.string.restore_empty)
            } else {
                _pendingRestore.value = PendingRestore(read.contents)
                null
            }
        }
        if (message != null) _backupMessages.send(message)
    }

    fun cancelRestore() {
        _pendingRestore.value = null
    }

    /** Restores the waiting backup: merged into what's on the phone, or in place of it. */
    fun confirmRestore(mode: RestoreMode) {
        val pending = _pendingRestore.value ?: return
        _pendingRestore.value = null
        // On the app's scope, so leaving the screen can't stop a restore halfway.
        tw.scope.launch {
            val app = getApplication<Application>()
            val res = app.resources
            val message = try {
                val inbox = app.getString(R.string.inbox)
                val plan = db.withTransaction {
                    val plan = planRestore(mode, dao.allLists(), dao.allTasks(), pending.contents, inbox, phoneSections = dao.allSections())
                    when (mode) {
                        RestoreMode.REPLACE -> dao.replaceAll(plan.lists, plan.tasks, plan.sections)
                        RestoreMode.MERGE -> dao.writeAll(plan.lists, plan.tasks, plan.sections)
                    }
                    plan
                }
                // Restored tasks bring their reminders; the ones still to come get their alarms now.
                withContext(Dispatchers.IO) {
                    Reminders.sync(tw)
                    Widgets.refreshAll(tw)
                }
                val now = System.currentTimeMillis()
                if (plan.tasks.any { task -> ReminderTimes.all(task).values.any { it > now } }) _restoredReminders.send(Unit)
                when (mode) {
                    RestoreMode.REPLACE -> res.getQuantityString(R.plurals.restore_replaced, plan.added, plan.added)
                    RestoreMode.MERGE ->
                        res.getQuantityString(R.plurals.restore_merged, plan.added, plan.added, plan.updated, plan.unchanged)
                }
            } catch (e: Exception) {
                app.getString(R.string.restore_failed)
            }
            _backupMessages.send(message)
        }
    }

    /** Adds the tasks in a file from Todoist: an exported project, or a backup with all of them. Nothing here is changed. */
    fun importTodoist(uri: Uri) {
        tw.scope.launch {
            val app = getApplication<Application>()
            val res = app.resources
            val message = try {
                val bytes = withContext(Dispatchers.IO) { readBytes(uri) }
                val now = System.currentTimeMillis()
                val read = bytes?.let {
                    withContext(Dispatchers.Default) { Todoist.read(it, fileName(uri), LocalDateTime.now(), now, app.getString(R.string.inbox)) }
                }
                if (read == null) app.getString(R.string.import_not_todoist) else {
                    val added = db.withTransaction {
                        // What was imported before is left as it is now, also when it is in the Trash.
                        val mine = dao.allTasks().map { it.id }.toSet()
                        val tasks = read.tasks.filter { it.id !in mine }
                        val lists = dao.allLists().map { it.id }.toSet()
                        val sections = dao.allSections().map { it.id }.toSet()
                        val used = tasks.map { it.listId }.toSet()
                        val newLists = read.lists.filter { it.id !in lists && (it.id in used || read.tasks.none { t -> t.listId == it.id }) }
                        val known = lists + newLists.map { it.id }
                        val newSections = read.sections.filter { it.id !in sections && it.listId in known }
                        val headings = sections + newSections.map { it.id }
                        dao.writeAll(newLists, tasks.map { it.copy(sectionId = it.sectionId?.takeIf(headings::contains)) }, newSections)
                        read.boards.filter { id -> newLists.any { it.id == id } }.forEach { setBoard(it, true) }
                        tasks
                    }
                    withContext(Dispatchers.IO) {
                        Reminders.sync(tw)
                        Widgets.refreshAll(tw)
                    }
                    if (added.any { task -> ReminderTimes.all(task).values.any { it > now } }) _restoredReminders.send(Unit)
                    val done = if (added.isEmpty()) app.getString(R.string.import_nothing_new)
                    else res.getQuantityString(R.plurals.import_added, added.size, added.size)
                    if (added.isEmpty() || read.unreadDates == 0) done
                    else done + " " + res.getQuantityString(R.plurals.import_dates_unread, read.unreadDates, read.unreadDates)
                }
            } catch (e: Exception) {
                app.getString(R.string.import_failed)
            } catch (e: OutOfMemoryError) {
                app.getString(R.string.import_failed)
            }
            _backupMessages.send(message)
        }
    }

    /** What the app holding the file calls it, for the name of the list. */
    private fun fileName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        val named = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
        return named ?: uri.lastPathSegment.orEmpty()
    }

    /**
     * Opens the chosen file for writing from the start. "wt" empties it first: some file apps ignore that a
     * plain "w" should, and a shorter backup written over a longer file would end in leftover bytes and be
     * damaged. A few file apps don't know "wt", so those get "w".
     */
    private fun openForWriting(uri: Uri): OutputStream {
        val resolver = getApplication<Application>().contentResolver
        val stream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: IllegalArgumentException) {
            null
        } catch (e: FileNotFoundException) {
            null
        } catch (e: UnsupportedOperationException) {
            null
        }
        return stream ?: resolver.openOutputStream(uri, "w") ?: error("No file to write to")
    }

    /** The file's text, or "" when it's too big to be a TaskWright backup. */
    private fun readText(uri: Uri): String = readBytes(uri)?.toString(Charsets.UTF_8).orEmpty() // "" reads as "not a backup"

    /** The file, or null when it's bigger than any backup. */
    private fun readBytes(uri: Uri): ByteArray? {
        val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: error("Can't open the file")
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_BACKUP_BYTES) return null
            }
            return out.toByteArray()
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private companion object {
        /**
         * Far more than any phone's tasks (about 30 million letters); a bigger file isn't a TaskWright backup.
         * Kept well below what a small phone can hold in memory while reading the file.
         */
        const val MAX_BACKUP_BYTES = 32L * 1024 * 1024
    }
}
