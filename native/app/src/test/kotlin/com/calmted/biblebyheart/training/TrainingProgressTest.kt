package com.calmted.biblebyheart.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingProgressTest {
    @Test
    fun theBarIsEmptyAtTheStartAndFullAtTheEnd() {
        assertEquals(0f, TrainingProgress.barFill(0, 20), 0f)
        assertEquals(1f, TrainingProgress.barFill(20, 20), 0f)
        assertEquals(0f, TrainingProgress.barFill(0, 0), 0f)
    }

    @Test
    fun theBarFillsFasterAtTheStartThanLater() {
        val total = 20
        val fills = (0..total).map { TrainingProgress.barFill(it, total) }
        val steps = fills.zipWithNext { a, b -> b - a }
        assertTrue(steps.all { it > 0f })
        assertTrue(steps.zipWithNext().all { (a, b) -> b < a })
        assertTrue(TrainingProgress.barFill(10, total) > 0.5f)
    }

    @Test
    fun aTapLandsOnTheNearestDotWithinReach() {
        val lefts = intArrayOf(0, 20, 40)
        val widths = intArrayOf(10, 30, 10)
        assertEquals(0, TrainingProgress.dotAt(3f, lefts, widths, 12f))
        assertEquals(1, TrainingProgress.dotAt(30f, lefts, widths, 12f))
        assertEquals(2, TrainingProgress.dotAt(52f, lefts, widths, 12f))
        assertNull(TrainingProgress.dotAt(70f, lefts, widths, 12f))
        assertNull(TrainingProgress.dotAt(5f, IntArray(0), IntArray(0), 12f))
    }

    @Test
    fun onlyTheTestLookedBackAtIsWideWhileLookingBack() {
        assertEquals(3, TrainingProgress.wideDot(done = 3, looking = null))
        assertEquals(1, TrainingProgress.wideDot(done = 3, looking = 1))
    }

    @Test
    fun aDotEasesBetweenItsSizesInWholePixels() {
        assertEquals(8, TrainingProgress.between(8, 22, 0f))
        assertEquals(15, TrainingProgress.between(8, 22, 0.5f))
        assertEquals(22, TrainingProgress.between(8, 22, 1f))
        assertEquals(22, TrainingProgress.between(22, 8, 0f))
    }
}
