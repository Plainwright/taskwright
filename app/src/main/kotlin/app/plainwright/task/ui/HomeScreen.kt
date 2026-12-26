package app.plainwright.task.ui

import android.content.ActivityNotFoundException
import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Segment
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.task.R
import app.plainwright.task.data.Section
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.Backup
import app.plainwright.task.model.Labels
import app.plainwright.task.model.Priority
import app.plainwright.task.model.Schedule
import app.plainwright.task.model.Subtasks
import app.plainwright.task.model.TaskOrder
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.busyDays
import app.plainwright.task.model.completed
import app.plainwright.task.model.completedView
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.isCompleted
import app.plainwright.task.model.labelView
import app.plainwright.task.model.repeats
import app.plainwright.task.model.schedule
import app.plainwright.task.model.listView
import app.plainwright.task.model.todayView
import app.plainwright.task.model.upcomingView
import app.plainwright.task.model.weekOf
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Which page the home screen shows: "today", "upcoming", "browse", "search", "completed", "list:<id>"
 * (Inbox is a list) or "label:<name>".
 */
object Views {
    const val TODAY = "today"
    const val UPCOMING = "upcoming"
    const val BROWSE = "browse"
    const val SEARCH = "search"
    const val COMPLETED = "completed"
    val INBOX = list(TaskList.INBOX_ID)
    fun list(id: String) = "list:$id"
    fun listId(view: String): String? = if (view.startsWith("list:")) view.removePrefix("list:") else null

    fun label(name: String) = "label:$name"
    fun labelName(view: String): String? = if (view.startsWith("label:")) view.removePrefix("label:") else null

    /** Pages opened from Browse: they show a back arrow and keep Browse lit in the bottom bar. */
    fun isUnderBrowse(view: String): Boolean =
        view == COMPLETED || view == SEARCH || labelName(view) != null || (listId(view) != null && view != INBOX)

    /** Pages that can be shared as a checklist from their ⋮ menu. */
    fun canShare(view: String): Boolean = view == TODAY || view == UPCOMING || listId(view) != null
}

/** Something the home screen announces once, with a way to take it back. */
data class HomeMessage(val trashedIds: Set<String>)

