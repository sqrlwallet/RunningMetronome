package com.kevan.runningmetronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CadenceTrackerTest {

    private val tracker = CadenceTracker()

    /** Feeds [count] steps [intervalMs] apart starting at [startMs]; returns the last step's time. */
    private fun walk(count: Int, intervalMs: Long, startMs: Long = 1_000): Long {
        repeat(count) { tracker.onStep(startMs + it * intervalMs) }
        return startMs + (count - 1) * intervalMs
    }

    @Test
    fun noStepsGivesNull() {
        assertNull(tracker.cadence(1_000))
    }

    @Test
    fun warmUpNeedsSixSteps() {
        var last = walk(5, 400)
        assertNull(tracker.cadence(last))
        last += 400
        tracker.onStep(last)
        assertEquals(150, tracker.cadence(last))
    }

    @Test
    fun steadyRate() {
        var last = 0L
        for (i in 0 until 40) {
            last = 1_000 + Math.round(i * 60_000.0 / 170)
            tracker.onStep(last)
        }
        assertEquals(170, tracker.cadence(last))
    }

    @Test
    fun staleAfterThreeSecondsWithoutAStep() {
        val last = walk(10, 400)
        assertEquals(150, tracker.cadence(last + 2_999))
        assertNull(tracker.cadence(last + 3_000))
    }

    @Test
    fun windowSlidesToTheNewRate() {
        val changeAt = walk(30, 500)
        assertEquals(120, tracker.cadence(changeAt))
        val last = walk(31, 333, startMs = changeAt + 333)
        assertEquals(180, tracker.cadence(last))
    }

    @Test
    fun stepsOlderThanTheWindowDoNotCount() {
        val small = CadenceTracker(windowMs = 2_000, minSteps = 6, staleMs = 3_000)
        for (i in 0..5) small.onStep(1_000 + i * 400L)
        assertEquals(150, small.cadence(3_000))
        assertNull(small.cadence(3_001))
    }

    @Test
    fun afterAPauseItWarmsUpAgain() {
        val stopped = walk(20, 400)
        val resumed = stopped + 4_000
        walk(5, 400, startMs = resumed)
        assertNull(tracker.cadence(resumed + 1_600))
        tracker.onStep(resumed + 2_000)
        assertEquals(150, tracker.cadence(resumed + 2_000))
    }

    @Test
    fun resetForgetsSteps() {
        val last = walk(10, 400)
        tracker.reset()
        assertNull(tracker.cadence(last))
        // Earlier timestamps are accepted again after a reset.
        assertEquals(150, tracker.cadence(walk(6, 400, startMs = 0)))
    }

    @Test
    fun jitterAveragesOut() {
        val jitter = longArrayOf(0, 30, -25, 15, -30, 20)
        var last = 0L
        for (i in 0 until 31) {
            last = 1_000 + i * 353L + jitter[i % jitter.size]
            tracker.onStep(last)
        }
        assertEquals(170, tracker.cadence(last))
    }

    @Test
    fun batchedDeliveryUsesEventTimes() {
        // All six arrive together, after the fact; only their timestamps matter.
        walk(6, 400)
        assertEquals(150, tracker.cadence(4_500))
    }

    @Test
    fun duplicateAndOutOfOrderTimestampsAreIgnored() {
        for (i in 0..4) {
            tracker.onStep(1_000 + i * 400L)
            tracker.onStep(1_000 + i * 400L)
        }
        tracker.onStep(1_200)
        assertNull(tracker.cadence(2_600))
        tracker.onStep(3_000)
        assertEquals(150, tracker.cadence(3_000))
    }

    @Test
    fun aMissedStepDoesNotLowerTheReading() {
        var last = 0L
        for (i in 0 until 30) {
            if (i == 20) continue
            last = 1_000 + i * 353L
            tracker.onStep(last)
        }
        assertEquals(170, tracker.cadence(last))
    }
}
