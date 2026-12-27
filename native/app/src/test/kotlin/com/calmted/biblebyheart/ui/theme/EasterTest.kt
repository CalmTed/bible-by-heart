package com.calmted.biblebyheart.ui.theme

import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EasterTest {
    /** Dates as calendars print them, the earliest and the latest possible ones among them. */
    private val known = listOf(
        "1818-03-22", "1900-04-15", "1943-04-25", "1954-04-18", "1961-04-02", "1981-04-19", "2000-04-23",
        "2008-03-23", "2011-04-24", "2016-03-27", "2018-04-01", "2019-04-21", "2020-04-12", "2021-04-04",
        "2022-04-17", "2023-04-09", "2024-03-31", "2025-04-20", "2026-04-05", "2027-03-28", "2028-04-16",
        "2029-04-01", "2030-04-21", "2031-04-13", "2032-03-28", "2033-04-17", "2034-04-09", "2035-03-25",
        "2038-04-25", "2049-04-18", "2076-04-19", "2100-03-28", "2285-03-22",
    ).map(LocalDate::parse)

    @Test
    fun easterFallsOnTheKnownDates() = known.forEach { assertEquals(it, Easter.sunday(it.year)) }

    @Test
    fun easterIsAlwaysASundayFrom22MarchTo25April() {
        for (year in 1800..2500) {
            val sunday = Easter.sunday(year)
            assertEquals("$year", DayOfWeek.SUNDAY, sunday.dayOfWeek)
            assertTrue("$sunday", sunday >= LocalDate.of(year, 3, 22) && sunday <= LocalDate.of(year, 4, 25))
        }
    }

    @Test
    fun eachWindowHoldsItsDaysOfTheYearAndNoOther() {
        val year = generateSequence(LocalDate.of(2027, 1, 1)) { it.plusDays(1) }.takeWhile { it.year == 2027 }.toList()
        fun days(from: String, to: String) = year.filter { it >= LocalDate.parse(from) && it <= LocalDate.parse(to) }
        assertEquals(days("2027-03-21", "2027-03-26"), year.filter(Easter::isBeforeTomb))
        assertEquals(days("2027-03-27", "2027-03-27"), year.filter(Easter::isInTomb))
        assertEquals(days("2027-03-26", "2027-03-27"), year.filter(Easter::isRed))
        assertEquals(days("2027-03-28", "2027-04-03"), year.filter(Easter::isEasterWeek))
    }
}
