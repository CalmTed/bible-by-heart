package com.calmted.biblebyheart.ui.motion

import com.calmted.biblebyheart.ui.theme.Motion
import org.junit.Assert.assertEquals
import org.junit.Test

class ArrivalTest {
    private var nowMs = 5_000L
    private val arrival = Arrival { nowMs * 1_000_000 }

    @Test
    fun `a view on the display for the first time waits for nothing`() {
        assertEquals(0L, arrival.waitMs)
        arrival.arrived()
        assertEquals(0L, arrival.waitMs)
    }

    @Test
    fun `a view that came back waits until its screen rests`() {
        arrival.arrived()
        nowMs += 60_000
        arrival.arrived()
        assertEquals(Motion.AFTER_ENTER_MS, arrival.waitMs)
        nowMs += 100
        assertEquals(Motion.AFTER_ENTER_MS - 100, arrival.waitMs)
        nowMs += Motion.AFTER_ENTER_MS
        assertEquals(0L, arrival.waitMs)
    }
}
