package app.plainwright.task.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.dueLabel
import java.time.LocalDate

/**
 * One task, in a sheet that slides up over the list: the list it's in at the top (tap to move it) with Share and
 * Delete behind ⋮, the title with its circle, the description, the date, the priority and the sub-tasks.
 * Everything saves as you type.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    taskId: String,
    vm: DetailViewModel,
    lists: List<TaskList>,
    onClose: () -> Unit,
    onTrashed: (String) -> Unit,
) {
    LaunchedEffect(taskId) { vm.open(taskId) }
    val s by vm.state.collectAsStateWithLifecycle()

    fun close() {
        vm.close()
        onClose()
    }

    // Save when the app goes to the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.saveNow() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    var menu by remember { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var dateSheet by rememberSaveable { mutableStateOf(false) }
    val today = LocalToday.current
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = { close() }) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            if (s.missing) {
                EmptyState(stringResource(R.string.task_gone), null)
                return@Column
            }
            if (s.task == null) {
                Spacer(Modifier.height(240.dp))
                return@Column
            }
            val done = s.completedAt != null
            val list = lists.firstOrNull { it.id == s.listId }

            // The list it's in, and the rest of the actions behind ⋮.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton(onClick = { listMenu = true }) {
                        if (list == null || list.isInbox) {
                            Icon(Icons.Outlined.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                        } else {
                            ListMark(list)
                        }
                        Text(
                            listName(list),
                            modifier = Modifier.weight(1f, fill = false).padding(start = 6.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.move_to_list),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                        ListMenuItems(lists = lists, current = s.listId, onPick = { vm.setList(it); listMenu = false })
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share)) },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                menu = false
                                shareTask(
                                    context, today, s.title, s.notes, s.due, s.priority,
                                    s.subtasks.map { Subtask(it.text, it.done) }, s.completedAt != null,
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_task), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                vm.moveToTrash()?.let(onTrashed)
                            },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 4.dp)) {
                    TickCircle(
                        done = done,
                        priority = s.priority,
                        onClick = vm::toggleCompleted,
                        size = 24.dp,
                        name = s.title.ifBlank { stringResource(R.string.untitled_task) },
                    )
                }
                TextField(
                    value = s.title,
                    onValueChange = vm::setTitle,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.task_title_hint)) },
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    colors = clearFieldColors(),
                )
            }
            TextField(
                value = s.notes,
                onValueChange = vm::setNotes,
                modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
                placeholder = { Text(stringResource(R.string.notes_hint)) },
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = clearFieldColors(),
            )

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            // The date, in its colour; tap to change it.
            val d = s.due
            val dateColor = d?.let { if (done) MaterialTheme.colorScheme.onSurfaceVariant else dueColor(it, today) }
                ?: MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.set_date), role = Role.Button) { dateSheet = true }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = dateColor)
                Text(
                    d?.let { dueText(dueLabel(LocalDate.ofEpochDay(it), today)) } ?: stringResource(R.string.date),
                    modifier = Modifier.padding(start = 16.dp),
                    color = if (d == null) MaterialTheme.colorScheme.onSurfaceVariant else dateColor,
                )
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box {
                    AssistChip(
                        onClick = { priorityMenu = true },
                        label = { Text(if (s.priority == 0) stringResource(R.string.priority) else priorityName(s.priority)) },
                        leadingIcon = {
                            Icon(
                                if (s.priority == 0) Icons.Outlined.Flag else Icons.Filled.Flag,
                                contentDescription = null,
                                tint = priorityColor(s.priority),
                            )
                        },
                    )
                    DropdownMenu(expanded = priorityMenu, onDismissRequest = { priorityMenu = false }) {
                        PriorityMenuItems(current = s.priority, onPick = { vm.setPriority(it); priorityMenu = false })
                    }
                }
            }

            // Sub-tasks: a simple checklist. Enter starts the next one.
            val focusers = remember { mutableStateMapOf<Long, FocusRequester>() }
            var focusKey by remember { mutableStateOf<Long?>(null) }
            s.subtasks.forEach { item ->
                val requester = focusers.getOrPut(item.key) { FocusRequester() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Named after its sub-task, so a screen reader says which one it ticks.
                    val subtaskName = item.text.ifBlank { stringResource(R.string.subtask_hint) }
                    Checkbox(
                        checked = item.done,
                        onCheckedChange = { vm.toggleSubtask(item.key) },
                        modifier = Modifier.semantics { contentDescription = subtaskName },
                    )
                    TextField(
                        value = item.text,
                        onValueChange = { text ->
                            if (text.contains('\n')) {
                                vm.setSubtaskText(item.key, text.substringBefore('\n'))
                                focusKey = vm.addSubtask(item.key)
                            } else {
                                vm.setSubtaskText(item.key, text)
                            }
                        },
                        modifier = Modifier.weight(1f).focusRequester(requester),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            textDecoration = if (item.done) TextDecoration.LineThrough else null,
                            color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        ),
                        placeholder = { Text(stringResource(R.string.subtask_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusKey = vm.addSubtask(item.key) }),
                        colors = clearFieldColors(),
                    )
                    IconButton(onClick = { vm.removeSubtask(item.key) }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.remove_subtask),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            LaunchedEffect(focusKey, s.subtasks.size) {
                val key = focusKey ?: return@LaunchedEffect
                focusers[key]?.let {
                    runCatching { it.requestFocus() }
                    focusKey = null
                }
            }
            TextButton(
                onClick = { focusKey = vm.addSubtask(null) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 24.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.add_subtask), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }

    if (dateSheet) {
        DateSheet(today = today, current = s.due, onPick = { vm.setDue(it); dateSheet = false }, onDismiss = { dateSheet = false })
    }
}
