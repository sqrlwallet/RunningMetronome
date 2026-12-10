package com.kevan.runningmetronome.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kevan.runningmetronome.Beat
import com.kevan.runningmetronome.Metronome
import com.kevan.runningmetronome.PlayState
import com.kevan.runningmetronome.R
import com.kevan.runningmetronome.TapTempo
import com.kevan.runningmetronome.audio.ClickSound
import com.kevan.runningmetronome.paceZone
import com.kevan.runningmetronome.ui.theme.TempoNumber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PRESETS = listOf(150, 160, 170, 175, 180, 190)
private val ACCENTS = listOf(0 to "Off", 2 to "2", 3 to "3", 4 to "4")

@Composable
fun MetronomeScreen() {
    val context = LocalContext.current
    val settings by Metronome.settings.collectAsState()
    val state by Metronome.state.collectAsState()
    val beat by Metronome.beat.collectAsState()

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { Metronome.play(context) } // play either way; the notification is optional

    fun onPlayPause() {
        if (state != PlayState.PLAYING && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Metronome.togglePlayPause(context)
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Header(state)
                Spacer(Modifier.height(8.dp))
                TempoRow(bpm = settings.bpm, beat = beat, state = state, accentEvery = settings.accentEvery)
                Spacer(Modifier.height(20.dp))
                StatsRow(state = state)
                Spacer(Modifier.height(20.dp))
                PresetRow(bpm = settings.bpm)
                Spacer(Modifier.height(12.dp))
                TapTempoButton()
                Spacer(Modifier.height(20.dp))
                SettingsCard(
                    sound = settings.sound,
                    accentEvery = settings.accentEvery,
                    volume = settings.volume,
                )
                Spacer(Modifier.height(16.dp))
            }
            ControlBar(
                state = state,
                onPlayPause = ::onPlayPause,
                onStop = { Metronome.stop(context) },
            )
        }
    }
}

@Composable
private fun Header(state: PlayState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_metronome), null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Running Metronome", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.weight(1f))
        StatusPill(state)
    }
}

@Composable
private fun StatusPill(state: PlayState) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(targetState = state, label = "status") { s ->
        val (label, color) = when (s) {
            PlayState.PLAYING -> "LIVE" to cs.primary
            PlayState.PAUSED -> "PAUSED" to cs.tertiary
            PlayState.STOPPED -> "READY" to cs.onSurfaceVariant
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).background(color, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

@Composable
private fun TempoRow(bpm: Int, beat: Beat?, state: PlayState, accentEvery: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RepeatButton(R.drawable.ic_remove, "Slower") { Metronome.adjustBpm(-1) }
        TempoDial(bpm, beat, state, accentEvery, Modifier.weight(1f))
        RepeatButton(R.drawable.ic_add, "Faster") { Metronome.adjustBpm(+1) }
    }
}

/** Circular readout: pulses on every beat, drag up/down to change the tempo. */
@Composable
private fun TempoDial(bpm: Int, beat: Beat?, state: PlayState, accentEvery: Int, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val playing = state == PlayState.PLAYING

    val pulse = remember { Animatable(0f) }
    LaunchedEffect(beat) {
        if (beat != null) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        }
    }
    val p = if (playing) pulse.value else 0f
    val flash = if (beat?.accent == true) cs.tertiary else cs.primary
    val ringColor by animateColorAsState(
        if (state == PlayState.STOPPED) cs.surfaceContainerHighest else cs.primary.copy(alpha = 0.35f),
        label = "ring",
    )
    var dragAcc by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .size(250.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { dragAcc = 0f }) { change, dy ->
                    change.consume()
                    dragAcc -= dy
                    val step = 10.dp.toPx()
                    while (dragAcc >= step) {
                        dragAcc -= step; Metronome.adjustBpm(+1)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    while (dragAcc <= -step) {
                        dragAcc += step; Metronome.adjustBpm(-1)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val r = size.minDimension / 2 - stroke - 14.dp.toPx()
            // Expanding ripple on each beat.
            if (p > 0f) {
                drawCircle(
                    color = flash.copy(alpha = 0.35f * p),
                    radius = r + stroke / 2 + (1f - p) * 14.dp.toPx(),
                    style = Stroke(width = 3.dp.toPx() * p + 1f),
                )
            }
            // Face.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(lerp(cs.surfaceContainerHigh, flash, 0.18f * p), cs.surfaceContainerLow),
                    center = Offset(size.width / 2, size.height * 0.4f),
                    radius = r * 1.3f,
                ),
                radius = r,
            )
            // Ring.
            drawCircle(
                color = lerp(ringColor, flash, p),
                radius = r,
                style = Stroke(width = stroke),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = bpm,
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically(tween(140)) { if (up) it / 3 else -it / 3 } + fadeIn(tween(140))) togetherWith
                        (slideOutVertically(tween(140)) { if (up) -it / 3 else it / 3 } + fadeOut(tween(100))) using
                        SizeTransform(clip = false)
                },
                label = "bpm",
            ) { value ->
                Text(
                    "$value",
                    style = TempoNumber,
                    color = cs.onSurface,
                    modifier = Modifier.scale(1f + 0.04f * p),
                )
            }
            Text(
                "STEPS / MIN",
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                paceZone(bpm),
                style = MaterialTheme.typography.titleMedium,
                color = cs.primary,
            )
            Spacer(Modifier.height(8.dp))
            BeatIndicator(beat = beat, accentEvery = accentEvery, active = state != PlayState.STOPPED)
        }
    }
}

