package com.kevan.runningmetronome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TapTempoEdgeTest {
    @Test fun tapsInTheSameMillisecondGiveNothing() {
        val t = TapTempo()
        t.tap(1_000)
        assertNull(t.tap(1_000))
    }

    @Test fun recoversOnTheNextTap() {
        val t = TapTempo()
        t.tap(1_000); t.tap(1_000)
        assertEquals(120, t.tap(2_000))
    }
}
