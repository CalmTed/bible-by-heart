package com.calmted.biblebyheart.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeRowTest {
    private fun settle(at: Float, velocity: Float = 0f) = SwipeRow.settle(at, velocity, leftWidth = 200f, rightWidth = 100f)

    @Test
    fun aRowLetGoPastHalfAnActionOpensOnThatSide() {
        assertEquals(200f, settle(120f))
        assertEquals(-100f, settle(-60f))
        assertEquals(200f, settle(400f))
    }

    @Test
    fun aRowLetGoShortOfHalfAnActionCloses() {
        assertEquals(0f, settle(90f))
        assertEquals(0f, settle(-40f))
        assertEquals(0f, settle(0f, velocity = 5000f))
    }

    @Test
    fun aFlickCarriesTheRowOpenOrShut() {
        assertEquals(200f, settle(40f, velocity = 1000f))
        assertEquals(0f, settle(180f, velocity = -1000f))
        assertEquals(-100f, settle(-20f, velocity = -500f))
    }
}
