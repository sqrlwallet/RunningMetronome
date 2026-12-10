package com.kevan.runningmetronome.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class ClickSound(val label: String) {
    CLICK("Click"),
    BEEP("Beep"),
    WOOD("Wood"),
    COWBELL("Bell"),
}

/** Synthesises short mono float PCM buffers for each click sound (no audio assets needed). */
class ClickSounds(private val sampleRate: Int) {
    private val cache = HashMap<Pair<ClickSound, Boolean>, FloatArray>()

    fun get(sound: ClickSound, accent: Boolean): FloatArray =
        cache.getOrPut(sound to accent) { synth(sound, accent) }

    private fun synth(sound: ClickSound, accent: Boolean): FloatArray {
        val out = when (sound) {
            ClickSound.CLICK -> render(0.030) { t ->
                val f = if (accent) 2800.0 else 2000.0
                sin(2 * PI * f * t) * exp(-t / 0.004)
            }
            ClickSound.BEEP -> render(0.070) { t ->
                val f = if (accent) 1320.0 else 880.0
                val attack = min(1.0, t / 0.002)
                val release = min(1.0, (0.070 - t) / 0.015)
                sin(2 * PI * f * t) * attack * max(0.0, release)
            }
            ClickSound.WOOD -> render(0.050) { t ->
                val f = if (accent) 1200.0 else 800.0
                (sin(2 * PI * f * t) + 0.4 * sin(2 * PI * f * 2.76 * t)) * exp(-t / 0.009)
            }
            ClickSound.COWBELL -> render(0.120) { t ->
                val k = if (accent) 1.25 else 1.0
                (square(540.0 * k, t) + square(800.0 * k, t)) * exp(-t / 0.035)
            }
        }
        normalize(out, if (accent) 1.0f else 0.75f)
        return out
    }

    private inline fun render(seconds: Double, fn: (Double) -> Double): FloatArray {
        val n = (seconds * sampleRate).toInt()
        return FloatArray(n) { i -> fn(i.toDouble() / sampleRate).toFloat() }
    }

    private fun square(f: Double, t: Double): Double {
        // Softened square wave (first 3 odd harmonics) to avoid harsh aliasing.
        val w = 2 * PI * f * t
        return sin(w) + sin(3 * w) / 3 + sin(5 * w) / 5
    }

    private fun normalize(buf: FloatArray, peak: Float) {
        var m = 0f
        for (s in buf) m = max(m, kotlin.math.abs(s))
        if (m == 0f) return
        val g = peak / m
        for (i in buf.indices) buf[i] *= g
    }
}
