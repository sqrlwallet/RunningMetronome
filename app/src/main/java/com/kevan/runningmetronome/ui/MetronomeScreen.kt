package com.kevan.runningmetronome.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kevan.runningmetronome.Metronome
import com.kevan.runningmetronome.PlayState
import com.kevan.runningmetronome.R
import com.kevan.runningmetronome.StepSensor
import com.kevan.runningmetronome.ui.theme.Ink
import com.kevan.runningmetronome.ui.theme.Lime
import com.kevan.runningmetronome.ui.theme.Olive
import com.kevan.runningmetronome.ui.theme.Paper
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val UI_PREFS = "ui"
private const val KEY_ASKED_PERMISSIONS = "asked_permissions"

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
fun MetronomeScreen() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val settings by Metronome.settings.collectAsState()
    val state by Metronome.state.collectAsState()
    var showPanel by rememberSaveable { mutableStateOf(false) }

    val sensor = remember { StepSensor(context.applicationContext) }
    val prefs = remember { context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }
    var askedPermissions by remember {
        mutableStateOf(prefs.getBoolean(KEY_ASKED_PERMISSIONS, false))
    }
    var stepsAllowed by remember {
        mutableStateOf(context.isGranted(Manifest.permission.ACTIVITY_RECOGNITION))
    }
    // The permission can be changed in system settings while the app is in the background.
    LaunchedEffect(Unit) {
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            stepsAllowed = context.isGranted(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    val startPermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        stepsAllowed = context.isGranted(Manifest.permission.ACTIVITY_RECOGNITION)
        Metronome.play(context) // The click works whatever the answers were.
    }

    var hadRationale by rememberSaveable { mutableStateOf(false) }
    val stepPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        stepsAllowed = granted
        // No rationale before or after a refusal means Android no longer shows the dialog.
        if (!granted && !hadRationale &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION)
        ) {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
            )
        }
    }

    fun onPlayPause() {
        if (state == PlayState.STOPPED && !askedPermissions) {
            askedPermissions = true
            prefs.edit().putBoolean(KEY_ASKED_PERMISSIONS, true).apply()
            val wanted = buildList {
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                if (sensor.isAvailable) add(Manifest.permission.ACTIVITY_RECOGNITION)
            }.filterNot { context.isGranted(it) }
            if (wanted.isNotEmpty()) {
                startPermissions.launch(wanted.toTypedArray())
                return
            }
        }
        Metronome.togglePlayPause(context)
    }

    val cadence = rememberLiveCadence(
        sensor = sensor,
        listening = state == PlayState.PLAYING && stepsAllowed && sensor.isAvailable,
    )

    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val beatHalf: @Composable (Modifier) -> Unit = { modifier ->
        BeatHalf(
            bpm = settings.bpm,
            onOpenPanel = { showPanel = true },
            modifier = modifier
                .background(Lime)
                .then(if (landscape) Modifier else Modifier.statusBarsPadding()),
        )
    }
    val feetHalf: @Composable (Modifier) -> Unit = { modifier ->
        FeetHalf(
            state = state,
            cadence = cadence,
            sensorAvailable = sensor.isAvailable,
            offerPermission = askedPermissions && !stepsAllowed,
            onAllow = {
                hadRationale = activity.shouldShowRequestPermissionRationale(
                    Manifest.permission.ACTIVITY_RECOGNITION
                )
                stepPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            },
            modifier = modifier,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            // In landscape the system bars stay on dark strips, so their light icons show.
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    if (landscape) WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                    else WindowInsetsSides.Horizontal
                )
            ),
    ) {
        if (landscape) {
            Row(Modifier.weight(1f)) {
                beatHalf(Modifier.weight(1f))
                feetHalf(Modifier.weight(1f))
            }
        } else {
            beatHalf(Modifier.weight(1f).fillMaxWidth())
            feetHalf(Modifier.weight(1f).fillMaxWidth())
        }
        ControlBar(
            state = state,
            onPlayPause = ::onPlayPause,
            onStop = { Metronome.stop(context) },
        )
    }

    if (showPanel) {
        MorePanel(settings = settings, onDismiss = { showPanel = false })
    }
}

/** Font size for headings and hints: follows the user's font size, but only up to 1.5x. */
@Composable
private fun cappedSp(size: Float): TextUnit = with(LocalDensity.current) {
    if (fontScale > 1.5f) (size * 1.5f).dp.toSp() else size.sp
}

/** A huge number sized to the space it has, not to the font scale. */
@Composable
private fun numberStyle(size: Dp): TextStyle = with(LocalDensity.current) {
    TextStyle(
        fontSize = size.toSp(),
        lineHeight = size.toSp(),
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        textAlign = TextAlign.Center,
        lineHeightStyle = LineHeightStyle(
            LineHeightStyle.Alignment.Center,
            LineHeightStyle.Trim.None,
        ),
    )
}

/** Centres its content in half a screen; scrolls if a tiny screen or huge font needs it. */
@Composable
private fun Half(
    modifier: Modifier,
    content: @Composable ColumnScope.(width: Dp, height: Dp) -> Unit,
) {
    BoxWithConstraints(modifier) {
        val width = maxWidth
        val height = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = height)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            content(width, height)
        }
    }
}

