package app.plainwright.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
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
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.isCompleted
import app.plainwright.task.model.searchLists
import app.plainwright.task.model.searchTasks
import app.plainwright.task.model.today
import kotlinx.coroutines.launch

/**
 * Search, its own page from Browse: a search box at the top and, before you type, quick ways back to Inbox, Today
 * and Upcoming. Finds lists and tasks as you type.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    vm: TasksViewModel,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onView: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    var scheduleFor by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val res = LocalContext.current.resources
    val today = today(System.currentTimeMillis())
    val listsById = lists.associateBy { it.id }
    val inboxName = stringResource(R.string.inbox)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.search), fontWeight = FontWeight.Bold) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "field") {
                TextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { vm.setQuery("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            }
            if (query.isBlank()) {
                item(key = "h-go") { SectionLabel(stringResource(R.string.go_to), color = MaterialTheme.colorScheme.onSurface) }
                item(key = "go-inbox") { GoRow(Icons.Outlined.Inbox, stringResource(R.string.inbox)) { onView(Views.INBOX) } }
                item(key = "go-today") { GoRow(Icons.Outlined.Today, stringResource(R.string.today)) { onView(Views.TODAY) } }
                item(key = "go-upcoming") { GoRow(Icons.Outlined.CalendarMonth, stringResource(R.string.upcoming)) { onView(Views.UPCOMING) } }
                return@LazyColumn
            }
            val all = tasks ?: return@LazyColumn
            val foundLists = searchLists(lists, query, inboxName)
            val foundTasks = searchTasks(all, query)
            if (foundLists.isEmpty() && foundTasks.isEmpty()) {
                item(key = "empty") { EmptyState(stringResource(R.string.no_results, query.trim()), null) }
            }
            if (foundLists.isNotEmpty()) {
                item(key = "h-lists") { SectionLabel(stringResource(R.string.lists)) }
                items(foundLists, key = { "list-${it.id}" }) { list ->
                    GoRow(icon = null, label = listName(list), list = list) { onView(Views.list(list.id)) }
                }
            }
            if (foundTasks.isNotEmpty()) {
                item(key = "h-tasks") { SectionLabel(stringResource(R.string.tasks)) }
                items(foundTasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        today = today,
                        list = listsById[task.listId],
                        showList = true,
                        showDue = true,
                        onToggle = {
                            val done = !task.isCompleted
                            vm.setCompleted(setOf(task.id), done)
                            if (done) {
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    val r = snackbar.showSnackbar(res.getString(R.string.task_completed), res.getString(R.string.undo), duration = SnackbarDuration.Short)
                                    if (r == SnackbarResult.ActionPerformed) vm.setCompleted(setOf(task.id), false)
                                }
                            }
                        },
                        onOpen = { onOpenTask(task.id) },
                        onLongPress = { onOpenTask(task.id) },
                        onSchedule = { scheduleFor = task.id },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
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
}

@Composable
private fun GoRow(icon: ImageVector?, label: String, list: TaskList? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) else ListMark(list, big = true)
            }
            Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