/** Shows where you are in the accent pattern, or alternates L/R feet when there's no accent. */
@Composable
private fun BeatIndicator(beat: Beat?, accentEvery: Int, active: Boolean) {
    val cs = MaterialTheme.colorScheme
    val idx = beat?.index ?: -1L
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (accentEvery > 1) {
            for (i in 0 until accentEvery) {
                val on = active && idx >= 0 && (idx % accentEvery).toInt() == i
                val color = when {
                    on && i == 0 -> cs.tertiary
                    on -> cs.primary
                    else -> cs.outline
                }
                Box(Modifier.size(if (i == 0) 11.dp else 9.dp).background(color, CircleShape))
            }
        } else {
            listOf("L", "R").forEachIndexed { i, foot ->
                val on = active && idx >= 0 && (idx % 2).toInt() == i
                Text(
                    foot,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) cs.primary else cs.outline,
                )
            }
        }
    }
}

/** Round button that steps once on tap and keeps stepping while held. */
@Composable
private fun RepeatButton(icon: Int, description: String, onStep: () -> Unit) {
    val step by rememberUpdatedState(onStep)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "repeatBg",
    )
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(bg)
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    pressed = true
                    step()
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val job = scope.launch {
                        delay(400)
                        while (true) {
                            step()
                            delay(70)
                        }
                    }
                    tryAwaitRelease()
                    job.cancel()
                    pressed = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun StatsRow(state: PlayState) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }
    val beat by Metronome.beat.collectAsState()
    val secs = Metronome.elapsedMs(now) / 1000
    val time = if (secs >= 3600) "%d:%02d:%02d".format(secs / 3600, secs / 60 % 60, secs % 60)
    else "%d:%02d".format(secs / 60, secs % 60)
    val steps = beat?.let { it.index + 1 } ?: 0L

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard("TIME", time, Modifier.weight(1f))
        StatCard("STEPS", "%,d".format(steps), Modifier.weight(1f))
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PresetRow(bpm: Int) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PRESETS.forEach { p ->
            val selected = bpm == p
            val cs = MaterialTheme.colorScheme
            val bg by animateColorAsState(if (selected) cs.primary else cs.surfaceContainerHigh, label = "chip")
            val fg by animateColorAsState(if (selected) cs.onPrimary else cs.onSurface, label = "chipFg")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable {
                        Metronome.setBpm(p)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$p", style = MaterialTheme.typography.labelLarge, color = fg)
            }
        }
    }
}

