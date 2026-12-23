package app.plainwright.task.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.plainwright.task.model.Labels
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.completed
import app.plainwright.task.model.schedule
import app.plainwright.task.model.withSchedule
import kotlinx.coroutines.flow.Flow

/**
 * Methods that take many ids run their query a batch at a time, all in one transaction (see [inBatches]); call those
 * rather than the `…Batch` queries, which take at most [BATCH_SIZE] ids.
 */
@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL")
    fun observeTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<Task>>

    /** Every task now, for home-screen widgets. Blocks: call it off the main thread. */
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL")
    fun tasksNow(): List<Task>

    /** Every list now, for home-screen widgets. Blocks: call it off the main thread. */
    @Query("SELECT * FROM lists ORDER BY createdAt")
    fun listsNow(): List<TaskList>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: String): Task?

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observe(id: String): Flow<Task?>

    @Query("SELECT * FROM tasks WHERE id IN (:ids)")
    suspend fun getManyBatch(ids: List<String>): List<Task>

    /** The tasks with these ids, any number of them. */
    @Transaction
    suspend fun getMany(ids: List<String>): List<Task> = inBatches(ids) { getManyBatch(it) }.flatten()

    @Upsert
    suspend fun upsert(task: Task)

    @Upsert
    suspend fun upsertAll(tasks: List<Task>)

    /** Done or not, a snoozed reminder is over. */
    @Query("UPDATE tasks SET completedAt = :at, snoozedUntil = NULL, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setCompletedBatch(ids: List<String>, at: Long?, now: Long)

    @Transaction
    suspend fun setCompleted(ids: List<String>, at: Long?, now: Long) {
        inBatches(ids) { setCompletedBatch(it, at, now) }
    }

    /**
     * Ticks tasks off. Repeating tasks move to their next date instead of being finished. Returns the tasks as they
     * were, for Undo; tasks already done or in the Trash are left alone.
     */
    @Transaction
    suspend fun complete(ids: List<String>, now: Long): List<Task> {
        val before = getMany(ids).filter { it.completedAt == null && it.deletedAt == null }
        upsertAll(before.map { it.completed(now) })
        return before
    }

    /** Moves tasks to [due], keeping their times; a repeat counts from the new day. No day clears time and repeat. */
    @Transaction
    suspend fun setDue(ids: List<String>, due: Long?, now: Long) {
        upsertAll(getMany(ids).map { it.withSchedule(it.schedule.withDate(due)).copy(updatedAt = now) })
    }

    /** Sets a task's day, time, reminder and repeat at once. */
    @Transaction
    suspend fun setSchedule(id: String, schedule: Schedule, now: Long) {
        val task = get(id) ?: return
        upsert(task.withSchedule(schedule).copy(updatedAt = now))
    }

    /**
     * Undo: puts back each task's day, time, reminder, repeat, snooze, sub-tasks and done state as they were in
     * [before].
     */
    @Transaction
    suspend fun putBack(before: List<Task>, now: Long) {
        val stored = getMany(before.map { it.id }).associateBy { it.id }
        upsertAll(
            before.mapNotNull { old ->
                stored[old.id]?.copy(
                    due = old.due,
                    dueTime = old.dueTime,
                    reminder = old.reminder,
                    alsoRemind = old.alsoRemind,
                    repeatRule = old.repeatRule,
                    snoozedUntil = old.snoozedUntil,
                    subtasks = old.subtasks,
                    completedAt = old.completedAt,
                    updatedAt = now,
                )
            },
        )
    }

    /** Snoozes a task's reminder until [until], or ends the snooze when it's null. */
    @Query("UPDATE tasks SET snoozedUntil = :until, updatedAt = :now WHERE id = :id")
    suspend fun setSnoozedUntil(id: String, until: Long?, now: Long)

    @Query("UPDATE tasks SET priority = :priority, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPriorityBatch(ids: List<String>, priority: Int, now: Long)

    @Transaction
    suspend fun setPriority(ids: List<String>, priority: Int, now: Long) {
        inBatches(ids) { setPriorityBatch(it, priority, now) }
    }

    /** Moves tasks to another list, last in it and under no section. Ones already there stay where they are. */
    @Query(
        "UPDATE tasks SET listId = :listId, sectionId = NULL, position = :now, updatedAt = :now " +
            "WHERE id IN (:ids) AND listId != :listId",
    )
    suspend fun setListBatch(ids: List<String>, listId: String, now: Long)

    @Transaction
    suspend fun setList(ids: List<String>, listId: String, now: Long) {
        inBatches(ids) { setListBatch(it, listId, now) }
    }

    @Query("UPDATE tasks SET labels = :labels, updatedAt = :now WHERE id = :id")
    suspend fun setLabels(id: String, labels: String, now: Long)

    /** Calls the label [from] on every task [to], done and trashed ones too, or takes it off them when that is null. */
    @Transaction
    suspend fun renameLabel(from: String, to: String?, now: Long) {
        upsertAll(allTasks().filter { Labels.has(it, from) }.map { it.copy(labels = Labels.renamed(it, from, to), updatedAt = now) })
    }

    @Query("UPDATE tasks SET deletedAt = :at WHERE id IN (:ids)")
    suspend fun moveToTrashBatch(ids: List<String>, at: Long)

    @Transaction
    suspend fun moveToTrash(ids: List<String>, at: Long) {
        inBatches(ids) { moveToTrashBatch(it, at) }
    }

    @Query("UPDATE tasks SET deletedAt = :at WHERE listId = :listId AND deletedAt IS NULL")
    suspend fun moveListToTrash(listId: String, at: Long)

    /** Brings tasks back. A task whose list was deleted meanwhile goes back to the Inbox, and one whose section was, to none. */
    @Query(
        "UPDATE tasks SET deletedAt = NULL, " +
            "listId = CASE WHEN listId IN (SELECT id FROM lists) THEN listId ELSE '" + TaskList.INBOX_ID + "' END, " +
            "sectionId = CASE WHEN sectionId IN (SELECT id FROM sections) THEN sectionId ELSE NULL END " +
            "WHERE id IN (:ids)",
    )
    suspend fun restoreBatch(ids: List<String>)

    @Transaction
    suspend fun restore(ids: List<String>) {
        inBatches(ids) { restoreBatch(it) }
    }

    @Query("DELETE FROM tasks WHERE id IN (:ids) AND deletedAt IS NOT NULL")
    suspend fun deleteForeverBatch(ids: List<String>)

    @Transaction
    suspend fun deleteForever(ids: List<String>) {
        inBatches(ids) { deleteForeverBatch(it) }
    }

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun deleteTrashedBefore(before: Long)

    // Backups

    /** Every task, done and trashed ones too, for a backup. */
    @Query("SELECT * FROM tasks")
    suspend fun allTasks(): List<Task>

    /** Every list, the Inbox too, for a backup. */
    @Query("SELECT * FROM lists ORDER BY createdAt")
    suspend fun allLists(): List<TaskList>

    @Upsert
    suspend fun upsertLists(lists: List<TaskList>)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("DELETE FROM lists")
    suspend fun deleteAllLists()

    /** Every section, for a backup. */
    @Query("SELECT * FROM sections ORDER BY position")
    suspend fun allSections(): List<Section>

    @Query("DELETE FROM sections")
    suspend fun deleteAllSections()

    /** Replace from a backup: every task, list and section on the phone goes, and these take their place. */
    @Transaction
    suspend fun replaceAll(lists: List<TaskList>, tasks: List<Task>, sections: List<Section>) {
        deleteAllTasks()
        deleteAllLists()
        deleteAllSections()
        upsertLists(lists)
        upsertSections(sections)
        upsertAll(tasks)
    }

    /** Merge from a backup: these are written over the ones with the same id, or added. */
    @Transaction
    suspend fun writeAll(lists: List<TaskList>, tasks: List<Task>, sections: List<Section>) {
        if (lists.isNotEmpty()) upsertLists(lists)
        if (sections.isNotEmpty()) upsertSections(sections)
        if (tasks.isNotEmpty()) upsertAll(tasks)
    }

    // Lists

    @Query("SELECT * FROM lists ORDER BY createdAt")
    fun observeLists(): Flow<List<TaskList>>

    @Upsert
    suspend fun upsertList(list: TaskList)

    @Query("INSERT OR IGNORE INTO lists (id, name, color, createdAt, updatedAt) VALUES (:id, :name, 0, 0, 0)")
    suspend fun ensureList(id: String, name: String)

    @Query("DELETE FROM lists WHERE id = :id AND id != '" + TaskList.INBOX_ID + "'")
    suspend fun deleteListRow(id: String)

    /** Deletes a list. Its tasks go to the Trash, where they can still be restored into the Inbox. */
    @Transaction
    suspend fun deleteList(id: String, at: Long) {
        if (id == TaskList.INBOX_ID) return
        moveListToTrash(id, at)
        deleteSectionsOf(id)
        deleteListRow(id)
    }

    // Sections, and your own order

    @Query("SELECT * FROM sections ORDER BY position, createdAt")
    fun observeSections(): Flow<List<Section>>

    /** Every section now, for home-screen widgets. Blocks: call it off the main thread. */
    @Query("SELECT * FROM sections ORDER BY position, createdAt")
    fun sectionsNow(): List<Section>

    @Upsert
    suspend fun upsertSections(sections: List<Section>)

    @Query("UPDATE sections SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun renameSection(id: String, name: String, now: Long)

    /** Folding a section is how you look at it, not a change to it, so it doesn't count as one. */
    @Query("UPDATE sections SET collapsed = :collapsed WHERE id = :id")
    suspend fun setCollapsed(id: String, collapsed: Boolean)

    @Query("UPDATE tasks SET sectionId = NULL WHERE sectionId = :id")
    suspend fun emptySection(id: String)

    @Query("DELETE FROM sections WHERE id = :id")
    suspend fun deleteSectionRow(id: String)

    @Query("DELETE FROM sections WHERE listId = :listId")
    suspend fun deleteSectionsOf(listId: String)

    /** Deletes a heading. Its tasks stay in the list, under no section. */
    @Transaction
    suspend fun deleteSection(id: String) {
        emptySection(id)
        deleteSectionRow(id)
    }

    /** Puts a task under [sectionId] of its list, or under none, as the last one. */
    @Query("UPDATE tasks SET sectionId = :sectionId, position = :now, updatedAt = :now WHERE id = :id")
    suspend fun setSection(id: String, sectionId: String?, now: Long)

    @Query("UPDATE tasks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Double)

    @Query("UPDATE tasks SET sectionId = :sectionId, updatedAt = :now WHERE id = :id")
    suspend fun setSectionOnly(id: String, sectionId: String?, now: Long)

    /** A task was dragged: under [sectionId] now, with [positions] as [app.plainwright.task.model.TaskOrder.place] gave. */
    @Transaction
    suspend fun arrange(id: String, sectionId: String?, positions: Map<String, Double>, now: Long) {
        setSectionOnly(id, sectionId, now)
        positions.forEach { (task, position) -> setPosition(task, position) }
    }
}