/** The four places in the bottom bar, in the order people know. */
private data class Tab(val view: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val tabs = listOf(
    Tab(Views.INBOX, R.string.inbox, Icons.Outlined.Inbox, Icons.Filled.Inbox),
    Tab(Views.TODAY, R.string.today, Icons.Outlined.Today, Icons.Filled.Today),
    Tab(Views.UPCOMING, R.string.upcoming, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    Tab(Views.BROWSE, R.string.browse, Icons.Filled.Menu, Icons.Filled.Menu),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: TasksViewModel,
    view: String,
    onView: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onTrash: () -> Unit,
    onAbout: () -> Unit,
    message: HomeMessage?,
    onMessageShown: () -> Unit,
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val sections by vm.sections.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val showCompleted by vm.showCompleted.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val boards by vm.boards.collectAsStateWithLifecycle()

    var adding by rememberSaveable { mutableStateOf(false) }
    var display by rememberSaveable { mutableStateOf(false) }
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var scheduleFor by rememberSaveable { mutableStateOf<String?>(null) }
    var rescheduleOverdue by rememberSaveable { mutableStateOf(false) }
    var newList by rememberSaveable { mutableStateOf(false) }
    var editList by rememberSaveable { mutableStateOf(false) }
    var askDeleteList by rememberSaveable { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    /** The section the task being added goes under, or null for none. */
    var addingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var newSection by rememberSaveable { mutableStateOf(false) }
    var renamingSection by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingSection by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalResources.current
    val context = LocalContext.current
    val today = LocalToday.current
    // The day at the top of Upcoming; + there starts on it. Upcoming opens on today again after leaving it.
    var upcomingDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    LaunchedEffect(today, view) {
        if (view != Views.UPCOMING || upcomingDay < today.toEpochDay()) upcomingDay = today.toEpochDay()
    }
    val listsById = lists.associateBy { it.id }
    val currentListId = Views.listId(view)
    val currentList = currentListId?.let { listsById[it] }
    val currentLabel = Views.labelName(view)
    val labels = remember(tasks) { Labels.inUse(tasks.orEmpty()) }
    var renamingLabel by rememberSaveable { mutableStateOf(false) }
    var askRemoveLabel by rememberSaveable { mutableStateOf(false) }
    var labelsFor by rememberSaveable { mutableStateOf<String?>(null) }
    val underBrowse = Views.isUnderBrowse(view)
    // Search starts empty each time it's opened.
    LaunchedEffect(view) { if (view != Views.SEARCH) vm.setQuery("") }

    fun announce(text: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(text, res.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun toggle(task: Task) {
        when {
            task.isCompleted -> vm.reopen(setOf(task.id))
            task.repeats -> {
                // A repeating task moves on to its next date; Undo puts it back where it was.
                vm.complete(setOf(task.id))
                val next = task.completed(System.currentTimeMillis()).due ?: return
                announce(res.getString(R.string.repeat_next, dueText(res, dueLabel(LocalDate.ofEpochDay(next), today)))) {
                    vm.putBack(listOf(task))
                }
            }
            else -> {
                vm.complete(setOf(task.id))
                announce(res.getString(R.string.task_completed)) { vm.reopen(setOf(task.id)) }
            }
        }
    }

    // Backups go through Android's own file picker, so TaskWright needs no storage permission.
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Backup.MIME_TYPE)) { uri ->
        if (uri != null) vm.backUp(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openBackup(uri)
    }
    val openTodoist = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importTodoist(uri)
    }
    LaunchedEffect(vm) {
        vm.backupMessages.collect { snackbar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long) }
    }
    val pendingRestore by vm.pendingRestore.collectAsStateWithLifecycle()
    val reminderAsk = LocalReminderAsk.current
    LaunchedEffect(vm) { vm.restoredReminders.collect { reminderAsk.reminderSet() } }

    /** Opens the file picker, or says so when the phone has none. */
    fun pickFile(launch: () -> Unit) {
        try {
            launch()
        } catch (e: ActivityNotFoundException) {
            scope.launch { snackbar.showSnackbar(res.getString(R.string.no_file_picker), withDismissAction = true) }
        }
    }

    fun trash(ids: Set<String>) {
        vm.moveToTrash(ids)
        announce(res.getString(R.string.moved_to_trash)) { vm.restore(ids) }
    }

    LaunchedEffect(message) {
        if (message != null) {
            announce(res.getString(R.string.moved_to_trash)) { vm.restore(message.trashedIds) }
            onMessageShown()
        }
    }

    // Back goes from a page under Browse to Browse, and from the other tabs to Today, before it leaves TaskWright.
    BackHandler(enabled = underBrowse) { onView(Views.BROWSE) }
    BackHandler(enabled = !underBrowse && view != Views.TODAY) { onView(Views.TODAY) }

    val inboxName = stringResource(R.string.inbox)
    val all = tasks
    val tv = all?.let { todayView(it, today, includeCompleted = showCompleted) }
    val title = when {
        view == Views.TODAY -> stringResource(R.string.today)
        view == Views.UPCOMING -> stringResource(R.string.upcoming)
        view == Views.BROWSE -> stringResource(R.string.browse)
        view == Views.SEARCH -> stringResource(R.string.search)
        view == Views.COMPLETED -> stringResource(R.string.completed)
        currentLabel != null -> "@$currentLabel"
        // A list that was just made can take a moment to arrive; show no name rather than "Inbox".
        currentList == null && currentListId != TaskList.INBOX_ID -> ""
        else -> listName(currentList)
    }
    val openCount: Int? = when {
        all == null -> null
        view == Views.TODAY -> tv?.openCount
        currentListId != null -> all.count { it.listId == currentListId && !it.isCompleted }
        currentLabel != null -> all.count { Labels.has(it, currentLabel) && !it.isCompleted }
        else -> null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (underBrowse) {
                        IconButton(onClick = { onView(Views.BROWSE) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                title = {
                    Column {
                        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (openCount != null) {
                            Text(
                                pluralStringResource(R.plurals.tasks_count, openCount, openCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (view != Views.BROWSE && view != Views.COMPLETED && view != Views.SEARCH) {
                        IconButton(onClick = { display = true }) {
                            Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.display))
                        }
                    }
                    if (Views.canShare(view) || currentLabel != null) {
                        Box {
                            IconButton(onClick = { moreMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                            }
                            DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                if (currentLabel != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.rename_label)) },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                        onClick = { renamingLabel = true; moreMenu = false },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.remove_label), color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { askRemoveLabel = true; moreMenu = false },
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.share)) },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        onClick = {
                                            moreMenu = false
                                            all?.let { sharePage(context, view, title, it, today, sort, sections) }
                                        },
                                    )
                                }
                                if (currentListId != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_section)) },
                                        leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                        onClick = { newSection = true; moreMenu = false },
                                    )
                                }
                                if (currentList != null && !currentList.isInbox) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.edit_list)) },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                        onClick = { editList = true; moreMenu = false },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.delete_list), color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { askDeleteList = true; moreMenu = false },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val selected = view == tab.view || (tab.view == Views.BROWSE && underBrowse)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onView(tab.view) },
                        icon = {
                            // Today's tab shows today's date, as people know it.
                            if (tab.view == Views.TODAY) TodayIcon(today.dayOfMonth, selected)
                            else Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null)
                        },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (view != Views.COMPLETED) {
                FloatingActionButton(
                    onClick = { addingTo = null; adding = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_task))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (all == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }

        @Composable
        fun row(task: Task, showList: Boolean, showDue: Boolean, modifier: Modifier, grip: (@Composable () -> Unit)? = null, gestures: Boolean = true) = TaskRow(
            task = task,
            today = today,
            list = listsById[task.listId],
            showList = showList,
            showDue = showDue,
            onToggle = { toggle(task) },
            onOpen = { onOpenTask(task.id) },
            onLongPress = { actionsFor = task.id },
            onSchedule = { scheduleFor = task.id },
            modifier = modifier,
            grip = grip,
            gestures = gestures,
        )

        if (view == Views.UPCOMING) {
            UpcomingPage(
                tasks = all,
                showCompleted = showCompleted,
                today = today,
                topDay = LocalDate.ofEpochDay(upcomingDay),
                onTopDay = { upcomingDay = it.toEpochDay() },
                padding = padding,
                row = { task, overdue -> row(task, showList = true, showDue = overdue, Modifier.animateItem()) },
            )
            return@Scaffold
        }

        // One list, section by section; only there can tasks be dragged, and only in your own order.
        val listState = rememberLazyListState()
        val lv = currentListId?.let { listView(all, it, sort, sections) }
        if (lv != null && currentListId in boards) {
            BoardPage(
                view = lv,
                ordered = sort == TaskSort.MANUAL,
                showCompleted = showCompleted,
                padding = padding,
                card = { task, modifier -> row(task, showList = false, showDue = true, modifier, gestures = false) },
                onDrop = { id, drop -> vm.drop(id, drop, lv.groups) },
                onActions = { actionsFor = it },
                onAdd = { addingTo = it; adding = true },
                onAddSection = { newSection = true },
                onRename = { renamingSection = it },
                onMove = vm::moveSection,
                onDelete = { deletingSection = it },
            )
            return@Scaffold
        }
        val stored = lv?.let { TaskOrder.rows(it.groups) }.orEmpty()
        val drag = rememberListDrag(listState, stored)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                view == Views.SEARCH -> searchPage(
                    query = query,
                    onQuery = vm::setQuery,
                    tasks = all,
                    lists = lists,
                    inboxName = inboxName,
                    today = today,
                    onView = onView,
                    row = { task -> row(task, showList = true, showDue = true, Modifier.animateItem()) },
                )
                view == Views.BROWSE -> browse(
                    lists = lists,
                    openCounts = all.filter { !it.isCompleted }.groupingBy { it.listId }.eachCount(),
                    onSearch = { onView(Views.SEARCH) },
                    onNewList = { newList = true },
                    onList = { onView(Views.list(it)) },
                    labels = labels,
                    onLabel = { onView(Views.label(it)) },
                    onCompleted = { onView(Views.COMPLETED) },
                    onTrash = onTrash,
                    onBackUp = { pickFile { createBackup.launch(Backup.fileName(System.currentTimeMillis())) } },
                    onRestore = { pickFile { openBackup.launch(arrayOf(Backup.MIME_TYPE, "text/plain", "application/octet-stream")) } },
                    onImport = {
                        // File apps don't agree on what a CSV or a zip is called.
                        pickFile { openTodoist.launch(arrayOf("text/*", "application/zip", "application/x-zip-compressed", "application/vnd.ms-excel", "application/octet-stream")) }
                    },
                    onAbout = onAbout,
                )
                view == Views.TODAY -> {
                    val t = tv ?: return@LazyColumn
                    if (t.isEmpty && t.completed.isEmpty()) {
                        item(key = "empty") { EmptyState(stringResource(R.string.today_empty_title), stringResource(R.string.today_empty_body)) }
                    }
                    if (t.overdue.isNotEmpty()) {
                        item(key = "h-overdue") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SectionLabel(stringResource(R.string.overdue), modifier = Modifier.weight(1f))
                                TextButton(onClick = { rescheduleOverdue = true }, modifier = Modifier.padding(top = 8.dp)) {
                                    Text(stringResource(R.string.reschedule))
                                }
                            }
                        }
                        items(t.overdue, key = { it.id }) { row(it, showList = true, showDue = true, Modifier.animateItem()) }
                    }
                    if (t.today.isNotEmpty() || t.completed.isNotEmpty() || t.overdue.isNotEmpty()) {
                        item(key = "h-today") {
                            SectionLabel(
                                fullDate(today, today) + if (t.overdue.isNotEmpty()) " · " + stringResource(R.string.today) else "",
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    items(t.today, key = { it.id }) { row(it, showList = true, showDue = false, Modifier.animateItem()) }
                    items(t.completed, key = { it.id }) { row(it, showList = true, showDue = false, Modifier.animateItem()) }
                }
                view == Views.COMPLETED -> {
                    val groups = completedView(all)
                    if (groups.isEmpty()) {
                        item(key = "empty") { EmptyState(stringResource(R.string.completed_empty_title), stringResource(R.string.completed_empty_body)) }
                    }
                    groups.forEach { group ->
                        item(key = "h-${group.date}") { SectionLabel(group.date?.let { dayHeading(it, today) }.orEmpty()) }
                        items(group.tasks, key = { it.id }) { row(it, showList = true, showDue = false, Modifier.animateItem()) }
                    }
                }
                currentLabel != null -> {
                    val with = labelView(all, currentLabel)
                    if (with.open.isEmpty() && (with.completed.isEmpty() || !showCompleted)) {
                        item(key = "empty") { EmptyState(stringResource(R.string.label_empty_title), stringResource(R.string.label_empty_body)) }
                    }
                    items(with.open, key = { it.id }) { row(it, showList = true, showDue = true, Modifier.animateItem()) }
                    if (showCompleted && with.completed.isNotEmpty()) {
                        item(key = "h-completed") { SectionLabel(stringResource(R.string.completed_count, with.completed.size)) }
                        items(with.completed, key = { it.id }) { row(it, showList = true, showDue = false, Modifier.animateItem()) }
                    }
                }
                else -> {
                    val listId = currentListId ?: TaskList.INBOX_ID
                    if (lv == null) return@LazyColumn
                    if (lv.open.isEmpty() && lv.groups.size == 1 && (lv.completed.isEmpty() || !showCompleted)) {
                        item(key = "empty") {
                            when {
                                listId == TaskList.INBOX_ID -> EmptyState(stringResource(R.string.inbox_empty_title), stringResource(R.string.inbox_empty_body))
                                lv.completed.isNotEmpty() -> EmptyState(stringResource(R.string.list_done_title), stringResource(R.string.list_empty_body))
                                else -> EmptyState(stringResource(R.string.list_empty_title), stringResource(R.string.list_empty_body))
                            }
                        }
                    }
                    val open = lv.open.associateBy { it.id }
                    val heads = lv.groups.filter { it.section != null }
                    val canDrag = sort == TaskSort.MANUAL && stored.size > 1
                    fun moved(rows: List<String>, id: String) = vm.arrange(rows, id, lv.groups)
                    items(drag.rows ?: stored, key = { it }) { key ->
                        val at = heads.indexOfFirst { it.section?.id == TaskOrder.sectionOf(key) }
                        val section = heads.getOrNull(at)?.section
                        val task = open[key]
                        if (section != null) {
                            SectionHead(
                                section = section,
                                count = heads[at].tasks.size,
                                first = at == 0,
                                last = at == heads.lastIndex,
                                onFold = { vm.setCollapsed(section.id, !section.collapsed) },
                                onAdd = { addingTo = section.id; adding = true },
                                onRename = { renamingSection = section.id },
                                onMove = { down -> vm.moveSection(section, down) },
                                onDelete = { deletingSection = section.id },
                                modifier = Modifier.animateItem(),
                            )
                        } else if (task != null) {
                            row(
                                task,
                                showList = false,
                                showDue = true,
                                // The card under the finger moves with it; the others slide out of its way.
                                if (drag.id == key) Modifier.dragged(drag, key) else Modifier.animateItem(),
                                grip = if (!canDrag) null else {
                                    {
                                        DragGrip(
                                            drag = drag,
                                            id = key,
                                            name = task.title.ifBlank { stringResource(R.string.untitled_task) },
                                            rows = stored,
                                            onMoved = { moved(it, key) },
                                        )
                                    }
                                },
                            )
                        }
                    }
                    if (showCompleted && lv.completed.isNotEmpty()) {
                        item(key = "h-completed") { SectionLabel(stringResource(R.string.completed_count, lv.completed.size)) }
                        items(lv.completed, key = { it.id }) { row(it, showList = false, showDue = false, Modifier.animateItem()) }
                    }
                }
            }
        }
    }

    if (adding) {
        QuickAddSheet(
            today = today,
            lists = lists,
            knownLabels = labels.map { it.first },
            initialLabels = listOfNotNull(currentLabel),
            initialDue = when (view) {
                Views.TODAY -> today.toEpochDay()
                Views.UPCOMING -> maxOf(upcomingDay, today.toEpochDay())
                else -> null
            },
            initialListId = currentListId?.takeIf { it in listsById } ?: TaskList.INBOX_ID,
            onAdd = { t, notes, schedule, priority, listId, typedLabels ->
                // Under the section whose + was tapped, unless another list was picked in the sheet.
                vm.addTask(t, notes, schedule, priority, listId, addingTo?.takeIf { listId == currentListId }, typedLabels)
            },
            onDismiss = { adding = false },
        )
    }

    if (display) {
        DisplaySheet(
            showCompleted = showCompleted,
            onShowCompleted = vm::setShowCompleted,
            sort = if (currentListId != null) sort else null,
            onSort = vm::setSort,
            onDismiss = { display = false },
            board = currentListId?.let { it in boards },
            onBoard = { board -> currentListId?.let { vm.setBoard(it, board) } },
        )
    }

    val scheduled = tasks?.firstOrNull { it.id == scheduleFor }
    if (scheduled != null) {
        DateSheet(
            today = today,
            current = scheduled.schedule,
            onChange = { schedule, close ->
                vm.setSchedule(scheduled.id, schedule)
                if (close) scheduleFor = null
            },
            onDismiss = { scheduleFor = null },
        )
    }

    if (rescheduleOverdue) {
        val before = tv?.overdue.orEmpty()
        DateSheet(
            today = today,
            current = Schedule(),
            onChange = { schedule, _ ->
                rescheduleOverdue = false
                if (before.isNotEmpty()) {
                    // Each task keeps its own time; only the day changes.
                    vm.setDue(before.map { it.id }.toSet(), schedule.due)
                    // Undo puts each task back on the day it had, with its repeat as it was.
                    announce(res.getQuantityString(R.plurals.rescheduled, before.size, before.size)) { vm.putBack(before) }
                }
            },
            onDismiss = { rescheduleOverdue = false },
            extras = false,
        )
    }

    val acting = tasks?.firstOrNull { it.id == actionsFor }
    if (acting != null) {
        TaskActionsSheet(
            task = acting,
            lists = lists,
            sections = sections.filter { it.listId == acting.listId },
            onSection = { vm.setSection(acting.id, it); actionsFor = null },
            onDismiss = { actionsFor = null },
            onToggle = { actionsFor = null; toggle(acting) },
            onSchedule = { actionsFor = null; scheduleFor = acting.id },
            onPriority = { vm.setPriority(setOf(acting.id), it); actionsFor = null },
            onList = { vm.setList(setOf(acting.id), it); actionsFor = null },
            onLabels = { actionsFor = null; labelsFor = acting.id },
            onShare = {
                actionsFor = null
                shareTask(
                    context, today, acting.title, acting.notes, acting.schedule, acting.priority,
                    Subtasks.parse(acting.subtasks), acting.isCompleted,
                )
            },
            onTrash = { actionsFor = null; trash(setOf(acting.id)) },
        )
    }

    tasks?.firstOrNull { it.id == labelsFor }?.let { task ->
        LabelsDialog(
            current = Labels.parse(task.labels),
            known = labels.map { it.first },
            onDone = { vm.setLabels(task.id, it); labelsFor = null },
            onDismiss = { labelsFor = null },
        )
    }
    if (renamingLabel && currentLabel != null) {
        RenameLabelDialog(
            current = currentLabel,
            onDone = {
                renamingLabel = false
                vm.renameLabel(currentLabel, it)
                onView(Views.label(it))
            },
            onDismiss = { renamingLabel = false },
        )
    }
    if (askRemoveLabel && currentLabel != null) {
        AlertDialog(
            onDismissRequest = { askRemoveLabel = false },
            title = { Text(stringResource(R.string.remove_label_title, "@$currentLabel")) },
            text = { Text(stringResource(R.string.remove_label_body)) },
            confirmButton = {
                TextButton(onClick = {
                    askRemoveLabel = false
                    vm.renameLabel(currentLabel, null)
                    onView(Views.BROWSE)
                }) { Text(stringResource(R.string.remove_label), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askRemoveLabel = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (newSection && currentListId != null) {
        SectionNameDialog(
            current = null,
            onDone = {
                newSection = false
                vm.addSection(currentListId, it)
            },
            onDismiss = { newSection = false },
        )
    }
    sections.firstOrNull { it.id == renamingSection }?.let { section ->
        SectionNameDialog(
            current = section.name,
            onDone = {
                renamingSection = null
                vm.renameSection(section.id, it)
            },
            onDismiss = { renamingSection = null },
        )
    }
    sections.firstOrNull { it.id == deletingSection }?.let { section ->
        AlertDialog(
            onDismissRequest = { deletingSection = null },
            title = { Text(stringResource(R.string.delete_list_title, section.name)) },
            text = { Text(stringResource(R.string.delete_section_body)) },
            confirmButton = {
                TextButton(onClick = {
                    deletingSection = null
                    vm.deleteSection(section.id)
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingSection = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (newList) {
        ListEditDialog(
            title = stringResource(R.string.new_list),
            initialName = "",
            initialColor = 6,
            confirm = stringResource(R.string.create),
            onDone = { name, color ->
                newList = false
                onView(Views.list(vm.createList(name, color)))
            },
            onDismiss = { newList = false },
        )
    }
    if (editList && currentList != null) {
        ListEditDialog(
            title = stringResource(R.string.edit_list),
            initialName = currentList.name,
            initialColor = currentList.color,
            confirm = stringResource(R.string.save),
            onDone = { name, color ->
                vm.updateList(currentList, name, color)
                editList = false
            },
            onDismiss = { editList = false },
        )
    }
    pendingRestore?.let { pending ->
        RestoreDialog(contents = pending.contents, onRestore = vm::confirmRestore, onCancel = vm::cancelRestore)
    }

    if (askDeleteList && currentList != null) {
        val count = tasks.orEmpty().count { it.listId == currentList.id }
        AlertDialog(
            onDismissRequest = { askDeleteList = false },
            title = { Text(stringResource(R.string.delete_list_title, listName(currentList))) },
            text = {
                Text(
                    if (count == 0) stringResource(R.string.delete_list_body_empty)
                    else res.getQuantityString(R.plurals.delete_list_body, count, count),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askDeleteList = false
                    vm.deleteList(currentList.id)
                    onView(Views.BROWSE)
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askDeleteList = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Upcoming: the month and a week of days at the top, then every day in order, empty days shown faintly.
 * The strip follows the list: it shows the week of the day at the top as you scroll. Tap a day, swipe the strip,
 * use the arrows or pick a day from the calendar to move the list there; the list grows to reach any day.
 */
@Composable
private fun UpcomingPage(
    tasks: List<Task>,
    showCompleted: Boolean,
    today: LocalDate,
    topDay: LocalDate,
    onTopDay: (LocalDate) -> Unit,
    padding: PaddingValues,
    row: @Composable LazyItemScope.(Task, Boolean) -> Unit,
) {
    val listState = rememberLazyListState()
    var calendar by rememberSaveable { mutableStateOf(false) }
    // A day the list is moving to; while it moves, the strip doesn't follow the days scrolling past.
    var jumpTarget by remember { mutableStateOf<LocalDate?>(null) }
    var jumping by remember { mutableStateOf(false) }
    val firstDay = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }

    // Show three weeks past the week at the top, so any day can be scrolled to the top and the list keeps going.
    val reach = maxOf(topDay, jumpTarget ?: topDay)
    val minDays = (weekOf(reach, firstDay).last().toEpochDay() - today.toEpochDay() + 22).toInt().coerceAtLeast(14)
    val groups = remember(tasks, today, showCompleted, minDays) {
        upcomingView(tasks, today, minDays = minDays, includeCompleted = showCompleted)
    }
    val busy = remember(tasks) { busyDays(tasks) }

    // Where each day's heading sits in the list, for jumping to it: item 0 is a spacer at the top.
    val headingIndex = remember(groups) {
        val map = HashMap<LocalDate?, Int>()
        var index = 1
        groups.forEach { g ->
            map[g.date] = index
            index += 1 + g.tasks.size
        }
        map
    }
    // The day each item belongs to; late tasks count as today.
    val dayAt = remember(groups, today) {
        val days = ArrayList<LocalDate>()
        days.add(today)
        groups.forEach { g -> repeat(1 + g.tasks.size) { days.add(g.date ?: today) } }
        days
    }

    fun jumpTo(day: LocalDate) {
        val target = if (day.isBefore(today)) today else day
        onTopDay(target)
        jumpTarget = target
    }

    LaunchedEffect(jumpTarget, headingIndex) {
        val target = jumpTarget ?: return@LaunchedEffect
        // Today's late tasks sit above it, so going back to today shows them too.
        val index = (if (target == today) headingIndex[null] ?: headingIndex[today] else headingIndex[target])
            ?: return@LaunchedEffect
        jumping = true
        try {
            listState.animateScrollToItem(index)
        } finally {
            jumping = false
        }
        jumpTarget = null
    }

    val currentDayAt by rememberUpdatedState(dayAt)
    val currentOnTopDay by rememberUpdatedState(onTopDay)
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
            if (!jumping && jumpTarget == null) {
                currentDayAt.getOrNull(index)?.let(currentOnTopDay)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(padding)) {
        WeekStrip(
            shown = topDay,
            today = today,
            firstDay = firstDay,
            busy = busy,
            onWeek = { weeks ->
                // The first day of that week, or today when it's this week.
                val start = weekOf(topDay.plusWeeks(weeks.toLong()), firstDay).first()
                jumpTo(if (start.isAfter(today)) start else today)
            },
            onDay = ::jumpTo,
            onMonth = { calendar = true },
        )
        HorizontalDivider()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "top") { Box(Modifier.height(1.dp)) }
            groups.forEach { group ->
                val date = group.date
                item(key = "h-${date ?: "overdue"}") {
                    if (date == null) {
                        SectionLabel(stringResource(R.string.overdue), OverdueRed)
                    } else {
                        SectionLabel(
                            dayHeading(date, today),
                            color = if (group.tasks.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
                items(group.tasks, key = { it.id }) { row(it, group.overdue) }
            }
        }
    }

    if (calendar) {
        CalendarDialog(
            initial = topDay.toEpochDay(),
            onPick = { calendar = false; jumpTo(LocalDate.ofEpochDay(it)) },
            onDismiss = { calendar = false },
        )
    }
}

@Composable
private fun WeekStrip(
    shown: LocalDate,
    today: LocalDate,
    firstDay: DayOfWeek,
    busy: Set<LocalDate>,
    onWeek: (Int) -> Unit,
    onDay: (LocalDate) -> Unit,
    onMonth: () -> Unit,
) {
    val days = weekOf(shown, firstDay)
    // Upcoming has no days before today, so there's no going back past this week.
    val canGoBack = days.first().isAfter(today)
    val swipeBack by rememberUpdatedState(canGoBack)
    val swipeTo by rememberUpdatedState(onWeek)
    var drag by remember { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag < -80f) swipeTo(1) else if (drag > 80f && swipeBack) swipeTo(-1)
                        drag = 0f
                    },
                    onHorizontalDrag = { _, amount -> drag += amount },
                )
            }
            .padding(horizontal = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The month takes all the room up to the arrows; it only shortens when that isn't enough.
            Box(Modifier.weight(1f)) {
                TextButton(onClick = onMonth) {
                    Text(
                        shown.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            IconButton(onClick = { onWeek(-1) }, enabled = canGoBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_week))
            }
            IconButton(onClick = { onWeek(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next_week_strip))
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            days.forEach { day ->
                val isToday = day == today
                val isShown = day == shown
                val ringed = isShown && !isToday
                val past = day.isBefore(today)
                val hasTasks = day in busy && !past
                val label = fullDate(day, today).let { if (hasTasks) stringResource(R.string.day_has_tasks, it) else it }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .semantics {
                            contentDescription = label
                            selected = isShown
                        }
                        .clickable(role = Role.Button) { onDay(day) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .then(if (ringed) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (isToday || ringed) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            color = when {
                                isToday -> MaterialTheme.colorScheme.onPrimary
                                past -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(
                        if (hasTasks) MaterialTheme.colorScheme.onSurfaceVariant else Color.Transparent,
                    ))
                }
            }
        }
    }
}

/** Browse: Search, your lists with a + to add one, then Completed, Trash, Back up, Restore and About. */
private fun LazyListScope.browse(
    lists: List<TaskList>,
    openCounts: Map<String, Int>,
    onSearch: () -> Unit,
    onNewList: () -> Unit,
    onList: (String) -> Unit,
    labels: List<Pair<String, Int>>,
    onLabel: (String) -> Unit,
    onCompleted: () -> Unit,
    onTrash: () -> Unit,
    onBackUp: () -> Unit,
    onRestore: () -> Unit,
    onImport: () -> Unit,
    onAbout: () -> Unit,
) {
    item(key = "search") {
        BrowseRow(icon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            label = stringResource(R.string.search), onClick = onSearch)
    }
    item(key = "h-lists") {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.my_lists),
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = onNewList) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_list)) }
        }
    }
    val own = lists.filter { !it.isInbox }
    if (own.isEmpty()) {
        item(key = "no-lists") {
            Text(
                stringResource(R.string.no_lists),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    items(own, key = { "list-${it.id}" }) { list ->
        BrowseRow(
            icon = { ListMark(list, big = true, modifier = Modifier.padding(horizontal = 4.dp)) },
            label = listName(list),
            count = openCounts[list.id],
            onClick = { onList(list.id) },
        )
    }
    if (labels.isNotEmpty()) {
        item(key = "h-labels") {
            Text(
                stringResource(R.string.labels),
                modifier = Modifier.padding(start = 4.dp, top = 24.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        items(labels, key = { "label-${it.first}" }) { (label, open) ->
            BrowseRow(
                icon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                label = label,
                count = open,
                onClick = { onLabel(label) },
            )
        }
    }
    item(key = "more") {
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BrowseRow(icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) }, label = stringResource(R.string.completed), onClick = onCompleted)
            BrowseRow(icon = { Icon(Icons.Outlined.Delete, contentDescription = null) }, label = stringResource(R.string.trash), onClick = onTrash)
            BrowseRow(icon = { Icon(Icons.Outlined.Backup, contentDescription = null) }, label = stringResource(R.string.back_up), onClick = onBackUp)
            BrowseRow(
                icon = { Icon(Icons.Outlined.SettingsBackupRestore, contentDescription = null) },
                label = stringResource(R.string.restore_from_backup),
                onClick = onRestore,
            )
            BrowseRow(
                icon = { Icon(Icons.Outlined.FileOpen, contentDescription = null) },
                label = stringResource(R.string.import_todoist),
                onClick = onImport,
            )
            BrowseRow(icon = { Icon(Icons.Outlined.Info, contentDescription = null) }, label = stringResource(R.string.about_app), onClick = onAbout)
        }
    }
}

@Composable
internal fun BrowseRow(icon: @Composable () -> Unit, label: String, count: Int? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon() }
            Text(label, modifier = Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (count != null && count > 0) {
                Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "Thursday, Dec 10 · Today", "Friday, Dec 11 · Tomorrow", "Saturday, Dec 12". */
@Composable
fun dayHeading(date: LocalDate, today: LocalDate): String = dayHeading(LocalResources.current, date, today)

fun dayHeading(res: Resources, date: LocalDate, today: LocalDate): String {
    val full = fullDate(date, today)
    return when (date) {
        today -> full + " · " + res.getString(R.string.today)
        today.plusDays(1) -> full + " · " + res.getString(R.string.tomorrow)
        today.minusDays(1) -> full + " · " + res.getString(R.string.yesterday)
        else -> full
    }
}

/** What a long-press offers: complete, date, priority, list, labels, share, and last, in red, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskActionsSheet(
    task: Task,
    lists: List<TaskList>,
    /** The sections of the list the task is in; with none, there is nothing to move it to. */
    sections: List<Section>,
    onSection: (String?) -> Unit,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onSchedule: () -> Unit,
    onPriority: (Int) -> Unit,
    onList: (String) -> Unit,
    onLabels: () -> Unit,
    onShare: () -> Unit,
    onTrash: () -> Unit,
) {
    var listMenu by remember { mutableStateOf(false) }
    var sectionMenu by remember { mutableStateOf(false) }
    val clear = ListItemDefaults.colors(containerColor = Color.Transparent)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                task.title.ifBlank { stringResource(R.string.untitled_task) },
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ListItem(
                headlineContent = { Text(stringResource(if (task.isCompleted) R.string.mark_not_done else R.string.mark_done)) },
                leadingContent = { Icon(if (task.isCompleted) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.CheckCircle, contentDescription = null) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onToggle),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.set_date)) },
                leadingContent = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onSchedule),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Priority.entries.reversed().forEach { p ->
                    val selected = p.value == task.priority
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
                            .selectable(selected = selected, role = Role.RadioButton) { onPriority(p.value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = priorityName(p.value), tint = priorityColor(p.value))
                    }
                }
            }
            Box {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.move_to_list)) },
                    supportingContent = { Text(listName(lists.firstOrNull { it.id == task.listId })) },
                    leadingContent = { Icon(Icons.Outlined.Inbox, contentDescription = null) },
                    colors = clear,
                    modifier = Modifier.clickable { listMenu = true },
                )
                DropdownMenu(expanded = listMenu, onDismissRequest = { listMenu = false }) {
                    ListMenuItems(lists = lists, current = task.listId, onPick = { listMenu = false; onList(it) })
                }
            }
            if (sections.isNotEmpty() && !task.isCompleted) {
                val current = sections.firstOrNull { it.id == task.sectionId }
                val none = stringResource(R.string.no_section)
                Box {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.move_to_section)) },
                        supportingContent = { Text(current?.name ?: none) },
                        leadingContent = { Icon(Icons.Outlined.Segment, contentDescription = null) },
                        colors = clear,
                        modifier = Modifier.clickable { sectionMenu = true },
                    )
                    DropdownMenu(expanded = sectionMenu, onDismissRequest = { sectionMenu = false }) {
                        (listOf(null) + sections).forEach { section ->
                            DropdownMenuItem(
                                text = { Text(section?.name ?: none) },
                                trailingIcon = if (section?.id != current?.id) null else {
                                    { Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.chosen)) }
                                },
                                onClick = {
                                    sectionMenu = false
                                    if (section?.id != current?.id) onSection(section?.id)
                                },
                            )
                        }
                    }
                }
            }
            val labels = Labels.parse(task.labels)
            ListItem(
                headlineContent = { Text(stringResource(R.string.labels)) },
                supportingContent = if (labels.isEmpty()) null else { { Text(labelsText(labels), maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                leadingContent = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onLabels),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.share)) },
                leadingContent = { Icon(Icons.Outlined.Share, contentDescription = null) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onShare),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.delete_task), color = MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onTrash),
            )
        }
    }
}
