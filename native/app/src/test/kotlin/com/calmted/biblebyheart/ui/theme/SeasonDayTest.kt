package com.calmted.biblebyheart.ui.theme

import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeasonDayTest {
    @After
    fun forget() {
        SeasonDay.tried = null
    }

    @Test
    fun aDaySetByHandStandsForTodayUntilItIsForgotten() {
        val day = LocalDate.of(2027, 3, 26)
        SeasonDay.tried = day
        assertEquals(day, SeasonDay.get())
        SeasonDay.tried = null
        assertEquals(LocalDate.now(), SeasonDay.get())
    }

    @Test
    fun onlyARealDateWrittenInFullIsRead() {
        assertEquals(LocalDate.of(2027, 3, 26), SeasonDay.parse("2027-03-26"))
        for (text in listOf("", "2027-02-29", "2027-3-26", "26.03.2027", "-0001-03-26", "tomorrow")) {
            assertNull(text, SeasonDay.parse(text))
        }
    }
}
