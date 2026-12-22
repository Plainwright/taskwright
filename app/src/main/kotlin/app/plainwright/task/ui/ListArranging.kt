package app.plainwright.task.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag as followFinger
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.plainwright.task.R
import app.plainwright.task.data.Section
import app.plainwright.task.model.TaskOrder
import kotlinx.coroutines.delay

/**
 * Dragging a task up and down a list by its handle. The card follows the finger, and once its middle passes the middle
 * of a neighbour, a task or a section's heading, the two swap places. Near the top or bottom edge the list scrolls.
 *
 * [rows] is the order on screen while that differs from what is stored: during a drag, and after it until the change
 * has been saved, so the card doesn't jump back for a moment.
 */
class ListDrag(private val list: LazyListState) {
    var rows by mutableStateOf<List<String>?>(null)
        private set

    /** The task being dragged, or null. */
    var id by mutableStateOf<String?>(null)
        private set

    private var top = 0f
    private var moved by mutableFloatStateOf(0f)

    private val item: LazyListItemInfo? get() = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }

    /** How far the dragged card is drawn from where the list has put it now: under the finger. */
    val offset: Float get() = item?.let { top + moved - it.offset } ?: 0f

    fun start(id: String, rows: List<String>): Boolean {
        val hit = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return false
        this.id = id
        this.rows = rows
        top = hit.offset.toFloat()
        moved = 0f
        return true
    }

    fun drag(amount: Float) {
        moved += amount
    }

    /** Swaps with a neighbour the card has passed. Once a frame, as the list must lay the last swap out first. */
    private fun swap() {
        val order = rows ?: return
        val mine = item ?: return
        val middle = top + moved + mine.size / 2f
        val other = list.layoutInfo.visibleItemsInfo.firstOrNull {
            val center = it.offset + it.size / 2f
            it.key != id && it.key in order && if (it.index > mine.index) it.offset <= middle && middle > center else it.offset + it.size >= middle && middle < center
        } ?: return
        val from = order.indexOf(id)
        val to = order.indexOf(other.key)
        if (from < 0 || to < 0) return
        // The list keeps its first row in place when rows move; hold the position instead, or it would run along.
        if (mine.index == list.firstVisibleItemIndex || other.index == list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        rows = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Runs for as long as a card is held: makes room for it, and scrolls while it is over an edge, faster further over. */
    suspend fun follow() {
        while (id != null) {
            swap()
            val mine = item
            if (mine != null) {
                val start = top + moved
                val over = when {
                    start + mine.size > list.layoutInfo.viewportEndOffset -> start + mine.size - list.layoutInfo.viewportEndOffset
                    start < list.layoutInfo.viewportStartOffset -> start - list.layoutInfo.viewportStartOffset
                    else -> 0f
                }
                if (over != 0f) list.scrollBy(over.coerceIn(-240f, 240f) * 0.12f)
            }
            withFrameNanos {}
        }
    }

    /** Lets go. Returns the new order, or null if nothing moved; [rows] stays until [settled]. */
    fun stop(before: List<String>): List<String>? {
        id = null
        moved = 0f
        val now = rows
        if (now == before) rows = null
        return rows
    }

    fun settled() {
        if (id == null) rows = null
    }
}

/** A [ListDrag] for [list], where [stored] is the order its rows have now. */
@Composable
fun rememberListDrag(list: LazyListState, stored: List<String>): ListDrag {
    val drag = remember(list) { ListDrag(list) }
    LaunchedEffect(drag.id) { if (drag.id != null) drag.follow() }
    // Once what's stored reads the same, or after a moment if it never does, the stored order counts again.
    LaunchedEffect(drag.id, drag.rows, stored) {
        if (drag.id == null && drag.rows != null) {
            if (drag.rows != stored) delay(1_000)
            drag.settled()
        }
    }
    return drag
}

/** Lifts the card being dragged above the others and puts it under the finger. */
fun Modifier.dragged(drag: ListDrag, id: String): Modifier =
    if (drag.id != id) this else zIndex(1f).graphicsLayer {
        translationY = drag.offset
        scaleX = 1.02f
        scaleY = 1.02f
        shadowElevation = 8.dp.toPx()
    }

/**
 * The handle at the end of a task's card in your own order: hold it and drag. TalkBack offers Move up and Move down
 * instead.
 */
@Composable
fun DragGrip(
    drag: ListDrag,
    id: String,
    name: String,
    rows: List<String>,
    onMoved: (List<String>) -> Unit,
) {
    val current by rememberUpdatedState(rows)
    val done by rememberUpdatedState(onMoved)
    val haptics = LocalHapticFeedback.current
    val label = stringResource(R.string.move_task, name)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    Box(
        Modifier
            .size(48.dp)
            .semantics {
                contentDescription = label
                customActions = listOf(false to up, true to down).mapNotNull { (isDown, text) ->
                    TaskOrder.shifted(current, id, isDown)?.let { next -> CustomAccessibilityAction(text) { done(next); true } }
                }
            }
            .pointerInput(drag, id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // The handle has the finger from the start, so the card can't swipe and the list can't scroll.
                    down.consume()
                    val before = current
                    if (!drag.start(id, before)) return@awaitEachGesture
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    try {
                        followFinger(down.id) {
                            drag.drag(it.positionChange().y)
                            it.consume()
                        }
                    } finally {
                        drag.stop(before)?.let { done(it) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A section's heading: tap it to fold or unfold, + adds a task under it, ⋯ renames, moves or deletes it. */
@Composable
fun SectionHead(
    section: Section,
    count: Int,
    first: Boolean,
    last: Boolean,
    onFold: () -> Unit,
    onAdd: () -> Unit,
    onRename: () -> Unit,
    onMove: (down: Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val state = stringResource(if (section.collapsed) R.string.section_folded else R.string.section_open)
    val turn by animateFloatAsState(if (section.collapsed) -90f else 0f, label = "fold")
    Row(modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = stringResource(if (section.collapsed) R.string.unfold else R.string.fold), onClick = onFold)
                .semantics(mergeDescendants = true) {
                    heading()
                    stateDescription = state
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = null,
                modifier = Modifier.rotate(turn),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                section.name,
                modifier = Modifier.weight(1f, fill = false).padding(start = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                count.toString(),
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onAdd) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_to_section, section.name))
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.section_options, section.name))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menu = false; onRename() })
                if (!first) DropdownMenuItem(text = { Text(stringResource(R.string.move_up)) }, onClick = { menu = false; onMove(false) })
                if (!last) DropdownMenuItem(text = { Text(stringResource(R.string.move_down)) }, onClick = { menu = false; onMove(true) })
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete_section), color = MaterialTheme.colorScheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

/** Names a new section, or renames one that has the name [current]. */
@Composable
fun SectionNameDialog(current: String?, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current.orEmpty()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun done() {
        if (name.isNotBlank()) onDone(name.trim())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (current == null) R.string.add_section else R.string.rename_section)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(80) },
                modifier = Modifier.focusRequester(focus),
                label = { Text(stringResource(R.string.section_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { done() }),
            )
        },
        confirmButton = {
            TextButton(onClick = ::done, enabled = name.isNotBlank()) {
                Text(stringResource(if (current == null) R.string.create else R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
