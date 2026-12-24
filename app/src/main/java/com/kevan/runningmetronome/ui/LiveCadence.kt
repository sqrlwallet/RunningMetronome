package com.kevan.runningmetronome.ui

import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.repeatOnLifecycle
import com.kevan.runningmetronome.CadenceTracker
import com.kevan.runningmetronome.StepSensor
import kotlinx.coroutines.delay

/** Keeps the recent steps across activity recreation, so rotating does not blank the cadence. */
class CadenceViewModel : ViewModel() {
    val tracker = CadenceTracker()
}

/**
 * The runner's live cadence, or null when it isn't known. The sensor is only listened to while
 * [listening] is true and the activity is at least started.
 */
@Composable
fun rememberLiveCadence(sensor: StepSensor, listening: Boolean): Int? {
    val activity = LocalContext.current as ComponentActivity
    val tracker = remember(activity) {
        ViewModelProvider(activity)[CadenceViewModel::class.java].tracker
    }
    var cadence by remember {
        mutableStateOf(if (listening) tracker.cadence(SystemClock.elapsedRealtime()) else null)
    }

    LaunchedEffect(listening) {
        if (!listening) {
            tracker.reset()
            cadence = null
            return@LaunchedEffect
        }
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                sensor.start { atMs -> tracker.onStep(atMs) }
                while (true) {
                    cadence = tracker.cadence(SystemClock.elapsedRealtime())
                    delay(500)
                }
            } finally {
                sensor.stop()
            }
        }
    }
    return if (listening) cadence else null
}
