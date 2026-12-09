package com.calmted.biblebyheart.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {
    @Test
    fun underAMinuteIsWholeSecondsRoundedToTheNearest() {
        assertEquals(ShownDuration(0, 0, 0), shownDuration(0))
        assertEquals(ShownDuration(0, 0, 0), shownDuration(-5_000))
        assertEquals(ShownDuration(0, 0, 44), shownDuration(44_400))
        assertEquals(ShownDuration(0, 0, 45), shownDuration(44_500))
        assertEquals(ShownDuration(0, 0, 59), shownDuration(59_499))
    }

    @Test
    fun aMinuteOrMoreShowsMinutesAndTheSecondsLeft() {
        assertEquals(ShownDuration(0, 1, 0), shownDuration(59_500))
        assertEquals(ShownDuration(0, 1, 5), shownDuration(65_000))
        assertEquals(ShownDuration(0, 12, 10), shownDuration(12 * 60_000L + 10_000))
        assertEquals(ShownDuration(0, 59, 59), shownDuration(3_599_499))
    }

    @Test
    fun anHourOrMoreShowsHoursAndMinutesWithoutSeconds() {
        assertEquals(ShownDuration(1, 0, 0), shownDuration(3_599_500))
        assertEquals(ShownDuration(1, 2, 0), shownDuration(3_725_000))
        assertEquals(ShownDuration(2, 5, 0), shownDuration(2 * 3_600_000L + 5 * 60_000L + 29_000))
        assertEquals(ShownDuration(2, 6, 0), shownDuration(2 * 3_600_000L + 5 * 60_000L + 30_000))
        assertEquals(ShownDuration(2, 0, 0), shownDuration(2 * 3_600_000L - 20_000))
        assertEquals(ShownDuration(125, 30, 0), shownDuration(125 * 3_600_000L + 30 * 60_000L))
    }
}
