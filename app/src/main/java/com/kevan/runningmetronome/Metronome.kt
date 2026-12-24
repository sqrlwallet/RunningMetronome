package com.kevan.runningmetronome

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import com.kevan.runningmetronome.audio.ClickEngine
import com.kevan.runningmetronome.audio.ClickSound
import com.kevan.runningmetronome.audio.ClickSounds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MetronomeSettings(
    val bpm: Int = 170,
    val sound: ClickSound = ClickSound.CLICK,
    /** 0 = no accent; N = accent every Nth step. */
    val accentEvery: Int = 0,
    val volume: Float = 0.8f,
)

data class Beat(val index: Long, val accent: Boolean)

enum class PlayState { STOPPED, PLAYING, PAUSED }

/** Rough running-pace label for a cadence. */
fun paceZone(bpm: Int): String = when {
    bpm < 140 -> "Walk"
    bpm < 160 -> "Easy jog"
    bpm < 170 -> "Easy run"
    bpm < 180 -> "Steady"
    bpm < 190 -> "Tempo"
    else -> "Sprint"
}

/** App-wide metronome state, shared by the UI and [MetronomeService]. */
object Metronome {
    const val MIN_BPM = 60
    const val MAX_BPM = 240

    private val _settings = MutableStateFlow(MetronomeSettings())
    val settings: StateFlow<MetronomeSettings> = _settings.asStateFlow()

    private val _state = MutableStateFlow(PlayState.STOPPED)
    val state: StateFlow<PlayState> = _state.asStateFlow()

    /** Last audible beat (index counts across pauses), or null before the first beat of a session. */
    private val _beat = MutableStateFlow<Beat?>(null)
    val beat: StateFlow<Beat?> = _beat.asStateFlow()

    // Session clock: survives pause/resume, resets on stop.
    private var accumulatedMs = 0L
    private var resumedAt = 0L
    private var stepBase = 0L

    fun elapsedMs(now: Long = SystemClock.elapsedRealtime()): Long =
        // A caller's cached [now] can predate the latest resume; never count that as negative time.
        accumulatedMs +
            if (_state.value == PlayState.PLAYING) (now - resumedAt).coerceAtLeast(0L) else 0L

    val steps: Long get() = _beat.value?.let { it.index + 1 } ?: 0L

    private var prefs: SharedPreferences? = null
    private var engine: ClickEngine? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("metronome", Context.MODE_PRIVATE)
        prefs = p
        val d = MetronomeSettings()
        _settings.value = MetronomeSettings(
            bpm = p.getInt("bpm", d.bpm),
            sound = ClickSound.entries.getOrElse(p.getInt("sound", d.sound.ordinal)) { d.sound },
            accentEvery = p.getInt("accent", d.accentEvery),
            volume = p.getFloat("volume", d.volume),
        )
    }

    fun update(transform: (MetronomeSettings) -> MetronomeSettings) {
        val s = transform(_settings.value).let {
            it.copy(bpm = it.bpm.coerceIn(MIN_BPM, MAX_BPM), volume = it.volume.coerceIn(0f, 1f))
        }
        if (s == _settings.value) return
        _settings.value = s
        engine?.apply(s)
        prefs?.edit()
            ?.putInt("bpm", s.bpm)
            ?.putInt("sound", s.sound.ordinal)
            ?.putInt("accent", s.accentEvery)
            ?.putFloat("volume", s.volume)
            ?.apply()
    }

    fun setBpm(bpm: Int) = update { it.copy(bpm = bpm) }
    fun adjustBpm(delta: Int) = update { it.copy(bpm = it.bpm + delta) }

    fun play(context: Context) = MetronomeService.play(context)
    fun pause(context: Context) = MetronomeService.send(context, MetronomeService.ACTION_PAUSE)
    fun stop(context: Context) = MetronomeService.send(context, MetronomeService.ACTION_STOP)
    fun togglePlayPause(context: Context) =
        if (_state.value == PlayState.PLAYING) pause(context) else play(context)

    /** Plays a single click so the user can hear a sound before choosing it. */
    fun preview(sound: ClickSound, accent: Boolean = false) {
        val volume = _settings.value.volume
        Thread {
            // A preview is optional: if the device can't give us another track, stay silent
            // rather than let an exception on this thread crash the app (and a running session).
            runCatching { playOnce(sound, accent, volume) }
                .onFailure { Log.w("Metronome", "Preview failed", it) }
        }.start()
    }

    private fun playOnce(sound: ClickSound, accent: Boolean, volume: Float) {
        val pcm = ClickSounds(ClickEngine.SAMPLE_RATE).get(sound, accent)
            .map { it * volume }.toFloatArray()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(ClickEngine.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 4)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            track.play()
            Thread.sleep(pcm.size * 1000L / ClickEngine.SAMPLE_RATE + 100)
        } finally {
            track.release()
        }
    }

    /** Called by [MetronomeService] once it is in the foreground. */
    internal fun startEngine() {
        if (_state.value == PlayState.PLAYING) return
        if (_state.value == PlayState.STOPPED) {
            accumulatedMs = 0L
            stepBase = 0L
            _beat.value = null
        } else {
            stepBase = steps
        }
        resumedAt = SystemClock.elapsedRealtime()
        val base = stepBase
        engine = ClickEngine { index, accent -> _beat.value = Beat(base + index, accent) }.also {
            it.apply(_settings.value)
            it.accentOffset = base
            it.start()
        }
        _state.value = PlayState.PLAYING
    }

    internal fun pauseEngine() {
        if (_state.value != PlayState.PLAYING) return
        accumulatedMs += SystemClock.elapsedRealtime() - resumedAt
        engine?.stop()
        engine = null
        _state.value = PlayState.PAUSED
    }

    internal fun stopEngine() {
        engine?.stop()
        engine = null
        accumulatedMs = 0L
        stepBase = 0L
        _beat.value = null
        _state.value = PlayState.STOPPED
    }

    private fun ClickEngine.apply(s: MetronomeSettings) {
        bpm = s.bpm
        sound = s.sound
        accentEvery = s.accentEvery
        volume = s.volume
    }
}
