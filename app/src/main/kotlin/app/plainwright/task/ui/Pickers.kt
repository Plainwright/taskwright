package app.plainwright.task.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Priority
import app.plainwright.task.model.QuickDates
import app.plainwright.task.model.dueLabel
import java.time.LocalDate

private const val DAY_MS = 24L * 60 * 60 * 1000

/** One quick date choice: what it's called, its icon, and the day it means (null clears the date). */
private data class DateChoice(val label: Int, val icon: ImageVector, val day: LocalDate?)

private fun dateChoices(today: LocalDate, hasDate: Boolean): List<DateChoice> = buildList {
    add(DateChoice(R.string.today, Icons.Outlined.LightMode, QuickDates.today(today)))
    add(DateChoice(R.string.tomorrow, Icons.Outlined.WbTwilight, QuickDates.tomorrow(today)))
    add(DateChoice(R.string.next_week, Icons.Outlined.DateRange, QuickDates.nextWeek(today)))
    if (hasDate) add(DateChoice(R.string.no_date, Icons.Outlined.DoNotDisturbOn, null))
}

/** Date choices for a dropdown menu: Today, Tomorrow, Next week, a calendar, and No date when one is set. */
@Composable
fun DateMenuItems(today: LocalDate, current: Long?, onPick: (Long?) -> Unit, onCalendar: () -> Unit) {
    dateChoices(today, current != null).forEach { choice ->
        DropdownMenuItem(
            text = { Text(stringResource(choice.label)) },
            leadingIcon = { Icon(choice.icon, contentDescription = null) },
            trailingIcon = {
                if (choice.day != null && choice.day != today && choice.day != today.plusDays(1)) {
                    Text(headingDate(choice.day), style = MaterialTheme.typography.labelMedium)
                }
            },
            onClick = { onPick(choice.day?.toEpochDay()) },
        )
    }
    DropdownMenuItem(
        text = { Text(stringResource(R.string.pick_date)) },
        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
        onClick = onCalendar,
    )
}

/** The same date choices as a sheet, for swiping a task left or its long-press actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateSheet(today: LocalDate, current: Long?, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    var calendar by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                current?.let { stringResource(R.string.due_on, dueText(dueLabel(LocalDate.ofEpochDay(it), today))) }
                    ?: stringResource(R.string.set_date),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            dateChoices(today, current != null).forEach { choice ->
                ListItem(
                    headlineContent = { Text(stringResource(choice.label)) },
                    leadingContent = { Icon(choice.icon, contentDescription = null) },
                    trailingContent = { if (choice.day != null) Text(headingDate(choice.day)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickableRow { onPick(choice.day?.toEpochDay()) },
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.pick_date)) },
                leadingContent = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickableRow { calendar = true },
            )
        }
    }
    if (calendar) {
        CalendarDialog(initial = current, onPick = { calendar = false; onPick(it) }, onDismiss = { calendar = false })
    }
}

/** A month calendar to pick any day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDialog(initial: Long?, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial?.let { it * DAY_MS })
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(Math.floorDiv(it, DAY_MS)) } ?: onDismiss() },
            ) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

/** Priority choices for a dropdown menu, highest first, each with its flag colour. */
@Composable
fun PriorityMenuItems(current: Int, onPick: (Int) -> Unit) {
    Priority.entries.reversed().forEach { p ->
        DropdownMenuItem(
            text = { Text(stringResource(priorityName(p.value))) },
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
                if (list.isInbox) {
                    Icon(Icons.Outlined.Inbox, contentDescription = null)
                } else {
                    Box(Modifier.padding(4.dp).size(14.dp).clip(CircleShape).background(ListColors.of(list.color)))
                }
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
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onDone(name, color) }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier = clickable(onClick = onClick)
