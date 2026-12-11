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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import com.kevan.runningmetronome.Beat
import com.kevan.runningmetronome.HealthConnectStatus
import com.kevan.runningmetronome.HealthConnectSteps
import com.kevan.runningmetronome.HealthStepsState
import com.kevan.runningmetronome.Metronome
import com.kevan.runningmetronome.PlayState
import com.kevan.runningmetronome.R
import com.kevan.runningmetronome.TapTempo
import com.kevan.runningmetronome.audio.ClickSound
import com.kevan.runningmetronome.paceZone
import com.kevan.runningmetronome.ui.theme.GalaxyBlack
import com.kevan.runningmetronome.ui.theme.Starlight
import com.kevan.runningmetronome.ui.theme.StatNumber
import com.kevan.runningmetronome.ui.theme.TempoNumber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PRESETS = listOf(150, 160, 170, 175, 180, 190)
private val ACCENTS = listOf(0 to "Off", 2 to "2", 3 to "3", 4 to "4")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetronomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by Metronome.settings.collectAsState()
    val state by Metronome.state.collectAsState()
    val beat by Metronome.beat.collectAsState()
    val healthState by HealthConnectSteps.state.collectAsState()
    var showAudioSheet by remember { mutableStateOf(false) }

    val notifPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { Metronome.play(context) }

    val healthPermission = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch { HealthConnectSteps.refresh(context, Metronome.elapsedMs()) }
    }

    LaunchedEffect(state) {
        HealthConnectSteps.refresh(context, Metronome.elapsedMs())
        while (state == PlayState.PLAYING) {
            delay(3000)
            HealthConnectSteps.refresh(context, Metronome.elapsedMs())
        }
    }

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

    fun onConnectHealth() {
        when (healthState.status) {
            HealthConnectStatus.AVAILABLE -> healthPermission.launch(HealthConnectSteps.PERMISSIONS)
            HealthConnectStatus.UPDATE_REQUIRED -> {
                runCatching { context.startActivity(HealthConnectSteps.installOrUpdateIntent()) }
            }
            HealthConnectStatus.UNAVAILABLE -> Unit
        }
    }

    Surface(color = GalaxyBlack, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            GalaxyBackdrop()
            Column(Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .statusBarsPadding(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = maxHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TempoRow(
                                bpm = settings.bpm,
                                beat = beat,
                                state = state,
                            )
                            Spacer(Modifier.height(14.dp))
                            BeatDots(
                                beat = beat,
                                accentEvery = settings.accentEvery,
                                active = state != PlayState.STOPPED,
                            )
                        }
                        StatsStrip(state = state, healthState = healthState)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PresetRow(bpm = settings.bpm)
                            TapTempoButton()
                            AudioSummaryRow(
                                sound = settings.sound,
                                accentEvery = settings.accentEvery,
                                volume = settings.volume,
                                onClick = { showAudioSheet = true },
                            )
                            if (!healthState.hasPermission && healthState.status != HealthConnectStatus.UNAVAILABLE) {
                                HealthConnectBanner(
                                    needsUpdate = healthState.status == HealthConnectStatus.UPDATE_REQUIRED,
                                    onClick = ::onConnectHealth,
                                )
                            }
                        }
                    }
                }
                ControlBar(
                    state = state,
                    onPlayPause = ::onPlayPause,
                    onStop = { Metronome.stop(context) },
                )
            }
        }
    }

    if (showAudioSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            AudioSettingsSheetContent(
                sound = settings.sound,
                accentEvery = settings.accentEvery,
                volume = settings.volume,
            )
        }
    }
}

@Composable
private fun GalaxyBackdrop() {
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.bg_galaxy_nebula),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Seamless vignette into pure OLED black at bottom for the control bar.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1.0f to GalaxyBlack,
                    )
                ),
        )
    }
}

@Composable
private fun TempoRow(bpm: Int, beat: Beat?, state: PlayState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RepeatButton(R.drawable.ic_remove, "Slower") { Metronome.adjustBpm(-1) }
        TempoDial(bpm, beat, state, Modifier.weight(1f))
        RepeatButton(R.drawable.ic_add, "Faster") { Metronome.adjustBpm(+1) }
    }
}

