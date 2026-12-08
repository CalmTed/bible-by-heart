package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Test

class TapArtworkViewProgressTest {
    private val start = 5_000_000_000L

    @Test
    fun aPlayStartsAtNothingAndReachesTheEndAfterItsDuration() {
        assertEquals(0f, TapArtworkView.progressAt(start, start, 1_300), 0f)
        assertEquals(1f, TapArtworkView.progressAt(start, start + 1_300 * 1_000_000L, 1_300), 0f)
    }

    @Test
    fun halfwayThroughTheDurationIsHalfway() {
        assertEquals(0.5f, TapArtworkView.progressAt(start, start + 650 * 1_000_000L, 1_300), 0.0001f)
    }

    @Test
    fun aFrameBeforeTheStartOrPastTheEndStaysInRange() {
        assertEquals(0f, TapArtworkView.progressAt(start, start - 100 * 1_000_000L, 1_300), 0f)
        assertEquals(1f, TapArtworkView.progressAt(start, start + 9_000 * 1_000_000L, 1_300), 0f)
    }
}
