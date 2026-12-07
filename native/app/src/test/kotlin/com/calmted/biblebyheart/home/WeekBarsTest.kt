package com.calmted.biblebyheart.home

import org.junit.Assert.assertEquals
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
}
