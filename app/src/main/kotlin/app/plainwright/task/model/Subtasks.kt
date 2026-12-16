package app.plainwright.task.model

data class Subtask(val text: String, val done: Boolean = false)

/**
 * Sub-tasks are stored as plain text, one per line: `[ ] Buy paint` or `[x] Tape the edges`.
 * Plain text survives every future change of storage or export format.
 */
object Subtasks {
    private const val OPEN = "[ ] "
    private const val DONE = "[x] "

    fun parse(text: String): List<Subtask> {
        if (text.isEmpty()) return emptyList()
        return text.split('\n').map { line ->
            when {
                line.startsWith(DONE) || line.startsWith("[X] ") -> Subtask(line.substring(DONE.length), true)
                line.startsWith(OPEN) -> Subtask(line.substring(OPEN.length), false)
                else -> Subtask(line, false)
            }
        }
    }

    /** Stores [items], leaving out empty ones. */
    fun format(items: List<Subtask>): String =
        items.filter { it.text.isNotBlank() }
            .joinToString("\n") { (if (it.done) DONE else OPEN) + it.text.replace('\n', ' ') }

    /** The same sub-tasks, none of them ticked: a repeating task starts afresh each time. */
    fun untickAll(text: String): String = if (text.isEmpty()) text else format(parse(text).map { it.copy(done = false) })

    /** How many sub-tasks are done, out of how many. */
    fun progress(text: String): Pair<Int, Int> {
        val items = parse(text)
        return items.count { it.done } to items.size
    }
}
