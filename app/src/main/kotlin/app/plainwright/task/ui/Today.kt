package app.plainwright.task.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.plainwright.task.model.today
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

/** Today's date where the phone is, for every page; provided once by [ProvideClock]. */
val LocalToday = compositionLocalOf { today(System.currentTimeMillis()) }

/** The minute of the day it is now (0 is midnight), so a time that has passed can turn red. */
val LocalMinute = compositionLocalOf { minuteOfDay(System.currentTimeMillis()) }

private fun minuteOfDay(now: Long): Int = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalTime().let {
    it.hour * 60 + it.minute
}

/**
 * Provides today's date and the minute of the day, kept current: they move on as each minute starts while TaskWright
 * is on screen, and are checked again each time TaskWright comes back, so Today, Upcoming and late times never stay
 * behind. Working them out each minute also catches a change of time zone or clock.
 */
@Composable
fun ProvideClock(content: @Composable () -> Unit) {
    var day by remember { mutableStateOf(today(System.currentTimeMillis())) }
    var minute by remember { mutableIntStateOf(minuteOfDay(System.currentTimeMillis())) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                day = today(now)
                minute = minuteOfDay(now)
                delay(60_000L - now % 60_000L + 50)
            }
        }
    }
    CompositionLocalProvider(LocalToday provides day, LocalMinute provides minute, content = content)
}
