package app.plainwright.task.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.model.BoardColumn
import app.plainwright.task.model.Drop
import app.plainwright.task.model.ListView
import app.plainwright.task.model.TaskOrder
import app.plainwright.task.model.boardColumns
import kotlin.math.roundToInt

/**
 * A card held on a board: hold one and it lifts, follows the finger over the columns, and goes where it is let go. Near a side
 * the board scrolls, and near the top or bottom of a column that column does. Held and let go in place, it was a long press.
 */
class BoardDrag(private val board: ScrollState) {
    /** One column on screen: its section, its open tasks in order, its list and where that is on the board. */
    private class Place(val sectionId: String?, val list: LazyListState) {
        var ids: List<String> = emptyList()
        var bounds: Rect = Rect.Zero
    }

    private val places = linkedMapOf<String, Place>()

    /** The board itself, which every position here is measured from. */
    var root: LayoutCoordinates? = null

    /** The card being held, or null. */
    var id by mutableStateOf<String?>(null)
        private set

    /** Where the held card's top left corner is. */
    var at by mutableStateOf(Offset.Zero)
        private set

    /** Where it would go if it were let go now. */
    var drop by mutableStateOf<Drop?>(null)
        private set

    private var finger = Offset.Zero
    private var grab = Offset.Zero
    private var height = 0f

    fun show(key: String, sectionId: String?, list: LazyListState, ids: List<String>) {
        places.getOrPut(key) { Place(sectionId, list) }.ids = ids
    }

    fun hide(key: String) {
        places -= key
    }

    fun placed(key: String, coordinates: LayoutCoordinates) {
        val from = root ?: return
        if (from.isAttached && coordinates.isAttached) places[key]?.bounds = from.localBoundingBoxOf(coordinates, clipBounds = false)
    }

    /** The column's tasks on screen, with their tops and heights on the board. */
    private fun Place.cards(): List<Triple<String, Float, Float>> = list.layoutInfo.let { info ->
        info.visibleItemsInfo.mapNotNull { item ->
            (item.key as? String)?.takeIf { it in ids }?.let { Triple(it, bounds.top + item.offset - info.viewportStartOffset, item.size.toFloat()) }
        }
    }

    /** Picks up the card under [position]. False when there is none. */
    fun start(position: Offset): Boolean {
        val place = places.values.firstOrNull { it.bounds.contains(position) } ?: return false
        val (card, top, size) = place.cards().firstOrNull { (_, top, size) -> position.y >= top && position.y < top + size } ?: return false
        id = card
        finger = position
        grab = Offset(position.x - place.bounds.left, position.y - top)
        height = size
        at = position - grab
        aim()
        return true
    }

    fun move(position: Offset) {
        finger = position
        at = position - grab
        aim()
    }

    private fun under(): Place? = places.values.minByOrNull { place ->
        when {
            finger.x < place.bounds.left -> place.bounds.left - finger.x
            finger.x > place.bounds.right -> finger.x - place.bounds.right
            else -> 0f
        }
    }

    private fun aim() {
        val held = id ?: return
        val place = under() ?: return
        val others = place.cards().filter { it.first != held }.map { (card, top, size) -> card to top + size / 2 }
        drop = Drop(place.sectionId, TaskOrder.placeAt(place.ids - held, others, at.y + height / 2))
    }

    /** Lets go. Returns the card and where it goes. */
    fun stop(): Pair<String, Drop>? {
        val result = id?.let { card -> drop?.let { card to it } }
        id = null
        drop = null
        return result
    }

    /** Runs while a card is held: scrolls the board or a column when the finger is near its edge, faster nearer to it. */
    suspend fun follow(edge: Float) {
        while (id != null) {
            val width = root?.size?.width?.toFloat() ?: return
            val sideways = push(finger.x, 0f, width, edge)
            if (sideways != 0f) board.scrollBy(sideways)
            under()?.let { place ->
                val along = push(finger.y, place.bounds.top, place.bounds.bottom, edge)
                if (along != 0f) place.list.scrollBy(along)
            }
            aim()
            withFrameNanos {}
        }
    }

    private fun push(at: Float, from: Float, to: Float, edge: Float): Float = when {
        at < from + edge -> -(from + edge - at)
        at > to - edge -> at - (to - edge)
        else -> 0f
    }.coerceIn(-edge, edge) * 0.25f
}

/**
 * One list as a board: its sections side by side, each scrolling on its own. Hold a card to move it to another column; with
 * [ordered], your own order, also to a place in it. A column's ⋯ renames, moves or deletes the section.
 */
