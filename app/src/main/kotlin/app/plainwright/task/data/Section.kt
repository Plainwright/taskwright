package app.plainwright.task.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A heading inside a list, with the tasks under it ([Task.sectionId]). Arrived in 0.3.0 (database version 4). */
@Entity(tableName = "sections", indices = [Index("listId")])
data class Section(
    @PrimaryKey val id: String,
    val listId: String,
    val name: String,
    /** Sections show smallest first. */
    val position: Double,
    /** Folded up: only the heading and the number of tasks show. */
    @ColumnInfo(defaultValue = "0")
    val collapsed: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)
