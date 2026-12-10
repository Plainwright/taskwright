package app.plainwright.task.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.DueState
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.dueState
import java.time.LocalDate

/**
 * Quick add: type a title, tap date, priority or list, then send. The sheet stays open for the next task,
 * keeping the chosen date, priority and list; swipe it down when done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    today: LocalDate,
    lists: List<TaskList>,
    initialDue: Long?,
    initialListId: String,
    onAdd: (title: String, due: Long?, priority: Int, listId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf(initialDue) }
    var priority by rememberSaveable { mutableStateOf(0) }
    var listId by rememberSaveable { mutableStateOf(initialListId) }
    var dateMenu by remember { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun send() {
        if (title.isBlank()) return
        onAdd(title, due, priority, listId)
        title = ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(top = 12.dp, bottom = 12.dp)) {
            TextField(
                value = title,
                onValueChange = { title = it.replace('\n', ' ') },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.quick_add_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { send() }),
                textStyle = MaterialTheme.typography.titleMedium,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box {
                        val d = due
                        val dateColor = when {
                            d == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            dueState(d, today) == DueState.OVERDUE -> OverdueRed
                            else -> MaterialTheme.colorScheme.primary
                        }
                        AssistChip(
                            onClick = { dateMenu = true },
                            label = { Text(d?.let { dueText(dueLabel(LocalDate.ofEpochDay(it), today)) } ?: stringResource(R.string.date)) },
                            leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = dateColor) },
                            colors = AssistChipDefaults.assistChipColors(labelColor = dateColor),
                        )
                        DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }) {
                            DateMenuItems(
                                today = today,
                                current = due,
                                onPick = { due = it; dateMenu = false },
                                onCalendar = { dateMenu = false; calendar = true },
                            )
                        }
                    }
                    Box {
                        AssistChip(
                            onClick = { priorityMenu = true },
                            label = { Text(stringResource(if (priority == 0) R.string.priority else priorityName(priority))) },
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
                    Box {
                        val list = lists.firstOrNull { it.id == listId }
                        AssistChip(
                            onClick = { listMenu = true },
                            label = { Text(listName(list)) },
                            leadingIcon = {
                                if (list == null || list.isInbox) {
                                    Icon(Icons.Outlined.Inbox, contentDescription = null)
                                } else {
                                    Box(Modifier.size(12.dp).clip(CircleShape).background(ListColors.of(list.color)))
                                }
                            },
                        )
                        DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                            ListMenuItems(lists = lists, current = listId, onPick = { listId = it; listMenu = false })
                        }
                    }
                }
                FilledIconButton(onClick = { send() }, enabled = title.isNotBlank(), modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.add_task))
                }
            }
        }
    }
    if (calendar) {
        CalendarDialog(initial = due, onPick = { due = it; calendar = false }, onDismiss = { calendar = false })
    }
}
