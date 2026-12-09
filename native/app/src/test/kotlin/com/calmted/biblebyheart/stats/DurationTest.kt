package com.calmted.biblebyheart.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {
    @Test
    fun underAMinuteIsWholeSecondsRoundedToTheNearest() {
        assertEquals(ShownDuration(0, 0), shownDuration(0))
        assertEquals(ShownDuration(0, 0), shownDuration(-5_000))
        assertEquals(ShownDuration(0, 44), shownDuration(44_400))
        assertEquals(ShownDuration(0, 45), shownDuration(44_500))
        assertEquals(ShownDuration(0, 59), shownDuration(59_499))
    }

    @Test
    fun aMinuteOrMoreShowsMinutesAndTheSecondsLeft() {
        assertEquals(ShownDuration(1, 0), shownDuration(59_500))
        assertEquals(ShownDuration(1, 5), shownDuration(65_000))
        assertEquals(ShownDuration(12, 10), shownDuration(12 * 60_000L + 10_000))
        assertEquals(ShownDuration(62, 5), shownDuration(3_725_000))
    }
}
