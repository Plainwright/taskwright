package app.plainwright.task.ui

import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Repeat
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
import androidx.compose.ui.platform.LocalResources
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
import app.plainwright.task.model.ReminderTimes
import app.plainwright.task.model.Snooze
import app.plainwright.task.model.SnoozeChoice
import app.plainwright.task.model.Subtask
import app.plainwright.task.model.dayOf
import app.plainwright.task.model.dueLabel
import app.plainwright.task.reminders.Reminders
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * One task, in a sheet that slides up over the list: the list it's in at the top (tap to move it) with Share and
 * Delete behind ⋮, the title with its circle, the description, the date with its time and repeat, the reminder
 * (with Snooze once it has rung), the priority and the sub-tasks.
 * Everything saves as you type.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    taskId: String,
    vm: DetailViewModel,
    lists: List<TaskList>,
    /** Labels in use on any task, to choose from. */
    knownLabels: List<String>,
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
    var reminderMenu by remember { mutableStateOf(false) }
    var snoozeMenu by remember { mutableStateOf(false) }
    var labelsDialog by rememberSaveable { mutableStateOf(false) }
    var dateSheet by rememberSaveable { mutableStateOf(false) }
    val today = LocalToday.current
    val context = LocalContext.current
    val res = LocalResources.current
    val ask = LocalReminderAsk.current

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
                                    context, today, s.title, s.notes, s.schedule, s.priority,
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
                        onClick = {
                            // A repeating task moves on rather than being done; say where to.
                            vm.toggleCompleted()?.let { next ->
                                val label = dueText(res, dueLabel(LocalDate.ofEpochDay(next), today))
                                Toast.makeText(context, res.getString(R.string.repeat_next, label), Toast.LENGTH_SHORT).show()
                            }
                        },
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
            // The date and time, in their colour, and how it repeats; tap to change any of them.
            val sc = s.schedule
            val d = sc.due
            val dateColor = d?.let { if (done) MaterialTheme.colorScheme.onSurfaceVariant else scheduleColor(it, sc.time, today) }
                ?: MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.set_date), role = Role.Button) { dateSheet = true }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = dateColor)
                Column(Modifier.padding(start = 16.dp)) {
                    Text(
                        d?.let { whenText(it, sc.time, today) } ?: stringResource(R.string.date),
                        color = if (d == null) MaterialTheme.colorScheme.onSurfaceVariant else dateColor,
                    )
                    val rule = sc.repeat
                    val date = sc.date
                    if (rule != null && date != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            Icon(
                                Icons.Outlined.Repeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                repeatLongText(res, rule, date),
                                modifier = Modifier.padding(start = 4.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            // The reminder, once there's a time to remind at.
            if (sc.time != null) {
                HorizontalDivider()
                // Snooze shows once the reminder has rung, and while it's snoozed. Checked again each minute.
                val minute = LocalMinute.current
                val now = remember(minute, today, s.snoozedUntil) { System.currentTimeMillis() }
                val own = if (d != null && sc.time != null && sc.reminder != null && !done) {
                    // The first of its reminders; once that has rung there is something to snooze.
                    ReminderTimes.at(d, sc.time, sc.reminders.last(), ZoneId.systemDefault())
                } else {
                    null
                }
                val snoozedUntil = s.snoozedUntil?.takeIf { own != null && it > own && it > now }
                val canSnooze = own != null && (own <= now || snoozedUntil != null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { reminderMenu = true }
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                if (sc.reminder == null) Icons.Outlined.AlarmOff else Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(Modifier.padding(start = 16.dp)) {
                                Text(
                                    remindersText(res, sc.reminders),
                                    color = if (sc.reminder == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                                if (snoozedUntil != null) {
                                    Text(
                                        stringResource(R.string.snoozed_until, momentText(snoozedUntil, today)),
                                        modifier = Modifier.padding(top = 2.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        DropdownMenu(expanded = reminderMenu, onDismissRequest = { reminderMenu = false }) {
                            ReminderMenuItems(
                                current = sc.reminders,
                                onNone = { reminderMenu = false; vm.clearReminders() },
                                onToggle = {
                                    if (sc.reminder == null) ask.reminderSet()
                                    vm.toggleReminder(it)
                                },
                            )
                        }
                    }
                    if (canSnooze) {
                        Box(Modifier.padding(end = 4.dp)) {
                            TextButton(onClick = { snoozeMenu = true }) { Text(stringResource(R.string.snooze)) }
                            DropdownMenu(expanded = snoozeMenu, onDismissRequest = { snoozeMenu = false }) {
                                fun pick(choice: SnoozeChoice?) {
                                    snoozeMenu = false
                                    vm.snooze(choice)
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.snooze_ten_minutes)) },
                                    onClick = { pick(SnoozeChoice.TEN_MINUTES) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.snooze_one_hour)) },
                                    onClick = { pick(SnoozeChoice.ONE_HOUR) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.snooze_tomorrow, timeText(Snooze.TOMORROW_TIME))) },
                                    onClick = { pick(SnoozeChoice.TOMORROW) },
                                )
                                if (snoozedUntil != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.snooze_stop)) },
                                        onClick = { pick(null) },
                                    )
                                }
                            }
                        }
                    }
                }
                // Say plainly when this reminder can't show, or may be late, with the way to change it.
                if (sc.reminder != null && !done) {
                    val status = rememberReminderStatus()
                    when {
                        !status.canNotify -> ReminderHint(stringResource(R.string.reminder_hint_off)) {
                            open(context, Reminders.notificationSettings(context))
                        }
                        !status.exact -> ReminderHint(stringResource(R.string.reminder_hint_late)) {
                            Reminders.exactAlarmSettings(context)?.let { open(context, it) }
                        }
                    }
                }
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
                AssistChip(
                    onClick = { labelsDialog = true },
                    label = {
                        Text(
                            if (s.labels.isEmpty()) stringResource(R.string.labels) else labelsText(s.labels),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null) },
                )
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

    if (labelsDialog) {
        LabelsDialog(
            current = s.labels,
            known = knownLabels,
            onDone = { vm.setLabels(it); labelsDialog = false },
            onDismiss = { labelsDialog = false },
        )
    }
    if (dateSheet) {
        DateSheet(
            today = today,
            current = s.schedule,
            onChange = { schedule, close ->
                vm.setSchedule(schedule)
                if (close) dateSheet = false
            },
            onDismiss = { dateSheet = false },
        )
    }
}

/** A moment as the phone shows it: "10:40 AM" today, "Tomorrow 9:00 AM" another day. */
@Composable
private fun momentText(millis: Long, today: LocalDate): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    val day = dayOf(millis)
    return whenText(day.toEpochDay(), time.hour * 60 + time.minute, today, showDate = day != today)
}

/** A short note under the reminder, with a button that opens the setting to fix it. */
@Composable
private fun ReminderHint(text: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 52.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onFix) { Text(stringResource(R.string.turn_on)) }
    }
}