@Composable
private fun TapTempoButton() {
    val tapTempo = remember { TapTempo() }
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    var lastTap by remember { mutableLongStateOf(0L) }
    var tapped by remember { mutableIntStateOf(0) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(lastTap) {
        if (lastTap == 0L) return@LaunchedEffect
        flash.snapTo(1f)
        flash.animateTo(0f, tween(300))
        delay(1700)
        tapped = 0
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(lerp(cs.surfaceContainerHigh, cs.primary.copy(alpha = 0.3f), flash.value))
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                // React on press (not release) so taps line up with your feet.
                detectTapGestures(onPress = {
                    val now = SystemClock.elapsedRealtime()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    tapped++
                    lastTap = now
                    tapTempo.tap(now)?.let(Metronome::setBpm)
                })
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_touch), null, tint = cs.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            when (tapped) {
                0 -> "Tap tempo"
                1 -> "Keep tapping…"
                else -> "Tapped $tapped times"
            },
            style = MaterialTheme.typography.titleMedium,
            color = cs.onSurface,
        )
    }
}

@Composable
private fun SettingsCard(sound: ClickSound, accentEvery: Int, volume: Float) {
    val cs = MaterialTheme.colorScheme
    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = cs.primary,
        activeContentColor = cs.onPrimary,
        activeBorderColor = cs.primary,
        inactiveContainerColor = Color.Transparent,
        inactiveContentColor = cs.onSurface,
        inactiveBorderColor = cs.outline,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cs.surfaceContainerHigh)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Setting("SOUND") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ClickSound.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = sound == s,
                        onClick = {
                            Metronome.update { it.copy(sound = s) }
                            if (Metronome.state.value != PlayState.PLAYING) Metronome.preview(s)
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, ClickSound.entries.size),
                        colors = segColors,
                        icon = {},
                    ) { Text(s.label) }
                }
            }
        }
        Setting("ACCENT EVERY") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ACCENTS.forEachIndexed { i, (n, label) ->
                    SegmentedButton(
                        selected = accentEvery == n,
                        onClick = { Metronome.update { it.copy(accentEvery = n) } },
                        shape = SegmentedButtonDefaults.itemShape(i, ACCENTS.size),
                        colors = segColors,
                        icon = {},
                    ) { Text(label) }
                }
            }
        }
        Setting("VOLUME  ${(volume * 100).roundToInt()}%") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_volume_down), null, tint = cs.onSurfaceVariant)
                Slider(
                    value = volume,
                    onValueChange = { v -> Metronome.update { it.copy(volume = v) } },
                    onValueChangeFinished = {
                        if (Metronome.state.value != PlayState.PLAYING) Metronome.preview(sound)
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(inactiveTrackColor = cs.surfaceContainerHighest),
                )
                Icon(painterResource(R.drawable.ic_volume_up), null, tint = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Setting(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun ControlBar(state: PlayState, onPlayPause: () -> Unit, onStop: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val playing = state == PlayState.PLAYING
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(cs.background)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = state != PlayState.STOPPED,
            enter = fadeIn() + expandHorizontally() + scaleIn(),
            exit = fadeOut() + shrinkHorizontally() + scaleOut(),
        ) {
            Row {
                RoundAction(R.drawable.ic_stop, "End run", 64.dp, cs.surfaceContainerHigh, cs.onSurface, onStop)
                Spacer(Modifier.width(12.dp))
            }
        }
        val bg by animateColorAsState(if (playing) cs.surfaceContainerHighest else cs.primary, label = "playBg")
        val fg by animateColorAsState(if (playing) cs.onSurface else cs.onPrimary, label = "playFg")
        Row(
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .clip(CircleShape)
                .background(bg)
                .clickable(onClick = onPlayPause),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                null, tint = fg, modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                when (state) {
                    PlayState.PLAYING -> "Pause"
                    PlayState.PAUSED -> "Resume"
                    PlayState.STOPPED -> "Start run"
                },
                fontSize = 20.sp, fontWeight = FontWeight.Bold, color = fg,
            )
        }
    }
}

@Composable
private fun RoundAction(icon: Int, description: String, size: Dp, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = fg)
    }
}

