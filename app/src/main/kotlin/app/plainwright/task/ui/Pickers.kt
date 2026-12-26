package app.plainwright.task.ui

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Priority
import app.plainwright.task.model.QuickDates
import app.plainwright.task.model.ReminderTimes
import app.plainwright.task.model.Repeat
import app.plainwright.task.model.RepeatUnit
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.TaskSort
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val DAY_MS = 24L * 60 * 60 * 1000

/** One quick date choice: what it's called, its icon, and the day it means (null clears the date). */
private data class DateChoice(val label: Int, val icon: ImageVector, val day: LocalDate?)

private fun dateChoices(today: LocalDate, hasDate: Boolean): List<DateChoice> = buildList {
    add(DateChoice(R.string.today, Icons.Outlined.LightMode, QuickDates.today(today)))
    add(DateChoice(R.string.tomorrow, Icons.Outlined.WbTwilight, QuickDates.tomorrow(today)))
    // On Saturday and Sunday the choice means the weekend after, so it says so.
    add(
        DateChoice(
            if (QuickDates.isWeekend(today)) R.string.next_weekend else R.string.this_weekend,
            Icons.Outlined.Weekend,
            QuickDates.thisWeekend(today),
        ),
    )
    add(DateChoice(R.string.next_week, Icons.AutoMirrored.Filled.ArrowForward, QuickDates.nextWeek(today)))
    if (hasDate) add(DateChoice(R.string.no_date, Icons.Outlined.DoNotDisturbOn, null))
}

/** The day a quick choice means, the way the date sheet shows it on the right: "Fri", or "Mon Dec 14" further away. */
private fun choiceDay(day: LocalDate, today: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern(if (day.isBefore(today.plusDays(7))) "EEE" else "EEE MMM d"))

