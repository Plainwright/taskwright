package app.plainwright.task.model

import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import java.util.zip.ZipInputStream

/** What a Todoist file holds, ready to add: [boards] are the lists it showed as a board, [unreadDates] the dates left as words. */
data class TodoistImport(
    val lists: List<TaskList>,
    val sections: List<Section>,
    val tasks: List<Task>,
    val boards: Set<String> = emptySet(),
    val unreadDates: Int = 0,
)

/**
 * Reads the files Todoist itself makes: a project exported as CSV, or a backup, which is a zip with one CSV for each project.
 * A project becomes a list, and its sections, descriptions, priorities, labels, dates and repeats come along; tasks under a
 * task become its sub-tasks, and comments go below the description. Todoist leaves completed tasks out of these files.
 *
 * Nothing is dropped quietly: a date that isn't understood, such as one in another language, stays as words in the description.
 */
object Todoist {
    /** Everything unpacked from one file may be this big; a backup of a very full Todoist is a few megabytes. */
    private const val MAX_BYTES = 32L * 1024 * 1024
    private const val MAX_NAME = 80

    /** Reads [bytes], a file called [fileName]. Null when it isn't a file from Todoist. */
    fun read(bytes: ByteArray, fileName: String, now: LocalDateTime, nowMillis: Long, inboxName: String = "Inbox"): TodoistImport? {
        val isZip = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val files = if (isZip) unzip(bytes) else listOf(fileName to bytes)
        val projects = files.mapNotNull { (name, data) -> project(projectName(name), data.toString(Charsets.UTF_8), now, nowMillis, inboxName) }
        if (projects.isEmpty()) return null
        return TodoistImport(
            projects.flatMap { it.lists }.distinctBy { it.id },
            projects.flatMap { it.sections }.distinctBy { it.id },
            projects.flatMap { it.tasks }.distinctBy { it.id },
            projects.flatMap { it.boards }.toSet(),
            projects.sumOf { it.unreadDates },
        )
    }

