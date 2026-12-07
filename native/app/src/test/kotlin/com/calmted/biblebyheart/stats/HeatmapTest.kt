package com.calmted.biblebyheart.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class HeatmapTest {
    @Test
    fun aDayNotTrainedHasNoTone() {
        assertEquals(0, Heatmap.tone(0, 20))
        assertEquals(0, Heatmap.tone(0, 0))
    }

    @Test
    fun theBiggestDayIsTheDeepestAndEveryTrainedDayIsVisible() {
        assertEquals(Heatmap.TONES, Heatmap.tone(20, 20))
        assertEquals(1, Heatmap.tone(1, 20))
    }

    @Test
    fun theToneFollowsTheShareOfTheBiggestDay() {
        assertEquals(1, Heatmap.tone(5, 20))
        assertEquals(2, Heatmap.tone(6, 20))
        assertEquals(2, Heatmap.tone(10, 20))
        assertEquals(3, Heatmap.tone(11, 20))
        assertEquals(4, Heatmap.tone(16, 20))
    }

    @Test
    fun timeIsHoursAndTheMinutesLeftToTheNearestMinute() {
        assertEquals(0L to 0L, hoursAndMinutes(0))
        assertEquals(0L to 0L, hoursAndMinutes(-90_000))
        assertEquals(0L to 18L, hoursAndMinutes(18 * 60_000L + 29_999))
        assertEquals(0L to 19L, hoursAndMinutes(18 * 60_000L + 30_000))
        assertEquals(14L to 20L, hoursAndMinutes((14 * 60 + 20) * 60_000L))
        assertEquals(1L to 0L, hoursAndMinutes(59 * 60_000L + 45_000))
    }
}
