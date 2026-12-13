package com.calmted.biblebyheart.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekBarsTest {
    @Test
    fun aDaysNumberIsShownWholeUnderAThousand() {
        assertEquals("0", WeekBars.number(0))
        assertEquals("999", WeekBars.number(999))
    }

    @Test
    fun thousandsAreRoundedToAK() {
        assertEquals("1k", WeekBars.number(1000))
        assertEquals("1k", WeekBars.number(1499))
        assertEquals("2k", WeekBars.number(1500))
        assertEquals("12k", WeekBars.number(12_345))
    }

    @Test
    fun aPressFindsTheColumnItFallsIn() {
        assertEquals(0, WeekBars.column(10f, 10f, 700f, 7))
        assertEquals(0, WeekBars.column(109.9f, 10f, 700f, 7))
        assertEquals(1, WeekBars.column(110f, 10f, 700f, 7))
        assertEquals(6, WeekBars.column(709.9f, 10f, 700f, 7))
    }

    @Test
    fun aPressOutsideTheColumnsFindsNone() {
        assertNull(WeekBars.column(9.9f, 10f, 700f, 7))
        assertNull(WeekBars.column(710f, 10f, 700f, 7))
        assertNull(WeekBars.column(Float.NaN, 10f, 700f, 7))
        assertNull(WeekBars.column(50f, 10f, 0f, 7))
        assertNull(WeekBars.column(50f, 10f, 700f, 0))
    }
}
