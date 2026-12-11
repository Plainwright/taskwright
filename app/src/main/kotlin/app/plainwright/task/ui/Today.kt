package app.plainwright.task.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.plainwright.task.model.millisUntilTomorrow
import app.plainwright.task.model.today
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Today's date where the phone is, for every page; provided once by [rememberToday] in MainActivity. */
val LocalToday = compositionLocalOf { today(System.currentTimeMillis()) }

/**
 * Today's date, kept current: it moves on at midnight while TaskWright is on screen, and is checked again each time
 * TaskWright comes back, so Today and Upcoming never stay on yesterday. It is also checked every minute, which
 * catches a change of time zone or clock.
 */
@Composable
fun rememberToday(): LocalDate {
    var day by remember { mutableStateOf(today(System.currentTimeMillis())) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                day = today(now)
                delay(minOf(millisUntilTomorrow(now) + 500, 60_000L))
            }
        }
    }
    return day
}
