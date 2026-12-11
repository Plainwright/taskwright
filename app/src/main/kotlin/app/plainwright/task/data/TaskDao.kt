package app.plainwright.task.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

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

    @Upsert
    suspend fun upsert(task: Task)

    @Query("UPDATE tasks SET completedAt = :at, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setCompleted(ids: List<String>, at: Long?, now: Long)

    @Query("UPDATE tasks SET due = :due, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setDue(ids: List<String>, due: Long?, now: Long)

    @Query("UPDATE tasks SET priority = :priority, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPriority(ids: List<String>, priority: Int, now: Long)

    @Query("UPDATE tasks SET listId = :listId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setList(ids: List<String>, listId: String, now: Long)

    @Query("UPDATE tasks SET deletedAt = :at WHERE id IN (:ids)")
    suspend fun moveToTrash(ids: List<String>, at: Long)

    @Query("UPDATE tasks SET deletedAt = :at WHERE listId = :listId AND deletedAt IS NULL")
    suspend fun moveListToTrash(listId: String, at: Long)

    /** Brings tasks back. A task whose list was deleted meanwhile goes back to the Inbox. */
    @Query(
        "UPDATE tasks SET deletedAt = NULL, " +
            "listId = CASE WHEN listId IN (SELECT id FROM lists) THEN listId ELSE '" + TaskList.INBOX_ID + "' END " +
            "WHERE id IN (:ids)",
    )
    suspend fun restore(ids: List<String>)

    @Query("DELETE FROM tasks WHERE id IN (:ids) AND deletedAt IS NOT NULL")
    suspend fun deleteForever(ids: List<String>)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun deleteTrashedBefore(before: Long)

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
        deleteListRow(id)
    }
}
