package app.plainwright.task.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.plainwright.task.R
import app.plainwright.task.TaskWrightApp
import app.plainwright.task.reminders.Reminders

/** What a screen calls when someone sets a reminder, so TaskWright can ask for what reminders need, once. */
fun interface ReminderAsk {
    fun reminderSet()
}

val LocalReminderAsk = staticCompositionLocalOf { ReminderAsk {} }

/**
 * Asks for what reminders need, only the first time someone sets a reminder, and never again after:
 * 1. On Android 13 and newer, Android's own question to allow notifications. If the answer is no, a plain note says
 *    what that means and where to change it.
 * 2. Then, where Android doesn't let TaskWright ring on the minute (Android 14 and newer, unless allowed), a note
 *    about "Alarms & reminders" with a button to that page. Saying no is fine: reminders still come, a little late.
 * After that, the task sheet shows a line when either is off, with a button to turn it on.
 */
@Composable
fun ReminderAskHost(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = (context.applicationContext as TaskWrightApp).settings
    var refused by rememberSaveable { mutableStateOf(false) }
    var explainExact by rememberSaveable { mutableStateOf(false) }

    fun askExactIfNeeded() {
        if (!settings.askedExactAlarms && !Reminders.canBeExact(context) && Reminders.canNotify(context)) {
            settings.askedExactAlarms = true
            explainExact = true
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) askExactIfNeeded() else refused = true
    }
    val ask = remember {
        ReminderAsk {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !settings.askedNotifications &&
                !Reminders.canNotify(context)
            ) {
                settings.askedNotifications = true
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                askExactIfNeeded()
            }
        }
    }
    CompositionLocalProvider(LocalReminderAsk provides ask, content = content)

    if (refused) {
        AlertDialog(
            onDismissRequest = { refused = false },
            title = { Text(stringResource(R.string.notifications_refused_title)) },
            text = { Text(stringResource(R.string.notifications_refused_body)) },
            confirmButton = {
                TextButton(onClick = {
                    refused = false
                    open(context, Reminders.notificationSettings(context))
                }) { Text(stringResource(R.string.open_settings)) }
            },
            dismissButton = { TextButton(onClick = { refused = false }) { Text(stringResource(R.string.ok)) } },
        )
    }
    if (explainExact) {
        AlertDialog(
            onDismissRequest = { explainExact = false },
            title = { Text(stringResource(R.string.exact_alarms_title)) },
            text = { Text(stringResource(R.string.exact_alarms_body)) },
            confirmButton = {
                TextButton(onClick = {
                    explainExact = false
                    Reminders.exactAlarmSettings(context)?.let { open(context, it) }
                }) { Text(stringResource(R.string.allow)) }
            },
            dismissButton = { TextButton(onClick = { explainExact = false }) { Text(stringResource(R.string.not_now)) } },
        )
    }
}

/** Whether reminders can show, and whether they ring on the minute; checked again each time TaskWright comes back. */
data class ReminderStatus(val canNotify: Boolean, val exact: Boolean)

@Composable
fun rememberReminderStatus(): ReminderStatus {
    val context = LocalContext.current
    var checks by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) checks++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return remember(checks) { ReminderStatus(Reminders.canNotify(context), Reminders.canBeExact(context)) }
}

/** Opens one of Android's settings pages; some phones lack a page, and then nothing happens. */
fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Nothing to open on this phone.
    }
}
