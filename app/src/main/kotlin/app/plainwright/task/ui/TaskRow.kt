package app.plainwright.task.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Subtasks
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.isCompleted
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * One task on its card. Swipe right to complete it, swipe left to pick a new date, long-press for the other actions.
 * Under the title: the start of the description in grey, then the date in its colour, sub-task progress, and on the
 * right the list it belongs to, when [showList] (Today, Upcoming, search).
 */
@Composable
fun TaskRow(
    task: Task,
    today: LocalDate,
    list: TaskList?,
    showList: Boolean,
    showDue: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A swipe has to cover 40% of the card, so a sideways nudge while scrolling doesn't complete or move a task.
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { distance -> distance * 0.4f })
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = !task.isCompleted,
        onDismiss = { direction ->
            when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> onToggle()
                SwipeToDismissBoxValue.EndToStart -> onSchedule()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { state.reset() }
        },
        backgroundContent = {
            val (color, icon, alignment) = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> Triple(Color(0xFF16A34A), Icons.Filled.Check, Alignment.CenterStart)
                SwipeToDismissBoxValue.EndToStart -> Triple(Color(0xFF8B5CF6), Icons.Outlined.CalendarMonth, Alignment.CenterEnd)
                SwipeToDismissBoxValue.Settled -> Triple(Color.Transparent, null, Alignment.Center)
            }
            Box(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium).background(color).padding(horizontal = 24.dp),
                contentAlignment = alignment,
            ) {
                if (icon != null) Icon(icon, contentDescription = null, tint = Color.White)
            }
        },
    ) {
        RowContent(task, today, list, showList, showDue, onToggle, onOpen, onLongPress)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowContent(
    task: Task,
    today: LocalDate,
    list: TaskList?,
    showList: Boolean,
    showDue: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
) {
    val done = task.isCompleted
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress, onLongClickLabel = stringResource(R.string.task_actions))
            .padding(end = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val title = task.title.ifBlank { stringResource(R.string.untitled_task) }
        Box(Modifier.padding(top = 2.dp)) { TickCircle(done = done, priority = task.priority, onClick = onToggle, name = title) }
        Column(Modifier.weight(1f).padding(top = 12.dp, bottom = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (done) muted else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            // The description's first words, on one line, so you can tell similar tasks apart without opening them.
            val preview = task.notes.trim().replace(lineBreaks, " ")
            if (preview.isNotEmpty()) {
                Text(
                    text = preview,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val (doneSubs, allSubs) = Subtasks.progress(task.subtasks)
            val due = task.due
            val showDueHere = showDue && due != null
            val hasMeta = showDueHere || allSubs > 0
            if (hasMeta || showList) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showDueHere) {
                            val c = if (done) muted else dueColor(due, today)
                            Meta(Icons.Outlined.CalendarMonth, dueText(dueLabel(LocalDate.ofEpochDay(due), today)), c)
                        }
                        if (allSubs > 0) Meta(Icons.Outlined.Checklist, "$doneSubs/$allSubs", muted)
                    }
                    if (showList) ListTag(list, Modifier.widthIn(max = 160.dp))
                }
            }
        }
    }
}

private val lineBreaks = Regex("\\s*\\n\\s*")

/** The list a task belongs to, as on the right of a card: its name and a # in the list's colour. */
@Composable
fun ListTag(list: TaskList?, modifier: Modifier = Modifier) {
    Row(modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            listName(list),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        ListMark(list, Modifier.padding(start = 4.dp))
    }
}

/** A # in the list's colour, or the Inbox's own mark. */
@Composable
fun ListMark(list: TaskList?, modifier: Modifier = Modifier, big: Boolean = false) {
    Text(
        "#",
        modifier = modifier,
        style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (list == null || list.isInbox) MaterialTheme.colorScheme.primary else ListColors.of(list.color),
    )
}

@Composable
private fun Meta(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, modifier = Modifier.padding(start = 3.dp), style = MaterialTheme.typography.labelMedium, color = color)
    }
}