/** Circular readout: pulses on every beat, drag up/down to change the tempo. */
@Composable
private fun TempoDial(bpm: Int, beat: Beat?, state: PlayState, modifier: Modifier) {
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
    val baseRingColor by animateColorAsState(
        if (state == PlayState.STOPPED) Color(0xFF1E2230) else cs.primary.copy(alpha = 0.35f),
        label = "ring",
    )
    var dragAcc by remember { mutableFloatStateOf(0f) }

    val bpmFraction = ((bpm - Metronome.MIN_BPM).toFloat() / (Metronome.MAX_BPM - Metronome.MIN_BPM))
        .coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .size(264.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { dragAcc = 0f }) { change, dy ->
                    change.consume()
                    dragAcc -= dy
                    val step = 10.dp.toPx()
                    while (dragAcc >= step) {
                        dragAcc -= step
                        Metronome.adjustBpm(+1)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    while (dragAcc <= -step) {
                        dragAcc += step
                        Metronome.adjustBpm(-1)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val tickOuter = size.minDimension / 2 - 2.dp.toPx()
            val r = tickOuter - 15.dp.toPx()
            val cx = size.width / 2
            val cy = size.height / 2

            val tickCount = 48
            val activeTicks = (bpmFraction * tickCount).roundToInt()
            for (i in 0..tickCount) {
                val angleDeg = 135f + (270f * i / tickCount)
                val rad = angleDeg * (PI / 180.0)
                val isMajor = i % 8 == 0
                val len = if (isMajor) 5.5.dp.toPx() else 2.5.dp.toPx()
                val startR = tickOuter - len
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val tickColor = if (i <= activeTicks) {
                    cs.primary.copy(alpha = if (isMajor) 0.9f else 0.45f)
                } else {
                    Starlight.copy(alpha = if (isMajor) 0.20f else 0.08f)
                }
                drawLine(
                    color = tickColor,
                    start = Offset(cx + startR * cosA, cy + startR * sinA),
                    end = Offset(cx + tickOuter * cosA, cy + tickOuter * sinA),
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            if (p > 0f) {
                drawCircle(
                    color = flash.copy(alpha = 0.40f * p),
                    radius = r + (1f - p) * 14.dp.toPx(),
                    style = Stroke(width = 2.dp.toPx() * p + 0.5f),
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(Color(0xFF0C0E15), flash, 0.22f * p),
                        Color(0xFF05060A),
                    ),
                    center = Offset(cx, size.height * 0.32f),
                    radius = r * 1.25f,
                ),
                radius = r,
            )

            drawCircle(
                color = lerp(baseRingColor, flash, p * 0.85f),
                radius = r,
                style = Stroke(width = 2.5.dp.toPx()),
            )

            drawArc(
                color = lerp(cs.primary, flash, p),
                startAngle = 135f,
                sweepAngle = 270f * bpmFraction,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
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
                    modifier = Modifier.scale(1f + 0.03f * p),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = cs.onSurfaceVariant)) {
                        append("SPM  ·  ")
                    }
                    withStyle(SpanStyle(color = cs.primary, fontWeight = FontWeight.SemiBold)) {
                        append(paceZone(bpm).uppercase())
                    }
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/** Minimal orbital beat dots below the dial. */
@Composable
private fun BeatDots(beat: Beat?, accentEvery: Int, active: Boolean) {
    val cs = MaterialTheme.colorScheme
    val idx = beat?.index ?: -1L
    val count = if (accentEvery > 1) accentEvery else 2
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until count) {
            val on = active && idx >= 0 && (idx % count).toInt() == i
            val isAccentDot = accentEvery > 1 && i == 0
            val color by animateColorAsState(
                when {
                    on && isAccentDot -> cs.tertiary
                    on -> cs.primary
                    else -> Color(0xFF262A36)
                },
                animationSpec = tween(90),
                label = "beatDot",
            )
            Box(
                modifier = Modifier
                    .size(if (isAccentDot) 9.dp else 7.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/** Round button that steps once on tap and keeps stepping while held. */
@Composable
private fun RepeatButton(icon: Int, description: String, onStep: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val step by rememberUpdatedState(onStep)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        if (pressed) cs.primary.copy(alpha = 0.18f) else cs.surfaceContainerLow,
        label = "repeatBg",
    )
    val border by animateColorAsState(
        if (pressed) cs.primary.copy(alpha = 0.6f) else cs.outline,
        label = "repeatBorder",
    )
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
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
        Icon(painterResource(icon), description, tint = cs.onSurface, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun StatsStrip(state: PlayState, healthState: HealthStepsState) {
    val cs = MaterialTheme.colorScheme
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

    val beatSteps = beat?.let { it.index + 1 } ?: 0L
    val showHealth = healthState.hasPermission
    val stepsValue = if (showHealth) {
        if (state == PlayState.STOPPED) healthState.todaySteps else healthState.sessionSteps
    } else {
        beatSteps
    }
    val stepsLabel = when {
        showHealth && state == PlayState.STOPPED -> "TODAY"
        showHealth -> "STEPS"
        else -> "STEPS"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cs.surfaceContainerLowest)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(20.dp))
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatColumn("TIME", time, Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(32.dp).background(cs.outlineVariant))
        StatColumn(stepsLabel, "%,d".format(stepsValue), Modifier.weight(1f))
        if (showHealth) {
            Box(Modifier.width(1.dp).height(32.dp).background(cs.outlineVariant))
            StatColumn(
                "ACTUAL SPM",
                healthState.actualCadenceSpm?.toString() ?: "—",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(value, style = StatNumber, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PresetRow(bpm: Int) {
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PRESETS.forEach { p ->
            val selected = bpm == p
            val bg by animateColorAsState(if (selected) cs.primary else cs.surfaceContainerLowest, label = "chip")
            val fg by animateColorAsState(if (selected) cs.onPrimary else cs.onSurface, label = "chipFg")
            val border by animateColorAsState(if (selected) cs.primary else cs.outlineVariant, label = "chipBorder")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(bg)
                    .border(1.dp, border, CircleShape)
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
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(lerp(cs.surfaceContainerLowest, cs.primary.copy(alpha = 0.20f), flash.value))
            .border(1.dp, lerp(cs.outlineVariant, cs.primary, flash.value), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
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
        Icon(painterResource(R.drawable.ic_touch), null, tint = cs.primary, modifier = Modifier.size(18.dp))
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
private fun AudioSummaryRow(
    sound: ClickSound,
    accentEvery: Int,
    volume: Float,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val accentSummary = if (accentEvery > 1) "Accent ${accentEvery}x" else "No accent"
    val volSummary = "${(volume * 100).roundToInt()}%"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerLowest)
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_tune),
            contentDescription = "Sound & beat settings",
            tint = cs.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text("Sound & beat", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
        Spacer(Modifier.weight(1f))
        Text(
            "${sound.label} · $accentSummary · $volSummary",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun HealthConnectBanner(needsUpdate: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cs.primary.copy(alpha = 0.08f))
            .border(1.dp, cs.primary.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_health),
            contentDescription = null,
            tint = cs.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            if (needsUpdate) "Install Health Connect" else "Connect Health Connect",
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Text(
            "Actual steps & SPM",
            style = MaterialTheme.typography.bodySmall,
            color = cs.primary,
        )
    }
}

@Composable
private fun AudioSettingsSheetContent(sound: ClickSound, accentEvery: Int, volume: Float) {
    val cs = MaterialTheme.colorScheme
    val segColors = SegmentedButtonDefaults.colors(
        activeContainerColor = cs.primary,
        activeContentColor = cs.onPrimary,
        activeBorderColor = cs.primary,
        inactiveContainerColor = cs.surfaceContainerLowest,
        inactiveContentColor = cs.onSurface,
        inactiveBorderColor = cs.outlineVariant,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Sound & beat", style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
        HorizontalDivider(color = cs.outlineVariant)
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
                    colors = SliderDefaults.colors(inactiveTrackColor = cs.surfaceContainerHigh),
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
                RoundAction(
                    icon = R.drawable.ic_stop,
                    description = "End run",
                    size = 58.dp,
                    bg = cs.surfaceContainerLow,
                    fg = cs.onSurface,
                    border = cs.outline,
                    onClick = onStop,
                )
                Spacer(Modifier.width(12.dp))
            }
        }
        val bg by animateColorAsState(if (playing) cs.surfaceContainerLow else cs.primary, label = "playBg")
        val fg by animateColorAsState(if (playing) cs.onSurface else cs.onPrimary, label = "playFg")
        val border by animateColorAsState(if (playing) cs.outline else cs.primary, label = "playBorder")
        Row(
            modifier = Modifier
                .weight(1f)
                .height(58.dp)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, border, CircleShape)
                .clickable(onClick = onPlayPause),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                null, tint = fg, modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                when (state) {
                    PlayState.PLAYING -> "Pause"
                    PlayState.PAUSED -> "Resume"
                    PlayState.STOPPED -> "Start run"
                },
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = fg,
            )
        }
    }
}

@Composable
private fun RoundAction(
    icon: Int,
    description: String,
    size: Dp,
    bg: Color,
    fg: Color,
    border: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = fg)
    }
}
