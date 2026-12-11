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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.dueLabel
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
 * Quick add, laid out the way people know it: the title (with an example as the hint) and a description,
 * then Date and Priority, and below them the list on the left and send on the right.
 * The sheet stays open for the next task, keeping the chosen date, priority and list; swipe it down when done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    today: LocalDate,
    lists: List<TaskList>,
    initialDue: Long?,
    initialListId: String,
    onAdd: (title: String, notes: String, due: Long?, priority: Int, listId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf(initialDue) }
    var priority by rememberSaveable { mutableStateOf(0) }
    var listId by rememberSaveable { mutableStateOf(initialListId) }
    var dateSheet by rememberSaveable { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun send() {
        if (title.isBlank()) return
        onAdd(title, notes, due, priority, listId)
        title = ""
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
                colors = clearFieldColors(),
            )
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val d = due
                val dateColor = d?.let { dueColor(it, today) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                AssistChip(
                    onClick = { dateSheet = true },
                    label = { Text(d?.let { dueText(dueLabel(LocalDate.ofEpochDay(it), today)) } ?: stringResource(R.string.date)) },
                    leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = dateColor) },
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
                        PriorityMenuItems(current = priority, onPick = { priority = it; priorityMenu = false })
                    }
                }
            }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    val list = lists.firstOrNull { it.id == listId }
                    TextButton(onClick = { listMenu = true }) {
                        if (list == null || list.isInbox) {
                            Icon(Icons.Outlined.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                        } else {
                            ListMark(list)
                        }
                        // A long list name shortens with "…" so the arrow stays in view.
                        Text(
                            listName(list),
                            modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                        ListMenuItems(lists = lists, current = listId, onPick = { listId = it; listMenu = false })
                    }
                }
                FilledIconButton(onClick = { send() }, enabled = title.isNotBlank(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.add_task))
                }
            }
        }
    }
    if (dateSheet) {
        DateSheet(today = today, current = due, onPick = { due = it; dateSheet = false }, onDismiss = { dateSheet = false })
    }
}
