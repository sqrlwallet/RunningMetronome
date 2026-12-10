package com.kevan.runningmetronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapTempoTest {
    @Test fun firstTapGivesNothing() {
        assertNull(TapTempo().tap(1_000))
    }

    @Test fun steadyTapsGiveTempo() {
        val t = TapTempo()
        var bpm: Int? = null
        for (i in 0 until 5) bpm = t.tap(1_000L + i * 353) // ~170 bpm
        assertEquals(170, bpm)
    }

    @Test fun longPauseResets() {
        val t = TapTempo()
        t.tap(0); t.tap(500)
        assertNull(t.tap(10_000))
        assertEquals(120, t.tap(10_500))
    }
}
