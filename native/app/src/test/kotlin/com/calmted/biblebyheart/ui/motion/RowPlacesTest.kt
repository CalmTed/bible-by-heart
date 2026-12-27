package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RowPlacesTest {
    /** Five rows of 100 pixels in a list 300 high, scrolled so b, c and d are in sight. */
    private val places = RowPlaces(listOf("a", "b", "c", "d", "e"), mapOf("b" to 0f, "c" to 100f, "d" to 200f), height = 300f)

    @Test
    fun `a row in sight starts where it stood`() {
        assertEquals(200f, places.offset("d", top = 0f, rowHeight = 100f))
        assertEquals(-100f, places.offset("b", top = 100f, rowHeight = 100f))
        assertEquals(0f, places.offset("c", top = 100f, rowHeight = 100f))
    }

    @Test
    fun `a row from out of sight starts just behind the edge it was behind`() {
        assertEquals(-200f, places.offset("a", top = 100f, rowHeight = 100f))
        assertEquals(200f, places.offset("e", top = 100f, rowHeight = 100f))
    }

    @Test
    fun `a row that was not there has no place to come from`() {
        assertNull(places.offset("f", top = 0f, rowHeight = 100f))
    }

    @Test
    fun `with no row in sight every row comes from below`() {
        assertEquals(300f, RowPlaces(listOf("a"), emptyMap(), height = 300f).offset("a", top = 0f, rowHeight = 100f))
    }
}
