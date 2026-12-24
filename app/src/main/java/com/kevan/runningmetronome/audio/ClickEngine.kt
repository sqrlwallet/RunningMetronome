package com.kevan.runningmetronome.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * Sample-accurate metronome: clicks are mixed into a continuous PCM stream, so tempo is
 * driven by the audio clock rather than by timers (no drift, no jitter with the screen off).
 * Uses USAGE_MEDIA without requesting audio focus, so it plays alongside the user's music.
 */
class ClickEngine(
    /** Called on the main thread when beat [index] actually becomes audible. */
    private val onBeat: (index: Long, accent: Boolean) -> Unit,
) {
    @Volatile var bpm: Int = 170
    @Volatile var sound: ClickSound = ClickSound.CLICK
    @Volatile var accentEvery: Int = 0
    @Volatile var volume: Float = 0.8f
    /** Steps already played this session, so the accent pattern continues after a pause. */
    @Volatile var accentOffset: Long = 0L

    @Volatile private var running = false
    private var thread: Thread? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun start() {
        if (running) return
        running = true
        thread = Thread(::loop, "metronome-audio").also { it.start() }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val sounds = ClickSounds(SAMPLE_RATE)
        var beatIndex = 0L
        // If the track dies (audio server restart, failed routing change) build a new one
        // instead of spinning on write errors or crashing.
        while (running) {
            try {
                beatIndex = stream(sounds, beatIndex)
            } catch (e: RuntimeException) {
                Log.w("ClickEngine", "Audio output failed", e)
            }
            if (running) SystemClock.sleep(RETRY_MS)
        }
    }

    /** Plays until [stop] or a write error. Returns the index of the next beat. */
    private fun stream(sounds: ClickSounds, firstBeat: Long): Long {
        val sampleRate = SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        val chunk = FloatArray(sampleRate / 100) // 10 ms
        var framesWritten = 0L
        var framesUntilBeat = 0.0
        var beatIndex = firstBeat
        var current: FloatArray? = null
        var pos = 0

        try {
            track.play()
            while (running) {
                val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                val vol = volume
                for (i in chunk.indices) {
                    if (framesUntilBeat <= 0.0) {
                        val every = accentEvery
                        val accent = every > 1 && (beatIndex + accentOffset) % every == 0L
                        current = sounds.get(sound, accent)
                        pos = 0
                        // Fire the UI callback when this frame is actually played, not when written.
                        val delayMs = ((framesWritten + i - head) * 1000 / sampleRate).coerceAtLeast(0)
                        val idx = beatIndex
                        mainHandler.postDelayed({ if (running) onBeat(idx, accent) }, delayMs)
                        beatIndex++
                        framesUntilBeat += sampleRate * 60.0 / bpm
                    }
                    framesUntilBeat -= 1.0
                    val c = current
                    if (c != null) {
                        chunk[i] = c[pos++] * vol
                        if (pos >= c.size) current = null
                    } else {
                        chunk[i] = 0f
                    }
                }
                val written = track.write(chunk, 0, chunk.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) {
                    Log.w("ClickEngine", "AudioTrack write error $written")
                    break
                }
                framesWritten += chunk.size
            }
        } finally {
            track.pause()
            track.flush()
            track.release()
        }
        return beatIndex
    }

    companion object {
        const val SAMPLE_RATE = 48_000
        private const val RETRY_MS = 200L
    }
}
