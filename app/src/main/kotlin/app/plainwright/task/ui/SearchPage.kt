package app.plainwright.task.ui

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.data.Task
import app.plainwright.task.data.TaskList
import app.plainwright.task.model.searchLists
import app.plainwright.task.model.searchTasks
import java.time.LocalDate

/**
 * Search, a page under Browse that keeps the bottom bar and +: a rounded search box, then, before you type, quick ways
 * to Inbox, Today and Upcoming. Lists and tasks that match appear as you type, and tasks act as they do everywhere.
 */
fun LazyListScope.searchPage(
    query: String,
    onQuery: (String) -> Unit,
    tasks: List<Task>,
    lists: List<TaskList>,
    inboxName: String,
    today: LocalDate,
    onView: (String) -> Unit,
    row: @Composable LazyItemScope.(Task) -> Unit,
) {
    item(key = "search-field") { SearchField(query, onQuery) }
    if (query.isBlank()) {
        item(key = "h-go") { SectionLabel(stringResource(R.string.go_to), color = MaterialTheme.colorScheme.onSurface) }
        item(key = "go-inbox") {
            BrowseRow(
                icon = { Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                label = inboxName,
                onClick = { onView(Views.INBOX) },
            )
        }
        item(key = "go-today") {
            BrowseRow(
                icon = { TodayIcon(today.dayOfMonth, selected = false, color = MaterialTheme.colorScheme.primary) },
                label = stringResource(R.string.today),
                onClick = { onView(Views.TODAY) },
            )
        }
        item(key = "go-upcoming") {
            BrowseRow(
                icon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                label = stringResource(R.string.upcoming),
                onClick = { onView(Views.UPCOMING) },
            )
        }
        return
    }
    val foundLists = searchLists(lists, query, inboxName)
    val foundTasks = searchTasks(tasks, query)
    if (foundLists.isEmpty() && foundTasks.isEmpty()) {
        item(key = "empty") { EmptyState(stringResource(R.string.no_results, query.trim()), null) }
    }
    if (foundLists.isNotEmpty()) {
        item(key = "h-lists") { SectionLabel(stringResource(R.string.lists)) }
        items(foundLists, key = { "found-${it.id}" }) { list ->
            BrowseRow(icon = { ListMark(list, big = true) }, label = listName(list), onClick = { onView(Views.list(list.id)) })
        }
    }
    if (foundTasks.isNotEmpty()) {
        item(key = "h-tasks") { SectionLabel(stringResource(R.string.tasks)) }
        items(foundTasks, key = { it.id }) { row(it) }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).focusRequester(focus),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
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