@Composable
private fun HalfTitle(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = cappedSp(24f),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun BeatHalf(bpm: Int, onOpenPanel: () -> Unit, modifier: Modifier) {
    Half(modifier) { width, height ->
        // On short screens the buttons sit beside the number instead of under it.
        val compact = height < 300.dp
        val textHeight = with(LocalDensity.current) { (cappedSp(24f).toDp() + cappedSp(14f).toDp()) * 1.4f }
        val numberSize = if (compact) {
            min((width - 200.dp) / 1.9f, height - textHeight - 16.dp)
        } else {
            min((width - 32.dp) / 1.9f, height - textHeight - 96.dp)
        }.coerceIn(48.dp, 160.dp)
        val minus: @Composable () -> Unit = {
            StepButton(R.drawable.ic_remove, "Decrease beat", if (compact) 72.dp else 96.dp) {
                Metronome.adjustBpm(-1)
            }
        }
        val plus: @Composable () -> Unit = {
            StepButton(R.drawable.ic_add, "Increase beat", if (compact) 72.dp else 96.dp) {
                Metronome.adjustBpm(+1)
            }
        }

        HalfTitle("The beat", Ink)
        if (compact) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                minus()
                BeatNumber(bpm, numberSize, onOpenPanel)
                plus()
            }
        } else {
            BeatNumber(bpm, numberSize, onOpenPanel)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                minus()
                plus()
            }
        }
    }
}

/** The target tempo. Pulses on each beat and opens the panel when tapped. */
@Composable
private fun BeatNumber(bpm: Int, size: Dp, onClick: () -> Unit) {
    val beat by Metronome.beat.collectAsState()
    val state by Metronome.state.collectAsState()
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(beat, state) {
        if (beat != null && state == PlayState.PLAYING) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        } else {
            pulse.snapTo(0f)
        }
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                onClickLabel = "open presets, tap tempo and sound",
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "$bpm",
            color = Ink,
            style = numberStyle(size),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .semantics {
                    contentDescription = "Beat: $bpm steps per minute"
                    liveRegion = LiveRegionMode.Polite
                }
                .graphicsLayer {
                    val scale = 1f + 0.06f * pulse.value
                    scaleX = scale
                    scaleY = scale
                },
        )
        Text(
            "More",
            color = Ink,
            fontSize = cappedSp(14f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * Steps once on tap and keeps stepping while held. Built on [clickable] so that TalkBack,
 * Switch Access and keyboards can press it too.
 */
@Composable
private fun StepButton(icon: Int, description: String, width: Dp, onStep: () -> Unit) {
    val step by rememberUpdatedState(onStep)
    val haptic = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val repeated = remember { booleanArrayOf(false) }

    LaunchedEffect(interactions) {
        coroutineScope {
            var repeating: Job? = null
            interactions.interactions.collect { interaction ->
                repeating?.cancel()
                if (interaction is PressInteraction.Press) {
                    repeated[0] = false
                    repeating = launch {
                        delay(400)
                        while (true) {
                            repeated[0] = true
                            step()
                            delay(80)
                        }
                    }
                } else if (interaction is PressInteraction.Cancel) {
                    repeated[0] = false
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .size(width = width, height = 64.dp)
            .clip(CircleShape)
            .background(Ink)
            .clickable(
                interactionSource = interactions,
                indication = ripple(color = Lime),
                role = Role.Button,
            ) {
                // The release that ends a hold must not add one more step.
                if (repeated[0]) {
                    repeated[0] = false
                } else {
                    step()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = Lime, modifier = Modifier.size(36.dp))
    }
}

@Composable
private fun FeetHalf(
    state: PlayState,
    cadence: Int?,
    sensorAvailable: Boolean,
    offerPermission: Boolean,
    onAllow: () -> Unit,
    modifier: Modifier,
) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state) {
        do {
            now = SystemClock.elapsedRealtime()
            delay(250)
        } while (state == PlayState.PLAYING)
    }
    val seconds = Metronome.elapsedMs(now).coerceAtLeast(0) / 1000
    val time = if (seconds >= 3600) {
        "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    } else {
        "%d:%02d".format(seconds / 60, seconds % 60)
    }

    Half(modifier) { width, height ->
        HalfTitle("Your feet", Paper)
        when {
            !sensorAvailable -> FeetMessage("Cadence is not available on this phone")
            offerPermission -> {
                FeetMessage("Step counting is off")
                OutlinedButton(
                    onClick = onAllow,
                    border = BorderStroke(2.dp, Olive),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
                    modifier = Modifier.heightIn(min = 56.dp),
                ) {
                    Text("Allow step counting", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }
            else -> {
                val textHeight = with(LocalDensity.current) { (cappedSp(24f).toDp() + 18.sp.toDp()) * 1.4f }
                val size = min((width - 32.dp) / 1.9f, height - textHeight - 16.dp)
                    .coerceIn(48.dp, 160.dp)
                Text(
                    cadence?.toString() ?: "—",
                    color = Paper,
                    style = numberStyle(size),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.semantics {
                        contentDescription = cadence?.let { "Your cadence: $it steps per minute" }
                            ?: "Your cadence is not available yet"
                    },
                )
            }
        }
        Text(
            if (state == PlayState.STOPPED) "Start a run to begin" else "$time into your run",
            color = Paper,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FeetMessage(text: String) {
    Text(
        text,
        color = Paper,
        fontSize = 18.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
private fun ControlBar(state: PlayState, onPlayPause: () -> Unit, onStop: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state != PlayState.STOPPED) {
            OutlinedButton(
                onClick = onStop,
                border = BorderStroke(2.dp, Olive),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
                modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            ) {
                Text("Stop", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Button(
            onClick = onPlayPause,
            colors = ButtonDefaults.buttonColors(containerColor = Paper, contentColor = Ink),
            modifier = Modifier.weight(1f).heightIn(min = 64.dp),
        ) {
            Text(
                when (state) {
                    PlayState.PLAYING -> "Pause"
                    PlayState.PAUSED -> "Resume"
                    PlayState.STOPPED -> "Start run"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
