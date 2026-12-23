package app.plainwright.task.ui

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.DueLabel
import app.plainwright.task.model.DueTone
import app.plainwright.task.model.Repeat
import app.plainwright.task.model.RepeatUnit
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.dueTone
import app.plainwright.task.model.isLate
import app.plainwright.task.model.Priority
import app.plainwright.task.model.timeText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** A list colour: one strong shade that reads on both the light and the dark background. */
data class ListColor(@param:StringRes val name: Int, val color: Color)

object ListColors {
    val all = listOf(
        ListColor(R.string.color_none, Color(0xFF8A8478)),
        ListColor(R.string.color_red, Color(0xFFDC2626)),
        ListColor(R.string.color_orange, Color(0xFFEA580C)),
        ListColor(R.string.color_yellow, Color(0xFFCA8A04)),
        ListColor(R.string.color_green, Color(0xFF16A34A)),
        ListColor(R.string.color_teal, Color(0xFF0D9488)),
        ListColor(R.string.color_blue, Color(0xFF2563EB)),
        ListColor(R.string.color_purple, Color(0xFF9333EA)),
        ListColor(R.string.color_pink, Color(0xFFDB2777)),
    )

    fun of(index: Int): Color = all.getOrElse(index) { all[0] }.color
}

/** Flag colours in the order people know them: red is most important, then orange, then blue. */
@Composable
fun priorityColor(priority: Int): Color = when (Priority.of(priority)) {
    Priority.HIGH -> Color(0xFFDC2626)
    Priority.MEDIUM -> Color(0xFFEA580C)
    Priority.LOW -> Color(0xFF2563EB)
    Priority.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** "Priority 1" to "Priority 4", the names people know; Priority 1 is the most important. */
@Composable
fun priorityName(priority: Int): String = stringResource(R.string.priority_n, Priority.of(priority).level)

/** The short form on chips: P1, P2, P3; P4 is the normal one. */
@Composable
fun priorityShort(priority: Int): String = stringResource(R.string.priority_short, Priority.of(priority).level)

/** The colour a due date is shown in: red when late, green today, orange tomorrow, purple later this week. */
@Composable
fun dueColor(due: Long, today: LocalDate): Color = when (dueTone(due, today)) {
    DueTone.OVERDUE -> OverdueRed
    DueTone.TODAY -> Color(0xFF16A34A)
    DueTone.TOMORROW -> Color(0xFFEA580C)
    DueTone.THIS_WEEK -> Color(0xFF8B5CF6)
    DueTone.LATER -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Late dates are shown in red, like the apps people know. */
val OverdueRed = Color(0xFFDC2626)

/** A task's date colour, red too once its time has passed today. */
@Composable
fun scheduleColor(due: Long, time: Int?, today: LocalDate): Color =
    if (isLate(due, time, today, LocalMinute.current)) OverdueRed else dueColor(due, today)

/** Whether the phone shows times as 21:05 rather than 9:05 PM. */
@Composable
fun is24Hour(): Boolean = android.text.format.DateFormat.is24HourFormat(LocalContext.current)

/** A clock time the way the phone shows times. */
@Composable
fun timeText(minutes: Int): String = timeText(minutes, is24Hour())

/** A task's date and time, such as "Today 9:00" or "Fri 14:30"; with [showDate] false, just the time. */
@Composable
fun whenText(due: Long, time: Int?, today: LocalDate, showDate: Boolean = true): String =
    whenText(LocalResources.current, due, time, today, is24Hour(), showDate)

fun whenText(res: Resources, due: Long, time: Int?, today: LocalDate, is24Hour: Boolean, showDate: Boolean = true): String {
    val date = if (showDate) dueText(res, dueLabel(LocalDate.ofEpochDay(due), today)) else null
    val clock = time?.let { timeText(it, is24Hour) }
    return listOfNotNull(date, clock).joinToString(" ")
}

/** How often a task repeats, short, for cards: "Every week", "Every 2 months". */
fun repeatText(res: Resources, repeat: Repeat): String = when (repeat.unit) {
    RepeatUnit.DAY -> res.getQuantityString(R.plurals.repeat_days, repeat.every, repeat.every)
    RepeatUnit.WEEKDAY -> res.getQuantityString(R.plurals.repeat_weekdays, repeat.every, repeat.every)
    RepeatUnit.WEEK -> res.getQuantityString(R.plurals.repeat_weeks, repeat.every, repeat.every)
    RepeatUnit.MONTH -> res.getQuantityString(R.plurals.repeat_months, repeat.every, repeat.every)
    RepeatUnit.YEAR -> res.getQuantityString(R.plurals.repeat_years, repeat.every, repeat.every)
    RepeatUnit.DAYS -> {
        val days = repeat.days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
        if (repeat.every == 1) {
            res.getString(R.string.repeat_each, days)
        } else {
            res.getString(R.string.repeat_on, res.getQuantityString(R.plurals.repeat_weeks, repeat.every, repeat.every), days)
        }
    }
}

/**
 * How often a task repeats and on which day, for the task sheet: "Every week on Thursday", "Every month on the 31st",
 * "Every year on Dec 10". [date] is the task's date.
 */
fun repeatLongText(res: Resources, repeat: Repeat, date: LocalDate): String {
    val often = repeatText(res, repeat)
    return when (repeat.unit) {
        RepeatUnit.DAY, RepeatUnit.DAYS -> often
        RepeatUnit.WEEKDAY -> res.getString(R.string.repeat_weekdays_long, often)
        RepeatUnit.WEEK -> res.getString(R.string.repeat_on, often, date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()))
        RepeatUnit.MONTH -> res.getString(R.string.repeat_on_the, often, ordinal(repeat.anchorDay))
        RepeatUnit.YEAR -> res.getString(
            R.string.repeat_on,
            often,
            date.withDayOfMonth(minOf(repeat.anchorDay, date.lengthOfMonth())).format(shortDate),
        )
    }
}

/** 1st, 2nd, 3rd, 4th … 11th, 12th, 13th … 21st, 22nd, 31st. */
fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

/** Every reminder of a task: "At the time, 1 hour before". */
fun remindersText(res: Resources, minutes: List<Int>): String =
    if (minutes.isEmpty()) res.getString(R.string.no_reminder) else minutes.joinToString(", ") { reminderText(res, it) }

/** When a reminder shows: "At the time", "15 minutes before", "1 hour before", "1 day before". */
fun reminderText(res: Resources, minutes: Int): String = when {
    minutes == 0 -> res.getString(R.string.reminder_at_time)
    minutes % (24 * 60) == 0 -> res.getQuantityString(R.plurals.reminder_days, minutes / (24 * 60), minutes / (24 * 60))
    minutes % 60 == 0 -> res.getQuantityString(R.plurals.reminder_hours, minutes / 60, minutes / 60)
    else -> res.getQuantityString(R.plurals.reminder_minutes, minutes, minutes)
}

@Composable
fun listName(list: TaskList?): String = when {
    list == null -> stringResource(R.string.inbox)
    list.isInbox -> stringResource(R.string.inbox)
    else -> list.name.ifBlank { stringResource(R.string.untitled_list) }
}

private val weekday = DateTimeFormatter.ofPattern("EEEE")
private val shortDate = DateTimeFormatter.ofPattern("MMM d")
private val longDate = DateTimeFormatter.ofPattern("MMM d, yyyy")

@Composable
fun dueText(label: DueLabel): String = dueText(LocalResources.current, label)

/** How a date is named on a task: Today, Tomorrow, a weekday, or the date. Also for widgets and shared text. */
fun dueText(res: Resources, label: DueLabel): String = when (label) {
    DueLabel.Today -> res.getString(R.string.today)
    DueLabel.Tomorrow -> res.getString(R.string.tomorrow)
    DueLabel.Yesterday -> res.getString(R.string.yesterday)
    is DueLabel.Weekday -> label.date.format(weekday)
    is DueLabel.ThisYear -> label.date.format(shortDate)
    is DueLabel.OtherYear -> label.date.format(longDate)
}

/** A short date with the day's name, such as "Thu Dec 10", for the quick date choices. */
fun headingDate(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEE MMM d"))

/** A full date for day headings, such as "Thursday, Dec 10", or with the year when it isn't this year. */
fun fullDate(date: LocalDate, today: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "EEEE, MMM d" else "EEEE, MMM d, yyyy"))

/**
 * The Today mark: a small calendar page with today's date on it, as in the bottom bar people know.
 * Drawn at a fixed size, so the number fits whatever the font size.
 */
@Composable
fun TodayIcon(day: Int, selected: Boolean, color: Color = LocalContentColor.current) {
    val shape = RoundedCornerShape(5.dp)
    val number = with(LocalDensity.current) { 10.dp.toSp() }
    Column(
        Modifier
            .size(width = 21.dp, height = 21.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(color) else Modifier.border(1.75.dp, color, shape)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(5.dp).background(color))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(
                day.toString(),
                fontSize = number,
                lineHeight = number,
                fontWeight = FontWeight.Bold,
                // On the filled mark the number is cut out of it, in the bottom bar's highlight colour behind it.
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else color,
                maxLines = 1,
            )
        }
    }
}