/**
 * Picking a date, the same everywhere: the current date at the top, quick choices with the day each means, then a
 * time, a reminder and a repeat, then a month calendar. Tapping a choice or a day picks it and closes the sheet;
 * the time, reminder and repeat apply as they're picked and the sheet stays open. Each change goes to [onChange],
 * with `close` true when the sheet should close. Without [extras] (moving several tasks at once) only the date is
 * offered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateSheet(
    today: LocalDate,
    current: Schedule,
    onChange: (schedule: Schedule, close: Boolean) -> Unit,
    onDismiss: () -> Unit,
    extras: Boolean = true,
) {
    val res = LocalResources.current
    val ask = LocalReminderAsk.current
    val latest by rememberUpdatedState(current)
    val emit by rememberUpdatedState(onChange)
    fun change(next: Schedule, close: Boolean) {
        // The first time a task gets a reminder, ask for what reminders need.
        if (next.reminder != null && latest.reminder == null) ask.reminderSet()
        emit(next, close)
    }
    var timeDialog by rememberSaveable { mutableStateOf(false) }
    var repeatDialog by rememberSaveable { mutableStateOf(false) }
    var reminderMenu by remember { mutableStateOf(false) }
    val due = current.due
    val calendar = rememberDatePickerState(initialSelectedDateMillis = due?.let { it * DAY_MS })
    LaunchedEffect(calendar) {
        val picked = snapshotFlow { calendar.selectedDateMillis }.drop(1).first { it != null }
        if (picked != null) change(latest.withDate(Math.floorDiv(picked, DAY_MS)), true)
    }
    val clear = ListItemDefaults.colors(containerColor = Color.Transparent)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                due?.let { whenText(it, current.time, today) } ?: stringResource(R.string.no_date),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = due?.let { scheduleColor(it, current.time, today) } ?: MaterialTheme.colorScheme.onSurface,
            )
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            dateChoices(today, due != null).forEach { choice ->
                val tint = choice.day?.let { dueColor(it.toEpochDay(), today) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                ListItem(
                    headlineContent = { Text(stringResource(choice.label)) },
                    leadingContent = { Icon(choice.icon, contentDescription = null, tint = tint) },
                    trailingContent = { if (choice.day != null) Text(choiceDay(choice.day, today)) },
                    colors = clear,
                    modifier = Modifier.clickable { change(current.withDate(choice.day?.toEpochDay()), true) },
                )
            }
            if (extras) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                val time = current.time
                ListItem(
                    headlineContent = { Text(stringResource(R.string.time)) },
                    leadingContent = { Icon(Icons.Outlined.Schedule, contentDescription = null) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(time?.let { timeText(it) } ?: stringResource(R.string.none))
                            if (time != null) {
                                IconButton(onClick = { change(current.withTime(null, today), false) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_time))
                                }
                            }
                        }
                    },
                    colors = clear,
                    modifier = Modifier.clickable(onClickLabel = stringResource(R.string.set_time)) { timeDialog = true },
                )
                if (time != null) {
                    Box {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.reminder)) },
                            leadingContent = { Icon(Icons.Outlined.Alarm, contentDescription = null) },
                            trailingContent = {
                                Text(remindersText(res, current.reminders), modifier = Modifier.widthIn(max = 200.dp), textAlign = TextAlign.End)
                            },
                            colors = clear,
                            modifier = Modifier.clickable { reminderMenu = true },
                        )
                        DropdownMenu(expanded = reminderMenu, onDismissRequest = { reminderMenu = false }) {
                            ReminderMenuItems(
                                current = current.reminders,
                                onNone = { reminderMenu = false; change(latest.withReminders(emptyList()), false) },
                                onToggle = { change(latest.toggleReminder(it), false) },
                            )
                        }
                    }
                }
                val repeat = current.repeat
                ListItem(
                    headlineContent = { Text(stringResource(R.string.repeat)) },
                    leadingContent = { Icon(Icons.Outlined.Repeat, contentDescription = null) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(repeat?.let { repeatText(res, it) } ?: stringResource(R.string.none))
                            if (repeat != null) {
                                IconButton(onClick = { change(current.withRepeat(null, today), false) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_repeat))
                                }
                            }
                        }
                    },
                    colors = clear,
                    modifier = Modifier.clickable(onClickLabel = stringResource(R.string.set_repeat)) { repeatDialog = true },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DatePicker(state = calendar, title = null, headline = null, showModeToggle = false)
        }
    }
    if (timeDialog) {
        TimeDialog(
            initial = current.time ?: suggestedTime(current.due, today, LocalMinute.current),
            onPick = { timeDialog = false; change(latest.withTime(it, today), false) },
            onDismiss = { timeDialog = false },
        )
    }
    if (repeatDialog) {
        RepeatDialog(
            date = current.date ?: today,
            current = current.repeat,
            onPick = { repeatDialog = false; change(latest.withRepeat(it, today), false) },
            onDismiss = { repeatDialog = false },
        )
    }
}

/** A time to start the clock on: the next whole hour for today, 9:00 for another day. */
private fun suggestedTime(due: Long?, today: LocalDate, nowMinute: Int): Int =
    if (due == null || due == today.toEpochDay()) minOf((nowMinute / 60 + 1) * 60, 23 * 60) else 9 * 60

/**
 * Android's clock face for picking a time, in 12 or 24 hours as the phone is set. On a short window, such as a phone
 * turned sideways, the typed-in time is used instead, and the content scrolls so OK and Cancel always stay reachable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = is24Hour())
    val tall = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } >= 560.dp
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_time)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (tall) TimePicker(state = state) else TimeInput(state = state)
            }
        },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * The reminder choices for a dropdown menu: none, at the time, or a while before. A task can have several, so tapping one
 * ticks or unticks it and the menu stays open.
 */
@Composable
fun ReminderMenuItems(current: List<Int>, onNone: () -> Unit, onToggle: (Int) -> Unit) {
    val res = LocalResources.current
    DropdownMenuItem(
        text = { Text(stringResource(R.string.no_reminder)) },
        trailingIcon = { if (current.isEmpty()) Icon(Icons.Filled.Check, contentDescription = null) },
        onClick = onNone,
    )
    (ReminderTimes.choices + current).distinct().sorted().forEach { minutes ->
        val on = minutes in current
        DropdownMenuItem(
            text = { Text(reminderText(res, minutes)) },
            trailingIcon = { if (on) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.chosen)) },
            enabled = on || current.size < Schedule.MAX_REMINDERS,
            onClick = { onToggle(minutes) },
        )
    }
}

