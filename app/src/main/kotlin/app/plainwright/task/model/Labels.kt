package app.plainwright.task.model

import app.plainwright.task.data.Task

/**
 * Labels: words you put on tasks to find them across lists, such as "errand" or "waiting". There is no list of labels to look
 * after: a label exists while a task has it. A task keeps them as text, one per line.
 */
object Labels {
    const val MAX_NAME = 40

    fun parse(text: String): List<String> = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun format(labels: List<String>): String = labels.map(::clean).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString("\n")

    /** What you typed as a label's name: without the @, and with dashes for spaces, so it can be typed in a title too. */
    fun clean(name: String): String = name.trim().trimStart('@').replace(Regex("\\s+"), "-").take(MAX_NAME)

    /** The labels in use on [tasks], by name, each with how many open tasks have it. Case doesn't make a label another one. */
    fun inUse(tasks: List<Task>): List<Pair<String, Int>> = tasks.asSequence()
        .flatMap { task -> parse(task.labels).map { it to task } }
        .groupBy { it.first.lowercase() }
        .map { (_, uses) -> uses.first().first to uses.count { !it.second.isCompleted } }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.first })

    fun has(task: Task, label: String): Boolean = parse(task.labels).any { it.equals(label, ignoreCase = true) }

    /** [labels] with [new] added, spelled as a label already in use in [known] if it is one. */
    fun add(labels: List<String>, new: List<String>, known: List<String>): List<String> = parse(
        format(labels + new.map { name -> clean(name).let { c -> known.firstOrNull { it.equals(c, ignoreCase = true) } ?: c } }),
    )

    /** [task]'s labels with [from] called [to], or taken off when that is null. */
    fun renamed(task: Task, from: String, to: String?): String =
        format(parse(task.labels).mapNotNull { if (it.equals(from, ignoreCase = true)) to else it })
}

/** The tasks with [label], from every list: open ones by date, then the completed ones, most recently done first. */
fun labelView(tasks: List<Task>, label: String): ListView {
    val with = tasks.filter { Labels.has(it, label) }
    return ListView(
        groups = listOf(SectionGroup(null, sortTasks(with.filter { !it.isCompleted }, TaskSort.DUE))),
        completed = with.filter { it.isCompleted }.sortedByDescending { it.completedAt },
    )
}
