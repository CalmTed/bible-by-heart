package com.calmted.biblebyheart.stats

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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

    @Test
    fun aMomentIsSaidInThePhonesTimeWithAnotherYearsYear() {
        val at = Instant.parse("2026-12-31T23:30:00Z").toEpochMilli()
        val soon = at + 60_000
        assertEquals("31 Dec, 23:30", momentLabel(at, soon, ZoneId.of("UTC"), Locale.ENGLISH))
        assertEquals("1 Jan, 00:30", momentLabel(at, soon, ZoneId.of("Europe/Berlin"), Locale.ENGLISH))
        assertEquals("31 Dec 2026, 23:30", momentLabel(at, soon + 86_400_000, ZoneId.of("UTC"), Locale.ENGLISH))
    }
}
