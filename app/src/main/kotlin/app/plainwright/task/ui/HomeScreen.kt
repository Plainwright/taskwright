package app.plainwright.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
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
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.plainwright.task.R
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.DueLabel
import app.plainwright.task.model.Priority
import app.plainwright.task.model.TaskSort
import app.plainwright.task.model.completedView
import app.plainwright.task.model.dueLabel
import app.plainwright.task.model.isCompleted
import app.plainwright.task.model.listView
import app.plainwright.task.model.searchTasks
import app.plainwright.task.model.today
import app.plainwright.task.model.todayView
import app.plainwright.task.model.upcomingView
import kotlinx.coroutines.launch

/** Which tasks the home screen shows: "today", "upcoming", "completed" or "list:<id>". */
object Views {
    const val TODAY = "today"
    const val UPCOMING = "upcoming"
    const val COMPLETED = "completed"
    fun list(id: String) = "list:$id"
    fun listId(view: String): String? = if (view.startsWith("list:")) view.removePrefix("list:") else null
}

/** Something the home screen announces once, with a way to take it back. */
data class HomeMessage(val trashedIds: Set<String>)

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
    val sort by vm.sort.collectAsStateWithLifecycle()
    val showCompleted by vm.showCompleted.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()

    var searching by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var actionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var scheduleFor by rememberSaveable { mutableStateOf<String?>(null) }
    var newList by rememberSaveable { mutableStateOf(false) }
    var editList by rememberSaveable { mutableStateOf(false) }
    var askDeleteList by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }

    val drawer = rememberDrawerState(DrawerValue.Closed)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalContext.current.resources
    val today = today(System.currentTimeMillis())
    val listsById = lists.associateBy { it.id }
    val currentListId = Views.listId(view)
    val currentList = currentListId?.let { listsById[it] }

    fun announce(text: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(text, res.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun toggle(task: Task) {
        if (task.isCompleted) {
            vm.setCompleted(setOf(task.id), false)
        } else {
            vm.setCompleted(setOf(task.id), true)
            announce(res.getString(R.string.task_completed)) { vm.setCompleted(setOf(task.id), false) }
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

    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
    BackHandler(enabled = !drawer.isOpen && searching) {
        searching = false
        vm.setQuery("")
    }

    fun go(target: String) {
        searching = false
        vm.setQuery("")
        onView(target)
        scope.launch { drawer.close() }
    }

    val title = when {
        view == Views.TODAY -> stringResource(R.string.today)
        view == Views.UPCOMING -> stringResource(R.string.upcoming)
        view == Views.COMPLETED -> stringResource(R.string.completed)
        else -> listName(currentList)
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 12.dp),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    val all = tasks.orEmpty()
                    val tv = todayView(all, today)
                    DrawerEntry(Icons.Outlined.LightMode, stringResource(R.string.today), tv.overdue.size + tv.today.size, view == Views.TODAY) { go(Views.TODAY) }
                    DrawerEntry(Icons.Outlined.ViewAgenda, stringResource(R.string.upcoming), null, view == Views.UPCOMING) { go(Views.UPCOMING) }
                    val openCounts = all.filter { !it.isCompleted }.groupingBy { it.listId }.eachCount()
                    DrawerEntry(Icons.Outlined.Inbox, stringResource(R.string.inbox), openCounts[TaskList.INBOX_ID], currentListId == TaskList.INBOX_ID) {
                        go(Views.list(TaskList.INBOX_ID))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text(
                        stringResource(R.string.my_lists),
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    lists.filter { !it.isInbox }.forEach { list ->
                        NavigationDrawerItem(
                            label = { Text(listName(list), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            icon = { Box(Modifier.padding(5.dp).size(14.dp).clip(CircleShape).background(ListColors.of(list.color))) },
                            badge = { openCounts[list.id]?.let { Text(it.toString()) } },
                            selected = currentListId == list.id,
                            onClick = { go(Views.list(list.id)) },
                        )
                    }
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.new_list)) },
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        selected = false,
                        onClick = {
                            scope.launch { drawer.close() }
                            newList = true
                        },
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DrawerEntry(Icons.Outlined.CheckCircle, stringResource(R.string.completed), null, view == Views.COMPLETED) { go(Views.COMPLETED) }
                    DrawerEntry(Icons.Outlined.Delete, stringResource(R.string.trash), null, false) {
                        scope.launch { drawer.close() }
                        onTrash()
                    }
                    DrawerEntry(Icons.Outlined.Info, stringResource(R.string.about_app), null, false) {
                        scope.launch { drawer.close() }
                        onAbout()
                    }
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                if (searching) {
                    SearchBar(query = query, onQuery = vm::setQuery, onClose = { searching = false; vm.setQuery("") })
                } else {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.open_menu))
                            }
                        },
                        title = { Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        actions = {
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search))
                            }
                            if (currentListId != null) {
                                Box {
                                    IconButton(onClick = { sortMenu = true }) {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort))
                                    }
                                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                        Text(
                                            stringResource(R.string.sort_by),
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        listOf(
                                            TaskSort.DUE to R.string.sort_due,
                                            TaskSort.PRIORITY to R.string.sort_priority,
                                            TaskSort.CREATED to R.string.sort_created,
                                            TaskSort.TITLE to R.string.sort_title,
                                        ).forEach { (option, label) ->
                                            DropdownMenuItem(
                                                text = { Text(stringResource(label)) },
                                                trailingIcon = { if (option == sort) Icon(Icons.Filled.Check, contentDescription = null) },
                                                onClick = { vm.setSort(option); sortMenu = false },
                                            )
                                        }
                                    }
                                }
                                Box {
                                    IconButton(onClick = { moreMenu = true }) {
                                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
                                    }
                                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(if (showCompleted) R.string.hide_completed else R.string.show_completed)) },
                                            leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null) },
                                            onClick = { vm.setShowCompleted(!showCompleted); moreMenu = false },
                                        )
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
                }
            },
            floatingActionButton = {
                if (view != Views.COMPLETED || searching) {
                    FloatingActionButton(
                        onClick = { adding = true },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_task))
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            val all = tasks
            if (all == null) {
                Box(Modifier.fillMaxSize().padding(padding))
                return@Scaffold
            }

            @Composable
            fun row(task: Task, showList: Boolean, showDue: Boolean, modifier: Modifier) = TaskRow(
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
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 0.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                when {
                    searching -> {
                        val hits = searchTasks(all, query)
                        if (query.isNotBlank() && hits.isEmpty()) {
                            item(key = "empty") { EmptyState(stringResource(R.string.no_results, query.trim()), null) }
                        }
                        items(hits, key = { it.id }) { row(it, showList = true, showDue = true, Modifier.animateItem()) }
                    }
                    view == Views.TODAY -> {
                        val tv = todayView(all, today)
                        if (tv.isEmpty) {
                            item(key = "empty") { EmptyState(stringResource(R.string.today_empty_title), stringResource(R.string.today_empty_body)) }
                        }
                        if (tv.overdue.isNotEmpty()) {
                            item(key = "h-overdue") { SectionLabel(stringResource(R.string.overdue), OverdueRed) }
                            items(tv.overdue, key = { it.id }) { row(it, showList = true, showDue = true, Modifier.animateItem()) }
                        }
                        if (tv.today.isNotEmpty() && tv.overdue.isNotEmpty()) {
                            item(key = "h-today") { SectionLabel(stringResource(R.string.today) + " · " + headingDate(today)) }
                        }
                        items(tv.today, key = { it.id }) { row(it, showList = true, showDue = false, Modifier.animateItem()) }
                    }
                    view == Views.UPCOMING -> {
                        val groups = upcomingView(all, today)
                        if (groups.isEmpty()) {
                            item(key = "empty") { EmptyState(stringResource(R.string.upcoming_empty_title), stringResource(R.string.upcoming_empty_body)) }
                        }
                        groups.forEach { group ->
                            val date = group.date
                            item(key = "h-${date ?: "overdue"}") {
                                if (date == null) {
                                    SectionLabel(stringResource(R.string.overdue), OverdueRed)
                                } else {
                                    SectionLabel(dayHeading(date, today))
                                }
                            }
                            items(group.tasks, key = { it.id }) { row(it, showList = true, showDue = group.overdue, Modifier.animateItem()) }
                        }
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
                    else -> {
                        val lv = listView(all, currentListId ?: TaskList.INBOX_ID, sort)
                        if (lv.open.isEmpty()) {
                            item(key = "empty") {
                                EmptyState(
                                    stringResource(if (lv.completed.isEmpty()) R.string.list_empty_title else R.string.list_done_title),
                                    stringResource(R.string.list_empty_body),
                                )
                            }
                        }
                        items(lv.open, key = { it.id }) { row(it, showList = false, showDue = true, Modifier.animateItem()) }
                        completedSection(lv.completed, showCompleted, { vm.setShowCompleted(!showCompleted) }) {
                            row(it, showList = false, showDue = false, Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        QuickAddSheet(
            today = today,
            lists = lists,
            initialDue = if (view == Views.TODAY || view == Views.UPCOMING) today.toEpochDay() else null,
            initialListId = currentListId?.takeIf { it in listsById } ?: TaskList.INBOX_ID,
            onAdd = { t, due, priority, listId -> vm.addTask(t, due, priority, listId) },
            onDismiss = { adding = false },
        )
    }

    val scheduled = tasks?.firstOrNull { it.id == scheduleFor }
    if (scheduled != null) {
        DateSheet(
            today = today,
            current = scheduled.due,
            onPick = { vm.setDue(setOf(scheduled.id), it); scheduleFor = null },
            onDismiss = { scheduleFor = null },
        )
    }

    val acting = tasks?.firstOrNull { it.id == actionsFor }
    if (acting != null) {
        TaskActionsSheet(
            task = acting,
            lists = lists,
            onDismiss = { actionsFor = null },
            onToggle = { actionsFor = null; toggle(acting) },
            onSchedule = { actionsFor = null; scheduleFor = acting.id },
            onPriority = { vm.setPriority(setOf(acting.id), it); actionsFor = null },
            onList = { vm.setList(setOf(acting.id), it); actionsFor = null },
            onTrash = { actionsFor = null; trash(setOf(acting.id)) },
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
                go(Views.list(vm.createList(name, color)))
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
                    go(Views.TODAY)
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { askDeleteList = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** The folded Completed section at the bottom of a list. */
private fun LazyListScope.completedSection(
    completed: List<Task>,
    expanded: Boolean,
    onToggle: () -> Unit,
    row: @Composable LazyItemScope.(Task) -> Unit,
) {
    if (completed.isEmpty()) return
    item(key = "h-completed") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.completed_count, completed.size),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = stringResource(if (expanded) R.string.hide_completed else R.string.show_completed),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (expanded) items(completed, key = { it.id }) { row(it) }
}

@Composable
private fun dayHeading(date: java.time.LocalDate, today: java.time.LocalDate): String =
    when (val label = dueLabel(date, today)) {
        DueLabel.Today, DueLabel.Tomorrow, DueLabel.Yesterday -> dueText(label) + " · " + headingDate(date)
        is DueLabel.Weekday -> headingDate(date)
        else -> dueText(label)
    }

@Composable
private fun DrawerEntry(icon: ImageVector, label: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        icon = { Icon(icon, contentDescription = null) },
        badge = { if (count != null && count > 0) Text(count.toString()) },
        selected = selected,
        onClick = onClick,
    )
}

/** What a long-press offers: complete, date, priority, list, and last, in red, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskActionsSheet(
    task: Task,
    lists: List<TaskList>,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onSchedule: () -> Unit,
    onPriority: (Int) -> Unit,
    onList: (String) -> Unit,
    onTrash: () -> Unit,
) {
    var listMenu by remember { mutableStateOf(false) }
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Priority.entries.reversed().forEach { p ->
                    val selected = p.value == task.priority
                    IconButton(onClick = { onPriority(p.value) }) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = stringResource(priorityName(p.value)), tint = priorityColor(p.value))
                        }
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
            ListItem(
                headlineContent = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                colors = clear,
                modifier = Modifier.clickable(onClick = onTrash),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.close_search))
            }
        },
        title = {
            TextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
        },
    )
}
