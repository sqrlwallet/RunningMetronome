package com.kevan.runningmetronome

import kotlin.math.roundToInt

/**
 * Turns step times into steps per minute over the last [windowMs].
 *
 * Times are milliseconds on any one monotonic clock. Only the step times matter, not when they
 * are delivered, so late or batched events are fine. Not thread-safe.
 */
class CadenceTracker(
    private val windowMs: Long = 10_000,
    private val minSteps: Int = 6,
    private val staleMs: Long = 3_000,
) {
    private val steps = ArrayDeque<Long>()

    fun onStep(atMs: Long) {
        val last = steps.lastOrNull()
        if (last != null) {
            // Duplicate or out-of-order event.
            if (atMs <= last) return
            // The runner stopped: the pause must not count as one long step.
            if (atMs - last >= staleMs) steps.clear()
        }
        steps.addLast(atMs)
        while (steps.first() < atMs - windowMs) steps.removeFirst()
    }

    /** Steps per minute at [nowMs], or null while warming up or after the steps have stopped. */
    fun cadence(nowMs: Long): Int? {
        val last = steps.lastOrNull() ?: return null
        if (nowMs - last >= staleMs) return null
        val start = steps.indexOfFirst { it >= nowMs - windowMs }
        if (start < 0) return null
        val count = steps.size - start
        if (count < minSteps || count < 2) return null
        val intervals = (start + 1 until steps.size).map { steps[it] - steps[it - 1] }
        // A gap of about two or three typical steps means the sensor missed some: count them.
        val typical = intervals.sorted()[intervals.size / 2].toDouble()
        val stepsTaken = intervals.sumOf { (it / typical).roundToInt().coerceAtLeast(1) }
        return (stepsTaken * 60_000.0 / (last - steps[start])).roundToInt()
    }

    fun reset() {
        steps.clear()
    }
}
