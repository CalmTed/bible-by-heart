package com.calmted.biblebyheart.stats

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DayLabelTest {
    private val today = LocalDate.of(2026, 12, 8)

    @Test
    fun dayInTheCurrentYearHasNoYear() {
        assertEquals("14 November", dayLabel(LocalDate.of(2026, 11, 14), today, Locale.ENGLISH))
    }

    @Test
    fun dayInAnotherYearShowsTheYear() {
        assertEquals("14 November 2025", dayLabel(LocalDate.of(2025, 11, 14), today, Locale.ENGLISH))
    }

    @Test
    fun yearChangeIsShownEvenForTheDayBeforeToday() {
        assertEquals("31 December 2025", dayLabel(LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1), Locale.ENGLISH))
    }
}
