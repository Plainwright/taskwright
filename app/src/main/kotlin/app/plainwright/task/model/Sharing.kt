package app.plainwright.task.model

/** Text shared into TaskWright from another app, split into a task's title and description. */
data class SharedText(val title: String, val notes: String)

/**
 * Plain text in and out of TaskWright. Sharing never goes through the internet: it hands text to the app the person
 * picks in Android's share sheet, or takes text another app hands over.
 */
object Sharing {
    /** Titles longer than this are cut, with the whole text kept in the description. */
    const val MAX_TITLE = 200

    /**
     * What another app shared: a subject becomes the title and the text the description. Without a subject, the first
     * line is the title and the rest the description. Very long first lines are cut short, and kept whole below.
     */
    fun fromShared(subject: String?, text: String?): SharedText {
        val s = subject.orEmpty().trim()
        val t = text.orEmpty().trim()
        if (s.isNotEmpty()) {
            return SharedText(oneLine(s), if (t == s) "" else t)
        }
        if (t.isEmpty()) return SharedText("", "")
        val firstLine = t.substringBefore('\n').trim()
        val rest = t.substringAfter('\n', "").trim()
        return if (firstLine.length > MAX_TITLE) {
            SharedText(firstLine.take(MAX_TITLE - 1).trimEnd() + "…", t)
        } else {
            SharedText(firstLine, rest)
        }
    }

    /**
     * One task as plain text: the title, a line with its date, priority and list when it has them, the description,
     * and the sub-tasks as a checklist.
     */
    fun task(title: String, details: List<String>, notes: String, subtasks: List<Subtask>, done: Boolean = false): String =
        buildString {
            append(if (done) "[x] " else "").append(title)
            val line = details.filter { it.isNotBlank() }
            if (line.isNotEmpty()) append('\n').append(line.joinToString(" · "))
            if (notes.isNotBlank()) append("\n\n").append(notes.trim())
            val items = subtasks.filter { it.text.isNotBlank() }
            if (items.isNotEmpty()) {
                append("\n")
                items.forEach { append('\n').append(checkbox(it.done)).append(it.text.trim()) }
            }
        }

    /** A page of tasks as a plain-text checklist: a heading, then groups (each with an optional heading) of tasks. */
    fun page(title: String, groups: List<Pair<String?, List<String>>>, emptyText: String): String = buildString {
        append(title)
        val shown = groups.filter { it.second.isNotEmpty() }
        if (shown.isEmpty()) {
            append("\n\n").append(emptyText)
            return@buildString
        }
        shown.forEach { (heading, lines) ->
            append('\n')
            if (heading != null) append('\n').append(heading)
            lines.forEach { append('\n').append(checkbox(false)).append(it) }
        }
    }

    /** One task in a shared page: its name, and its date after a dash when the heading doesn't already say it. */
    fun line(title: String, date: String?): String = if (date.isNullOrBlank()) title else "$title — $date"

    private fun checkbox(done: Boolean) = if (done) "[x] " else "[ ] "

    private fun oneLine(s: String) = s.replace(Regex("\\s*\\n\\s*"), " ").let {
        if (it.length > MAX_TITLE) it.take(MAX_TITLE - 1).trimEnd() + "…" else it
    }
}
