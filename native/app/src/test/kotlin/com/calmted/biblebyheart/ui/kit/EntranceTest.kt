package com.calmted.biblebyheart.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EntranceTest {
    @Test
    fun barsStartEmptyAndEndWhole() {
        for (i in 0 until 7) {
            assertEquals(0f, Entrance.grown(0f, i, 7), 0f)
            assertEquals(1f, Entrance.grown(1f, i, 7), 0f)
        }
    }

    @Test
    fun eachBarIsBehindTheOneBeforeItWhileGrowing() {
        val shown = 0.4f
        for (i in 1 until 7) {
            assertTrue("bar $i", Entrance.grown(shown, i, 7) < Entrance.grown(shown, i - 1, 7))
        }
    }

    @Test
    fun aBarNeverShrinksAsTheGrowthGoesOn() {
        for (i in 0 until 7) {
            var last = 0f
            for (step in 0..100) {
                val grown = Entrance.grown(step / 100f, i, 7)
                assertTrue(grown >= last)
                last = grown
            }
        }
    }

    @Test
    fun aSpringPassingItsEndDoesNotGrowABarPastWhole() {
        assertEquals(1f, Entrance.grown(1.08f, 0, 7), 0f)
    }

    @Test
    fun aLoneBarGrowsWithTheWhole() {
        assertEquals(0.5f, Entrance.grown(0.5f / 1.6f, 0, 1), 0.0001f)
        assertEquals(1f, Entrance.grown(1f, 0, 1), 0f)
    }
}
