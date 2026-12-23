package app.plainwright.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.task.R
import app.plainwright.task.model.Labels

/** Labels on a card or a button: "@errand @waiting". */
fun labelsText(labels: List<String>): String = labels.joinToString(" ") { "@$it" }

/** Picks a task's labels: tick the ones in use on other tasks, or type a new one. */
@Composable
fun LabelsDialog(current: List<String>, known: List<String>, onDone: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(current) }
    var typed by rememberSaveable { mutableStateOf("") }
    val all = Labels.add(known, chosen, emptyList()).sortedWith(String.CASE_INSENSITIVE_ORDER)
    fun has(label: String) = chosen.any { it.equals(label, ignoreCase = true) }
    fun add() {
        chosen = Labels.add(chosen, listOf(typed), known)
        typed = ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.labels)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it.replace('\n', ' ').take(Labels.MAX_NAME + 1) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.new_label)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = ::add, enabled = Labels.clean(typed).isNotEmpty()) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_label))
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                )
                if (all.isEmpty()) {
                    Text(
                        stringResource(R.string.labels_hint),
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                all.forEach { label ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = has(label), role = Role.Checkbox) { on ->
                                chosen = if (on) Labels.add(chosen, listOf(label), known) else chosen.filterNot { it.equals(label, ignoreCase = true) }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = has(label), onCheckedChange = null, modifier = Modifier.padding(8.dp))
                        Text("@$label", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            // A name still in the field counts too, so OK never drops what you typed.
            TextButton(onClick = { onDone(Labels.add(chosen, listOf(typed), known)) }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A new name for a label, on every task that has it. */
@Composable
fun RenameLabelDialog(current: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_label)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.replace('\n', ' ').take(Labels.MAX_NAME + 1) },
                label = { Text(stringResource(R.string.label_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onDone(Labels.clean(name)) }, enabled = Labels.clean(name).isNotEmpty()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
