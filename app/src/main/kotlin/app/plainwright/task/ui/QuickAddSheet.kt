package app.plainwright.task.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Labels
import app.plainwright.task.model.Repeat
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.TitleParser
import app.plainwright.task.model.TitlePart
import java.time.LocalDate

@Composable
fun clearFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
)

/**
 * Quick add, laid out the way people know it: the title (with an example as the hint) and a description, then one
 * row of chips, the list first, then Date and Priority, with send at its end.
 * With [keepOpen] the sheet stays open for the next task, keeping the chosen date (with its time, reminder and
 * repeat), priority and list; swipe it down
 * when done. [initialTitle] and [initialNotes] fill it in, for text shared from another app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    today: LocalDate,
    lists: List<TaskList>,
    /** Labels in use on any task, so a typed one is spelled the same. */
    knownLabels: List<String>,
    initialDue: Long?,
    initialListId: String,
    onAdd: (title: String, notes: String, schedule: Schedule, priority: Int, listId: String, labels: List<String>) -> Unit,
    onDismiss: () -> Unit,
    initialTitle: String = "",
    initialNotes: String = "",
    initialLabels: List<String> = emptyList(),
    keepOpen: Boolean = true,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var notes by rememberSaveable { mutableStateOf(initialNotes) }
    var due by rememberSaveable { mutableStateOf(initialDue) }
    var time by rememberSaveable { mutableStateOf<Int?>(null) }
    var reminder by rememberSaveable { mutableStateOf<Int?>(null) }
    var repeat by rememberSaveable { mutableStateOf<String?>(null) }
    var alsoRemind by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val chosen = Schedule(due, time, reminder, Repeat.parse(repeat), alsoRemind)
    var chosenPriority by rememberSaveable { mutableStateOf(0) }
    var chosenList by rememberSaveable { mutableStateOf(initialListId) }

    // What the title says as you type it, such as "tomorrow 5pm", goes before what was picked with the buttons.
    val minute = LocalMinute.current
    val names = lists.filter { it.name.isNotBlank() }.associate { it.name.trim().lowercase() to it.id }
    /** Words to leave alone: you said they are part of the title, or picked something else since. Shared text is all title. */
    var ignored by rememberSaveable {
        val now = today.atTime(minute / 60, minute % 60)
        mutableStateOf(TitleParser.parse(initialTitle, now).spans.map { initialTitle.substring(it).lowercase() })
    }
    val parts = remember(title, today, minute, names, ignored) {
        TitleParser.parse(title, today.atTime(minute / 60, minute % 60), names, ignored.toSet())
    }
    fun ignore(kind: TitlePart?) {
        ignored = ignored + parts.found.filter { kind == null || it.second == kind }.map { title.substring(it.first).lowercase() }
    }
    val schedule = parts.schedule(chosen, today)
    val priority = parts.priority ?: chosenPriority
    val listId = parts.listId ?: chosenList
    val ask = LocalReminderAsk.current
    var dateSheet by rememberSaveable { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun send() {
        if (title.isBlank()) return
        // A time in the title sets a reminder, so ask for what reminders need, as the date sheet does.
        if (schedule.reminder != null && chosen.reminder == null) ask.reminderSet()
        onAdd(parts.title, notes, schedule, priority, listId, Labels.add(initialLabels, parts.labels, knownLabels))
        if (!keepOpen) return
        title = ""
        ignored = emptyList()
        notes = ""
        runCatching { focus.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(top = 8.dp, bottom = 8.dp)) {
            TextField(
                value = title,
                onValueChange = { title = it.replace('\n', ' ') },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.quick_add_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                visualTransformation = marked(parts.spans, MaterialTheme.colorScheme.primary),
                colors = clearFieldColors(),
            )
            if (parts.found.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.title_read_as, parts.title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = { ignore(null) }) { Text(stringResource(R.string.keep_as_text)) }
                }
            }
            TextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.notes_hint)) },
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = clearFieldColors(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        val list = lists.firstOrNull { it.id == listId }
                        AssistChip(
                            onClick = { listMenu = true },
                            label = {
                                // A long list name shortens with "…" so the other chips stay in reach.
                                Text(listName(list), modifier = Modifier.widthIn(max = 140.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = {
                                if (list == null || list.isInbox) {
                                    Icon(Icons.Outlined.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                                } else {
                                    ListMark(list)
                                }
                            },
                        )
                        DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                            ListMenuItems(lists = lists, current = listId, onPick = { ignore(TitlePart.LIST); chosenList = it; listMenu = false })
                        }
                    }
                    val d = schedule.due
                    val dateColor = d?.let { scheduleColor(it, schedule.time, today) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                    AssistChip(
                        onClick = { dateSheet = true },
                        label = { Text(d?.let { whenText(it, schedule.time, today) } ?: stringResource(R.string.date)) },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = dateColor) },
                        trailingIcon = if (schedule.repeat != null) {
                            { Icon(Icons.Outlined.Repeat, contentDescription = stringResource(R.string.repeats), tint = dateColor, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                        colors = AssistChipDefaults.assistChipColors(labelColor = dateColor),
                    )
                    Box {
                        AssistChip(
                            onClick = { priorityMenu = true },
                            label = { Text(if (priority == 0) stringResource(R.string.priority) else priorityShort(priority)) },
                            leadingIcon = {
                                Icon(
                                    if (priority == 0) Icons.Outlined.Flag else Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = priorityColor(priority),
                                )
                            },
                        )
                        DropdownMenu(expanded = priorityMenu, onDismissRequest = { priorityMenu = false }) {
                            PriorityMenuItems(current = priority, onPick = { ignore(TitlePart.PRIORITY); chosenPriority = it; priorityMenu = false })
                        }
                    }
                }
                FilledIconButton(
                    onClick = { send() },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(start = 8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.add_task))
                }
            }
        }
    }
    if (dateSheet) {
        DateSheet(
            today = today,
            current = schedule,
            onChange = { s, close ->
                // Picked by hand now, so the words in the title no longer count.
                ignore(TitlePart.DATE)
                due = s.due
                time = s.time
                reminder = s.reminder
                alsoRemind = s.alsoRemind
                repeat = s.repeat?.encode()
                if (close) dateSheet = false
            },
            onDismiss = { dateSheet = false },
        )
    }
}

/** Colours the parts of the title that were read as a date, a priority, a list or a label. */
private fun marked(spans: List<IntRange>, color: Color): VisualTransformation =
    if (spans.isEmpty()) {
        VisualTransformation.None
    } else {
        VisualTransformation { text ->
            val style = SpanStyle(color = color, background = color.copy(alpha = 0.14f))
            TransformedText(
                AnnotatedString(text.text, spans.filter { it.last < text.length }.map { AnnotatedString.Range(style, it.first, it.last + 1) }),
                OffsetMapping.Identity,
            )
        }
    }