    private fun unzip(bytes: ByteArray): List<Pair<String, ByteArray>> {
        val files = mutableListOf<Pair<String, ByteArray>>()
        var left = MAX_BYTES
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory || !entry.name.endsWith(".csv", ignoreCase = true)) continue
                val data = zip.readUpTo(left)
                left -= data.size
                files += entry.name to data
            }
        }
        return files
    }

    /** The rest of this stream; more than [limit] bytes is not a Todoist backup but something made to fill the memory. */
    private fun InputStream.readUpTo(limit: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            require(out.size() <= limit) { "Too big" }
        }
    }

    /** "Home [220474322].csv" is the project Home. */
    fun projectName(fileName: String): String = fileName.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("\\.csv$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*\\[[A-Za-z0-9]+]\\s*(\\(\\d+\\))?$"), "")
        .trim().take(MAX_NAME).ifEmpty { "Todoist" }

    /** A task being read, while the rows after it still add sub-tasks and comments. */
    private class Draft(val task: Task) {
        val subtasks = mutableListOf<Subtask>()
        val notes = mutableListOf<String>()
    }

    private fun project(name: String, csv: String, now: LocalDateTime, nowMillis: Long, inboxName: String): TodoistImport? {
        val rows = csv(csv)
        val head = rows.firstOrNull()?.map { it.trim().uppercase() } ?: return null
        if ("TYPE" !in head || "CONTENT" !in head) return null
        fun List<String>.of(column: String) = getOrNull(head.indexOf(column)).orEmpty().trim()

        // The same project always gets the same ids, so importing a file again adds nothing twice.
        val seen = mutableMapOf<String, Int>()
        fun id(kind: String, text: String): String {
            val key = "todoist\n$name\n$kind\n$text"
            val nth = seen.merge(key, 1, Int::plus)
            return UUID.nameUUIDFromBytes("$key\n$nth".toByteArray()).toString()
        }
        val isInbox = name.equals("Inbox", ignoreCase = true) || name.equals(inboxName, ignoreCase = true)
        val list = if (isInbox) null else TaskList(id("list", ""), name, createdAt = nowMillis, updatedAt = nowMillis)
        val listId = list?.id ?: TaskList.INBOX_ID

        val sections = mutableListOf<Section>()
        val drafts = mutableListOf<Draft>()
        var board = false
        var unread = 0
        for (row in rows.drop(1)) {
            val content = row.of("CONTENT")
            when (row.of("TYPE").lowercase()) {
                "meta" -> if (row.any { it.trim() == "view_style=board" }) board = true
                "section" -> if (content.isNotEmpty()) {
                    sections += Section(
                        id("section", content), listId, content.replace('\n', ' ').take(MAX_NAME), sections.size + 1.0,
                        row.of("IS_COLLAPSED").equals("true", ignoreCase = true), nowMillis, nowMillis,
                    )
                }
                "note" -> drafts.lastOrNull()?.let { if (content.isNotEmpty()) it.notes += attachment(content) }
                "task" -> {
                    val (title, labels) = labels(content)
                    if (title.isEmpty()) continue
                    val date = row.of("DATE")
                    val parent = drafts.lastOrNull()
                    if ((row.of("INDENT").toIntOrNull() ?: 1) > 1 && parent != null) {
                        // A sub-task here is one line, so what Todoist kept with it goes in that line or the task's description.
                        val more = labels.map { "@$it" } + listOf(date).filter { it.isNotEmpty() }.map { "($it)" }
                        parent.subtasks += Subtask((listOf(title) + more).joinToString(" "))
                        row.of("DESCRIPTION").takeIf { it.isNotEmpty() }?.let { parent.notes += "$title: $it" }
                        continue
                    }
                    val schedule = if (date.isEmpty()) Schedule() else schedule(date, now)
                    val at = nowMillis + drafts.size
                    val draft = Draft(
                        Task(
                            id = id("task", content), listId = listId, title = title, sectionId = sections.lastOrNull()?.id,
                            // Todoist's file counts from 1, the most important, to 4.
                            priority = 4 - (row.of("PRIORITY").toIntOrNull()?.coerceIn(1, 4) ?: 4),
                            labels = Labels.format(labels), createdAt = at, updatedAt = at,
                        ).withSchedule(schedule ?: Schedule()),
                    )
                    row.of("DESCRIPTION").takeIf { it.isNotEmpty() }?.let { draft.notes += it }
                    if (schedule == null) {
                        unread++
                        draft.notes += "Todoist: $date"
                    }
                    row.of("DEADLINE").takeIf { it.isNotEmpty() }?.let { draft.notes += "Deadline: $it" }
                    drafts += draft
                }
            }
        }
        return TodoistImport(
            lists = listOfNotNull(list),
            sections = sections,
            tasks = drafts.map { it.task.copy(notes = it.notes.joinToString("\n\n"), subtasks = Subtasks.format(it.subtasks)) },
            boards = if (board) setOf(listId) else emptySet(),
            unreadDates = unread,
        )
    }

    private val label = Regex("""(?<!\S)@([^\s@]+)""")

    /** A task's name without its "@label"s, and those. */
    private fun labels(content: String): Pair<String, List<String>> {
        val found = label.findAll(content).map { it.groupValues[1] }.toList()
        val rest = label.replace(content, " ").replace(Regex("\\s+"), " ").trim()
        // A task named nothing but "@home" keeps its name.
        return if (rest.isEmpty()) content.trim() to emptyList() else rest to found
    }

    /** A comment with a file has its details in it as code; keep the file's name and address. */
    private fun attachment(note: String): String = Regex("""\[\[file\s*(\{.*?\})]]""", RegexOption.DOT_MATCHES_ALL).replace(note) { m ->
        fun field(name: String) = Regex("\"$name\"\\s*:\\s*\"([^\"]*)\"").find(m.groupValues[1])?.groupValues?.get(1)?.replace("\\/", "/")
        listOfNotNull(field("file_name"), field("file_url")).joinToString(" ").ifEmpty { m.value }
    }.trim()

    private val monthly = Regex("""every (\d{1,2})(?:st|nd|rd|th)?(?= at |$|\s\d{1,2}(?::\d\d)?\s?(?:am|pm)?$)""")
    private val yearly = Regex("""every (\d{1,2}(?:st|nd|rd|th)? [a-z]{3,9}|[a-z]{3,9} \d{1,2}(?:st|nd|rd|th)?)(?= at |$|\s\d{1,2}(?::\d\d)?\s?(?:am|pm)?$)""")

    /** A date as Todoist writes it, such as "15 Dec", "every mon at 9am" or "every 3 days". Null when it isn't fully understood. */
    fun schedule(text: String, now: LocalDateTime): Schedule? {
        val today = now.toLocalDate()
        val t = text.lowercase().replace(Regex("\\s+"), " ").trim()
            .replace("every!", "every").replace(Regex("^ev "), "every ")
            .replace(Regex("^daily"), "every day").replace(Regex("^weekly"), "every week")
            .replace(Regex("^monthly"), "every month").replace(Regex("^yearly"), "every year")
        read(t, now)?.let { return it.schedule(Schedule(), today) }
        monthly.find(t)?.takeIf { it.range.first == 0 }?.let { m ->
            val day = m.groupValues[1].toInt()
            val rest = read("on the ${day}th" + t.substring(m.range.last + 1), now) ?: return null
            return repeating(rest, RepeatUnit.MONTH, today)
        }
        yearly.find(t)?.takeIf { it.range.first == 0 }?.let { m ->
            val rest = read(m.groupValues[1] + t.substring(m.range.last + 1), now) ?: return null
            return repeating(rest, RepeatUnit.YEAR, today)
        }
        return null
    }

    private fun repeating(parts: TitleParts, unit: RepeatUnit, today: LocalDate): Schedule? {
        val start = parts.date ?: return null
        return parts.schedule(Schedule(), today).withRepeat(Repeat.starting(unit, 1, start), today)
    }

    /** [text] read the way a typed title is, when every word of it says when. */
    private fun read(text: String, now: LocalDateTime): TitleParts? =
        TitleParser.parse("$MARK $text", now).takeIf { it.hasDate && it.title == MARK && it.priority == null && it.labels.isEmpty() }

    /** Stands for the task's name; a word no date has in it. */
    private const val MARK = "x"

    /** The rows of a CSV file, with quotes, and with ; for , as some countries' Excel saves it. */
    fun csv(text: String): List<List<String>> {
        val s = text.removePrefix("\uFEFF")
        val first = s.substringBefore('\n')
        val comma = if (first.count { it == ';' } > first.count { it == ',' }) ';' else ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() {
            row += cell.toString()
            cell.clear()
        }
        fun endRow() {
            endCell()
            if (row.any { it.isNotBlank() }) rows += row
            row = mutableListOf()
        }
        while (i < s.length) {
            val c = s[i]
            when {
                quoted && c == '"' && s.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> quoted = false
                quoted -> if (c != '\r') cell.append(c)
                c == '"' && cell.isEmpty() -> quoted = true
                c == comma -> endCell()
                c == '\n' -> endRow()
                c != '\r' -> cell.append(c)
            }
            i++
        }
        endRow()
        return rows
    }
}