@Composable
fun BoardPage(
    view: ListView,
    ordered: Boolean,
    showCompleted: Boolean,
    padding: PaddingValues,
    card: @Composable (Task, Modifier) -> Unit,
    onDrop: (String, Drop) -> Unit,
    onActions: (String) -> Unit,
    onAdd: (String?) -> Unit,
    onAddSection: () -> Unit,
    onRename: (String) -> Unit,
    onMove: (Section, Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    val scroll = rememberScrollState()
    val drag = remember(scroll) { BoardDrag(scroll) }
    val columns = boardColumns(view)
    val sections = columns.mapNotNull { it.section }
    val haptics = LocalHapticFeedback.current
    val dropped by rememberUpdatedState(onDrop)
    val actions by rememberUpdatedState(onActions)
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    LaunchedEffect(drag.id) { if (drag.id != null) drag.follow(edge) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .onGloballyPositioned { drag.root = it }
            .pointerInput(drag) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // Null once the finger has rested on one spot for a long press; anything else is a tap or a scroll.
                    val left = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                        true
                    }
                    if (left != null || !drag.start(down.position)) return@awaitEachGesture
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    var moved = false
                    var letGo = false
                    try {
                        while (!letGo) {
                            // Taken before the cards and lists see it, so nothing scrolls or opens under the held card.
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) drag.move(change.position)
                            letGo = !change.pressed
                        }
                    } finally {
                        val result = drag.stop()
                        if (letGo && result != null) if (moved) dropped(result.first, result.second) else actions(result.first)
                    }
                }
            },
    ) {
        // The next column always peeks in, so it is plain that there is more to the side.
        val width = minOf(maxWidth * 0.82f, 340.dp)
        Row(
            Modifier.fillMaxSize().horizontalScroll(scroll).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            columns.forEach { column ->
                BoardColumnView(
                    column = column,
                    drag = drag,
                    ordered = ordered,
                    showCompleted = showCompleted,
                    first = column.section?.id == sections.firstOrNull()?.id,
                    last = column.section?.id == sections.lastOrNull()?.id,
                    card = card,
                    onAdd = { onAdd(column.section?.id) },
                    onRename = onRename,
                    onMove = onMove,
                    onDelete = onDelete,
                    modifier = Modifier.width(width),
                )
            }
            AddRow(stringResource(R.string.add_section), onAddSection, Modifier.width(width).padding(top = 4.dp))
        }
        val held = view.open.firstOrNull { it.id == drag.id }
        if (held != null) {
            Box(
                Modifier
                    .offset { IntOffset(drag.at.x.roundToInt(), drag.at.y.roundToInt()) }
                    .width(width)
                    .graphicsLayer { rotationZ = 2f }
                    .shadow(8.dp, MaterialTheme.shapes.medium),
            ) { card(held, Modifier) }
        }
    }
}

@Composable
private fun BoardColumnView(
    column: BoardColumn,
    drag: BoardDrag,
    ordered: Boolean,
    showCompleted: Boolean,
    first: Boolean,
    last: Boolean,
    card: @Composable (Task, Modifier) -> Unit,
    onAdd: () -> Unit,
    onRename: (String) -> Unit,
    onMove: (Section, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier,
) {
    val section = column.section
    val key = section?.id.orEmpty()
    val list = rememberLazyListState()
    val ids = column.open.map { it.id }
    SideEffect { drag.show(key, section?.id, list, ids) }
    DisposableEffect(drag, key) { onDispose { drag.hide(key) } }
    val drop = drag.drop?.takeIf { it.sectionId == section?.id }
    val others = ids - drag.id.orEmpty()

    Column(
        modifier
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.medium)
            .background(if (drop != null) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                section?.name ?: stringResource(R.string.no_section),
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                column.open.size.toString(),
                modifier = Modifier.padding(start = 10.dp).weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (section != null) ColumnMenu(section, first, last, onRename, onMove, onDelete)
        }
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { drag.placed(key, it) },
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(column.open, key = { it.id }) { task ->
                Column(Modifier.animateItem()) {
                    val place = others.indexOf(task.id)
                    if (ordered && drop != null && place >= 0 && place == drop.index) DropLine()
                    card(task, if (drag.id == task.id) Modifier.alpha(0.3f) else Modifier)
                    if (ordered && drop != null && place >= 0 && place == others.lastIndex && drop.index > place) DropLine()
                }
            }
            item(key = "add:$key") {
                AddRow(stringResource(R.string.add_task), onAdd, Modifier.fillMaxWidth())
            }
            if (showCompleted && column.done.isNotEmpty()) {
                item(key = "done:$key") { SectionLabel(stringResource(R.string.completed_count, column.done.size)) }
                items(column.done, key = { it.id }) { card(it, Modifier.animateItem()) }
            }
        }
    }
}

/** Where the held card would go. */
@Composable
private fun DropLine() {
    HorizontalDivider(Modifier.padding(vertical = 3.dp), thickness = 3.dp, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun AddRow(text: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier.height(48.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text, modifier = Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ColumnMenu(
    section: Section,
    first: Boolean,
    last: Boolean,
    onRename: (String) -> Unit,
    onMove: (Section, Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.section_options, section.name))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { menu = false; onRename(section.id) })
            if (!first) DropdownMenuItem(text = { Text(stringResource(R.string.move_left)) }, onClick = { menu = false; onMove(section, false) })
            if (!last) DropdownMenuItem(text = { Text(stringResource(R.string.move_right)) }, onClick = { menu = false; onMove(section, true) })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete_section), color = MaterialTheme.colorScheme.error) },
                onClick = { menu = false; onDelete(section.id) },
            )
        }
    }
}
