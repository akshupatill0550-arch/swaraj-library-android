package com.example.swarajlibrary.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.swarajlibrary.data.ReminderEngine
import kotlinx.coroutines.delay

/**
 * Observes Activity resume and local midnight rollover (including Dec 31 -> Jan 1 New Year)
 * so date headers, countdowns, and expiry statuses never stay stale across day boundaries.
 */
@Composable
fun rememberCurrentDayMidnight(): Long {
    var dayMidnight by remember { mutableLongStateOf(ReminderEngine.toMidnight(System.currentTimeMillis())) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val latest = ReminderEngine.toMidnight(System.currentTimeMillis())
                if (latest != dayMidnight) {
                    dayMidnight = latest
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(dayMidnight) {
        val nextMidnight = ReminderEngine.addCalendarDaysMidnight(dayMidnight, 1)
        val waitMs = (nextMidnight - System.currentTimeMillis() + 500L).coerceAtLeast(1_000L)
        delay(waitMs)
        val latest = ReminderEngine.toMidnight(System.currentTimeMillis())
        if (latest != dayMidnight) {
            dayMidnight = latest
        }
    }

    return dayMidnight
}