/**
 * The round tick: an empty ring in the priority colour, or filled with a tick when done.
 * Screen readers hear it as a checkbox, ticked or not, named after the task ([name]).
 */
@Composable
fun TickCircle(done: Boolean, priority: Int, onClick: () -> Unit, size: Dp = 22.dp, name: String? = null) {
    val color = priorityColor(priority)
    val label = stringResource(if (done) R.string.mark_not_done else R.string.mark_done)
    // Light circles (Priority 4 in dark mode) get a dark tick; a white one would hardly show.
    val tick = if (color.luminance() > 0.5f) MaterialTheme.colorScheme.surface else Color.White
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .semantics {
                toggleableState = ToggleableState(done)
                if (name != null) contentDescription = name
            }
            .clickable(onClick = onClick, role = Role.Checkbox, onClickLabel = label),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .then(
                    if (done) Modifier.background(color.copy(alpha = 0.85f))
                    else Modifier.background(color.copy(alpha = 0.10f)).border(2.dp, color, CircleShape),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = tick, modifier = Modifier.size(size * 0.7f))
        }
    }
}

@Composable
fun SectionLabel(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = color,
    )
}

@Composable
fun EmptyState(title: String, body: String?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (body != null) {
            Text(
                body,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * A row of colour dots to pick a list colour. Each dot shares the row's width, so all nine fit on a small phone,
 * and the whole slot around a dot can be tapped. Screen readers hear each colour's name and which one is picked.
 */
@Composable
fun ColorDots(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        ListColors.all.forEachIndexed { index, c ->
            val name = stringResource(c.name)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .selectable(selected = index == selected, role = Role.RadioButton) { onPick(index) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(c.color),
                    contentAlignment = Alignment.Center,
                ) {
                    if (index == selected) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
