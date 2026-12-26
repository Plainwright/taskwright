package app.plainwright.task.model

import app.plainwright.task.data.Section
import app.plainwright.task.data.Task

/**
 * Where a task sits in your own order. One never moved counts by the time it was added, so new tasks come last, as they
 * always have, until they are dragged.
 */
val Task.place: Double get() = position ?: createdAt.toDouble()

/** Where a dragged task was let go: under which section, or none (null), and in which place among its open tasks. */
data class Drop(val sectionId: String?, val index: Int)

/** Your own order: the rows a list shows, and what dragging one of them changes. Apart from the screen, to be tested. */
object TaskOrder {
    private const val HEAD = "section:"

    /** The key of a section's heading among the rows; a task's key is its id. */
    fun headKey(sectionId: String) = HEAD + sectionId

    fun sectionOf(key: String): String? = if (key.startsWith(HEAD)) key.removePrefix(HEAD) else null

    /** Every row in order: the tasks in no section, then each section's heading with its tasks, unless it is folded. */
    fun rows(groups: List<SectionGroup>): List<String> = groups.flatMap { (section, tasks) ->
        val ids = tasks.map { it.id }
        if (section == null) ids else listOf(headKey(section.id)) + if (section.collapsed) emptyList() else ids
    }

    /**
     * Where [id] is among [rows], after it was dragged there. Let go right under a folded section's heading, it becomes
     * that section's first task.
     */
    fun drop(rows: List<String>, id: String): Drop {
        val at = rows.indexOf(id)
        val head = (at - 1 downTo 0).firstOrNull { sectionOf(rows[it]) != null }
        return Drop(head?.let { sectionOf(rows[it]) }, at - (head?.plus(1) ?: 0))
    }

    /**
     * The place among [ids] a card held at [y] would take, for a board's column: before the first task on screen whose
     * middle is below it. [visible] are the column's tasks on screen, top to bottom, with their middles; the card held
     * is in neither.
     */
    fun placeAt(ids: List<String>, visible: List<Pair<String, Float>>, y: Float): Int {
        val next = visible.firstOrNull { (id, middle) -> middle > y && id in ids }
        if (next != null) return ids.indexOf(next.first)
        return visible.lastOrNull { it.first in ids }?.let { ids.indexOf(it.first) + 1 } ?: ids.size
    }

    /** [rows] with [id] one row up or down, for people who don't drag. Null when it is at that end already. */
    fun shifted(rows: List<String>, id: String, down: Boolean): List<String>? {
        val from = rows.indexOf(id)
        val to = if (down) from + 1 else from - 1
        if (from < 0 || to !in rows.indices) return null
        return rows.toMutableList().apply { add(to, removeAt(from)) }
    }

    /**
     * The places to store so that [moved] comes at [index] among [others], which are in order. Usually just its own,
     * between its neighbours; when there is no room left between them, everyone's, spread out again. All of them stay
     * before [now], so a task added later still comes last.
     */
    fun place(others: List<Task>, index: Int, moved: Task, now: Long): Map<String, Double> {
        val before = others.getOrNull(index - 1)?.place
        val after = others.getOrNull(index)?.place
        val own = when {
            before == null && after == null -> moved.place
            before == null -> after!! - STEP
            after == null -> before + 1
            else -> before + (after - before) / 2
        }
        if ((before == null || own > before) && (after == null || own < after) && own < now + 1.0) return mapOf(moved.id to own)
        val all = others.toMutableList().apply { add(index.coerceIn(0, size), moved) }
        return all.mapIndexed { i, task -> task.id to now - (all.size - i) * STEP }.toMap()
    }

    private const val STEP = 1000.0
}

/** One heading in a list with its open tasks, or, with no [section], the tasks under none. */
data class SectionGroup(val section: Section?, val tasks: List<Task>)
