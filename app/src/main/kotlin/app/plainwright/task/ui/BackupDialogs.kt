package app.plainwright.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.model.BackupContents
import app.plainwright.task.model.RestoreMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Asks how to restore a backup that has been read: what's in it, then Merge (the default, which never deletes) or
 * Replace (which deletes everything on the phone first, said plainly and in red). Nothing changes until Restore.
 */
@Composable
fun RestoreDialog(contents: BackupContents, onRestore: (RestoreMode) -> Unit, onCancel: () -> Unit) {
    val res = LocalResources.current
    var mode by rememberSaveable { mutableStateOf(RestoreMode.MERGE) }
    val taskCount = contents.tasks.size
    // Lists as people see them: the Inbox is always there, so it isn't counted.
    val listCount = contents.lists.count { !it.isInbox }
    val made = contents.exportedAt?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    val replace = mode == RestoreMode.REPLACE

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.restore_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val tasksText = res.getQuantityString(R.plurals.restore_tasks, taskCount, taskCount)
                val what = if (listCount == 0) tasksText else stringResource(
                    R.string.restore_tasks_and_lists,
                    tasksText,
                    res.getQuantityString(R.plurals.restore_lists, listCount, listCount),
                )
                Text(
                    if (made != null) stringResource(R.string.restore_contents_dated, made, what)
                    else stringResource(R.string.restore_contents, what),
                )
                Column(Modifier.padding(top = 12.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RestoreChoice(
                        selected = mode == RestoreMode.MERGE,
                        title = stringResource(R.string.restore_merge),
                        body = stringResource(R.string.restore_merge_body),
                        onClick = { mode = RestoreMode.MERGE },
                    )
                    RestoreChoice(
                        selected = replace,
                        title = stringResource(R.string.restore_replace),
                        body = stringResource(R.string.restore_replace_body),
                        warning = true,
                        onClick = { mode = RestoreMode.REPLACE },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onRestore(mode) }) {
                Text(
                    stringResource(if (replace) R.string.restore_replace_confirm else R.string.restore),
                    color = if (replace) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun RestoreChoice(selected: Boolean, title: String, body: String, warning: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, color = if (warning && selected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
