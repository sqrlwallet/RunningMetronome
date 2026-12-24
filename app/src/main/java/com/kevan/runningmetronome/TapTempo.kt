package com.kevan.runningmetronome

/** Turns a series of taps (timestamps in ms) into a BPM, averaging the last few intervals. */
class TapTempo(private val maxTaps: Int = 6, private val resetAfterMs: Long = 2_000) {
    private val taps = ArrayDeque<Long>()

    /** Records a tap and returns the estimated BPM, or null if there aren't enough taps yet. */
    fun tap(nowMs: Long): Int? {
        if (taps.isNotEmpty() && nowMs - taps.last() > resetAfterMs) taps.clear()
        taps.addLast(nowMs)
        while (taps.size > maxTaps) taps.removeFirst()
        if (taps.size < 2) return null
        val avgInterval = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
        // Taps in the same millisecond would divide by zero and come out as a negative tempo.
        if (avgInterval <= 0) return null
        return Math.round(60_000.0 / avgInterval).toInt()
    }
}
