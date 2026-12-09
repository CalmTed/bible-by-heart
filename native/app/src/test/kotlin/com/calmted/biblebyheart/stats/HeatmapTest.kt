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
}