/**
 * Picking a repeat: never, every day, every weekday, every week, month or year (each saying which day, from [date]),
 * or every so many of those. A plain choice applies at once; a custom one applies with OK.
 */
@Composable
fun RepeatDialog(date: LocalDate, current: Repeat?, onPick: (Repeat?) -> Unit, onDismiss: () -> Unit) {
    val res = LocalResources.current
    val presets = listOf(RepeatUnit.DAY, RepeatUnit.WEEKDAY, RepeatUnit.WEEK, RepeatUnit.MONTH, RepeatUnit.YEAR)
        .map { Repeat.starting(it, 1, date) }
    var byDay by rememberSaveable { mutableStateOf(current?.unit == RepeatUnit.DAYS) }
    // Days as their numbers, Monday 1, so they are kept when the phone is turned.
    var days by rememberSaveable { mutableStateOf((current?.days?.ifEmpty { null } ?: setOf(date.dayOfWeek)).map { it.value }) }
    val isPreset = current == null || current.every == 1 || byDay
    var custom by rememberSaveable { mutableStateOf(!isPreset) }
    var every by rememberSaveable { mutableIntStateOf(current?.every?.coerceAtLeast(2) ?: 2) }
    var unit by rememberSaveable { mutableStateOf(current?.unit?.takeIf { it != RepeatUnit.DAYS } ?: RepeatUnit.DAY) }
    var unitMenu by remember { mutableStateOf(false) }

    @Composable
    fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
            Text(label)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repeat)) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                Choice(stringResource(R.string.repeat_never), selected = !custom && !byDay && current == null) { onPick(null) }
                presets.forEach { rule ->
                    Choice(
                        repeatLongText(res, rule, date),
                        selected = !custom && !byDay && current != null && current.every == 1 && current.unit == rule.unit,
                    ) { onPick(rule) }
                }
                Choice(stringResource(R.string.repeat_chosen_days), selected = byDay) { byDay = true; custom = false }
                if (byDay) DayPicker(days, onChange = { days = it })
                Choice(stringResource(R.string.repeat_custom), selected = custom) { custom = true; byDay = false }
                if (custom) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.repeat_every))
                        IconButton(onClick = { every = (every - 1).coerceAtLeast(1) }, enabled = every > 1) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.fewer))
                        }
                        Text(every.toString(), style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { every = (every + 1).coerceAtMost(Repeat.MAX_EVERY) }, enabled = every < Repeat.MAX_EVERY) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.more))
                        }
                        Box {
                            TextButton(onClick = { unitMenu = true }) {
                                Text(unitName(res, unit, every))
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                                RepeatUnit.entries.filter { it != RepeatUnit.DAYS }.forEach { u ->
                                    DropdownMenuItem(
                                        text = { Text(unitName(res, u, every)) },
                                        trailingIcon = { if (u == unit) Icon(Icons.Filled.Check, contentDescription = null) },
                                        onClick = { unit = u; unitMenu = false },
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        repeatLongText(res, Repeat.starting(unit, every, date), date),
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            if (custom) TextButton(onClick = { onPick(Repeat.starting(unit, every, date)) }) { Text(stringResource(R.string.ok)) }
            if (byDay) {
                TextButton(
                    onClick = { onPick(Repeat.onDays(days.map(DayOfWeek::of).toSet(), current?.takeIf { it.unit == RepeatUnit.DAYS }?.every ?: 1, date)) },
                    enabled = days.isNotEmpty(),
                ) { Text(stringResource(R.string.ok)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The seven days of the week in a row, starting as the phone's calendar does; tap one to add it or take it away. */
@Composable
private fun DayPicker(chosen: List<Int>, onChange: (List<Int>) -> Unit) {
    val locale = Locale.getDefault()
    val first = remember { WeekFields.of(locale).firstDayOfWeek }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        (0L until 7L).map { first.plus(it) }.forEach { day ->
            val on = day.value in chosen
            val name = day.getDisplayName(TextStyle.FULL, locale)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .toggleable(value = on, role = Role.Checkbox) { onChange(if (on) chosen - day.value else chosen + day.value) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, locale),
                    modifier = Modifier.clearAndSetSemantics {},
                    fontWeight = FontWeight.Bold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** "days", "weeks" and so on, matching [count]. */
private fun unitName(res: Resources, unit: RepeatUnit, count: Int): String = res.getQuantityString(
    when (unit) {
        RepeatUnit.DAY -> R.plurals.unit_days
        RepeatUnit.WEEKDAY -> R.plurals.unit_weekdays
        RepeatUnit.WEEK, RepeatUnit.DAYS -> R.plurals.unit_weeks
        RepeatUnit.MONTH -> R.plurals.unit_months
        RepeatUnit.YEAR -> R.plurals.unit_years
    },
    count,
)

/** A month calendar in a dialog, for jumping to a day in Upcoming. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDialog(initial: Long?, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial?.let { it * DAY_MS })
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(Math.floorDiv(it, DAY_MS)) } ?: onDismiss() }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

/** Priority choices for a dropdown menu, Priority 1 first, each with its flag colour. */
@Composable
fun PriorityMenuItems(current: Int, onPick: (Int) -> Unit) {
    Priority.entries.reversed().forEach { p ->
        DropdownMenuItem(
            text = { Text(priorityName(p.value)) },
            leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = priorityColor(p.value)) },
            trailingIcon = { if (p.value == current) Icon(Icons.Filled.Check, contentDescription = null) },
            onClick = { onPick(p.value) },
        )
    }
}

/** List choices for a dropdown menu: Inbox first, then the user's lists. */
@Composable
fun ListMenuItems(lists: List<TaskList>, current: String, onPick: (String) -> Unit) {
    lists.sortedByDescending { it.isInbox }.forEach { list ->
        DropdownMenuItem(
            text = { Text(listName(list)) },
            leadingIcon = {
                if (list.isInbox) Icon(Icons.Outlined.Inbox, contentDescription = null) else ListMark(list, Modifier.padding(horizontal = 6.dp))
            },
            trailingIcon = { if (list.id == current) Icon(Icons.Filled.Check, contentDescription = null) },
            onClick = { onPick(list.id) },
        )
    }
}

/** Name and colour for a new list, or for one being changed. */
@Composable
fun ListEditDialog(
    title: String,
    initialName: String,
    initialColor: Int,
    confirm: String,
    onDone: (name: String, color: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.replace('\n', ' ') },
                    label = { Text(stringResource(R.string.list_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Spacer(Modifier.height(20.dp))
                ColorDots(selected = color, onPick = { color = it })
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onDone(name, color) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * The Display sheet from the top bar: show completed tasks on or off and, on lists, list or board and how to sort.
 * Changes apply straight away; Done closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplaySheet(
    showCompleted: Boolean,
    onShowCompleted: (Boolean) -> Unit,
    sort: TaskSort?,
    onSort: (TaskSort) -> Unit,
    onDismiss: () -> Unit,
    /** Whether the list shows as a board, or null where there is no choice. */
    board: Boolean? = null,
    onBoard: (Boolean) -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Text(
                stringResource(R.string.display),
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (board != null) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    listOf(false to R.string.show_as_list, true to R.string.show_as_board).forEachIndexed { i, (option, label) ->
                        SegmentedButton(
                            selected = option == board,
                            onClick = { onBoard(option) },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                        ) { Text(stringResource(label)) }
                    }
                }
            }
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                // One control for screen readers: the row is the switch.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = showCompleted, role = Role.Switch, onValueChange = onShowCompleted)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                    Text(stringResource(R.string.completed_tasks), modifier = Modifier.weight(1f).padding(start = 16.dp))
                    Switch(checked = showCompleted, onCheckedChange = null)
                }
            }
            if (sort != null) {
                Text(
                    stringResource(R.string.sort),
                    modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.selectableGroup()) {
                        listOf(
                            TaskSort.MANUAL to R.string.sort_manual,
                            TaskSort.DUE to R.string.sort_due,
                            TaskSort.PRIORITY to R.string.sort_priority,
                            TaskSort.CREATED to R.string.sort_created,
                            TaskSort.TITLE to R.string.sort_title,
                        ).forEach { (option, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = option == sort, role = Role.RadioButton) { onSort(option) }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = option == sort, onClick = null, modifier = Modifier.padding(12.dp))
                                Text(stringResource(label))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.End) {
                Button(onClick = onDismiss) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

/** A small round colour dot. */
@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}
