package app.plainwright.task.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.plainwright.common.theme.PlainwrightTheme
import app.plainwright.task.R
import app.plainwright.task.TaskIndigo
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.data.TaskList
import app.plainwright.task.ui.ListMark
import app.plainwright.task.ui.LocalToday
import app.plainwright.task.ui.TodayIcon
import app.plainwright.task.ui.Views
import app.plainwright.task.ui.listName
import app.plainwright.task.ui.rememberToday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Picks what a task widget shows: Today, the Inbox, or one of your lists. Long-press the widget to change it later. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Leaving without a choice adds nothing new and changes nothing.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val app = application as TaskWrightApp
        val current = Widgets.viewOf(this, widgetId)
        enableEdgeToEdge()
        setContent {
            PlainwrightTheme(accent = TaskIndigo, onAccent = Color.White) {
                CompositionLocalProvider(LocalToday provides rememberToday()) {
                    val lists by app.database.tasks().observeLists().collectAsStateWithLifecycle(emptyList())
                    ChooseScreen(
                        current = current,
                        lists = lists.filter { !it.isInbox },
                        onPick = { view -> pick(app, widgetId, view) },
                        onClose = ::finish,
                    )
                }
            }
        }
    }

    private fun pick(app: TaskWrightApp, widgetId: Int, view: String) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                Widgets.setView(app, widgetId, view)
                Widgets.refreshAll(app)
                Widgets.follow(app)
            }
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseScreen(current: String, lists: List<TaskList>, onPick: (String) -> Unit, onClose: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel)) }
                },
                title = { Text(stringResource(R.string.widget_choose_title), fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).selectableGroup(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "today") {
                Choice(stringResource(R.string.today), current == Views.TODAY, { onPick(Views.TODAY) }) {
                    TodayIcon(LocalToday.current.dayOfMonth, selected = false, color = MaterialTheme.colorScheme.primary)
                }
            }
            item(key = "inbox") {
                Choice(stringResource(R.string.inbox), current == Views.INBOX, { onPick(Views.INBOX) }) {
                    Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            items(lists, key = { it.id }) { list ->
                val view = Views.list(list.id)
                Choice(listName(list), current == view, { onPick(view) }) { ListMark(list, big = true) }
            }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Surface(
        selected = selected,
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.semantics { role = Role.RadioButton },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { icon() }
            Text(
                label,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
