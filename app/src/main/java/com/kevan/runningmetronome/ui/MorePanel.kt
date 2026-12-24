package com.kevan.runningmetronome.ui

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevan.runningmetronome.Metronome
import com.kevan.runningmetronome.MetronomeSettings
import com.kevan.runningmetronome.PlayState
import com.kevan.runningmetronome.TapTempo
import com.kevan.runningmetronome.audio.ClickSound
import com.kevan.runningmetronome.ui.theme.Ink
import com.kevan.runningmetronome.ui.theme.Lime
import com.kevan.runningmetronome.ui.theme.Olive
import com.kevan.runningmetronome.ui.theme.Paper
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val PRESETS = listOf(150, 160, 170, 175, 180, 190)
private val ACCENTS = listOf(0, 2, 3, 4)

/** Presets, tap tempo and sound settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorePanel(settings: MetronomeSettings, onDismiss: () -> Unit) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Ink,
        contentColor = Paper,
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = false,
            isAppearanceLightNavigationBars = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Section("Beat: ${settings.bpm}") {
                Choices(
                    options = PRESETS,
                    columns = if (largeText) 2 else 3,
                    selected = settings.bpm,
                    label = { "$it" },
                    onSelect = Metronome::setBpm,
                )
                TapTempoButton()
            }
            Section("Sound") {
                Choices(
                    options = ClickSound.entries,
                    columns = if (largeText) 2 else 4,
                    selected = settings.sound,
                    label = { it.label },
                    onSelect = { sound ->
                        Metronome.update { it.copy(sound = sound) }
                        if (Metronome.state.value != PlayState.PLAYING) Metronome.preview(sound)
                    },
                )
            }
            Section("Accent every") {
                Choices(
                    options = ACCENTS,
                    columns = if (largeText) 2 else 4,
                    selected = settings.accentEvery,
                    label = { if (it == 0) "Off" else "$it" },
                    onSelect = { n -> Metronome.update { it.copy(accentEvery = n) } },
                )
            }
            Section("Volume ${(settings.volume * 100).roundToInt()}%") {
                Slider(
                    value = settings.volume,
                    onValueChange = { v -> Metronome.update { it.copy(volume = v) } },
                    onValueChangeFinished = {
                        if (Metronome.state.value != PlayState.PLAYING) {
                            Metronome.preview(Metronome.settings.value.sound)
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "Volume" },
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

/** A grid of single-choice pills that wraps its labels instead of clipping them. */
@Composable
private fun <T> Choices(
    options: List<T>,
    columns: Int,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    val isSelected = option == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Lime else Ink)
                            .border(2.dp, if (isSelected) Lime else Olive, CircleShape)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelect(option) },
                            )
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label(option),
                            color = if (isSelected) Ink else Paper,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TapTempoButton() {
    val tapTempo = remember { TapTempo() }
    val haptic = LocalHapticFeedback.current
    var lastTap by remember { mutableLongStateOf(0L) }
    var tapped by remember { mutableIntStateOf(0) }
    LaunchedEffect(lastTap) {
        if (lastTap == 0L) return@LaunchedEffect
        delay(2000)
        tapped = 0
    }
    OutlinedButton(
        onClick = {
            val now = SystemClock.elapsedRealtime()
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            tapped++
            lastTap = now
            tapTempo.tap(now)?.let(Metronome::setBpm)
        },
        border = BorderStroke(2.dp, Lime),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Text(
            when (tapped) {
                0 -> "Tap tempo"
                1 -> "Keep tapping…"
                else -> "Tapped $tapped times"
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
