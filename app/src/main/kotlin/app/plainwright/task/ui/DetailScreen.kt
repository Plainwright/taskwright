package app.plainwright.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.DueState
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.dueState
import app.plainwright.task.model.today
import java.time.LocalDate

private val clearField
    @Composable get() = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
    )

/** One task: title, date, priority, list, a description and sub-tasks. Saves as you type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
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
    BackHandler { close() }

    // Save when the app goes to the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.saveNow() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    var menu by remember { mutableStateOf(false) }
    var dateMenu by remember { mutableStateOf(false) }
    var priorityMenu by remember { mutableStateOf(false) }
    var listMenu by remember { mutableStateOf(false) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val today = today(System.currentTimeMillis())

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { close() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {},
                actions = {
                    if (s.task != null) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menu = false
                                        vm.moveToTrash()?.let(onTrashed)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (s.missing) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(stringResource(R.string.task_gone), null)
            }
            return@Scaffold
        }
        if (s.task == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        val done = s.completedAt != null
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TickCircle(done = done, priority = s.priority, onClick = vm::toggleCompleted, size = 26.dp)
                TextField(
                    value = s.title,
                    onValueChange = vm::setTitle,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.task_title_hint)) },
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    ),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    colors = clearField,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box {
                    val d = s.due
                    val c = when {
                        d == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        !done && dueState(d, today) == DueState.OVERDUE -> OverdueRed
                        else -> MaterialTheme.colorScheme.primary
                    }
                    AssistChip(
                        onClick = { dateMenu = true },
                        label = { Text(d?.let { dueText(dueLabel(LocalDate.ofEpochDay(it), today)) } ?: stringResource(R.string.date)) },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = c) },
                        colors = AssistChipDefaults.assistChipColors(labelColor = c),
                    )
                    DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }) {
                        DateMenuItems(
                            today = today,
                            current = s.due,
                            onPick = { vm.setDue(it); dateMenu = false },
                            onCalendar = { dateMenu = false; calendar = true },
                        )
                    }
                }
                Box {
                    AssistChip(
                        onClick = { priorityMenu = true },
                        label = { Text(stringResource(if (s.priority == 0) R.string.priority else priorityName(s.priority))) },
                        leadingIcon = {
                            Icon(if (s.priority == 0) Icons.Outlined.Flag else Icons.Filled.Flag, contentDescription = null, tint = priorityColor(s.priority))
                        },
                    )
                    DropdownMenu(expanded = priorityMenu, onDismissRequest = { priorityMenu = false }) {
                        PriorityMenuItems(current = s.priority, onPick = { vm.setPriority(it); priorityMenu = false })
                    }
                }
                Box {
                    val list = lists.firstOrNull { it.id == s.listId }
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
                        ListMenuItems(lists = lists, current = s.listId, onPick = { vm.setList(it); listMenu = false })
                    }
                }
            }

            TextField(
                value = s.notes,
                onValueChange = vm::setNotes,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.notes_hint)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = clearField,
            )

            SectionLabel(stringResource(R.string.subtasks), modifier = Modifier.padding(start = 12.dp))
            val focusers = remember { mutableStateMapOf<Long, FocusRequester>() }
            var focusKey by remember { mutableStateOf<Long?>(null) }
            s.subtasks.forEach { item ->
                val requester = focusers.getOrPut(item.key) { FocusRequester() }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item.done, onCheckedChange = { vm.toggleSubtask(item.key) })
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
                        colors = clearField,
                    )
                    IconButton(onClick = { vm.removeSubtask(item.key) }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_subtask), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
            TextButton(onClick = { focusKey = vm.addSubtask(null) }, modifier = Modifier.padding(start = 4.dp, bottom = 32.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.add_subtask), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }

    if (calendar) {
        CalendarDialog(initial = s.due, onPick = { vm.setDue(it); calendar = false }, onDismiss = { calendar = false })
    }
}
