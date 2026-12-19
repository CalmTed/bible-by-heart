package com.calmted.biblebyheart.stats

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TestDayTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val lisbon = ZoneId.of("Europe/Lisbon")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private fun day(start: String, finish: String, zone: ZoneId = kyiv): LocalDate = testDay(at(finish), zone) { at(start) }

    private val seventh = LocalDate.of(2026, 12, 7)

    @Test
    fun aTrainingBegunInTheLastFiveMinutesCountsForThatDay() {
        assertEquals(seventh, day("2026-12-07T23:55", "2026-12-08T00:10"))
        assertEquals(seventh, day("2026-12-07T23:59:59", "2026-12-08T00:10"))
        assertEquals(seventh.plusDays(1), day("2026-12-07T23:54:59", "2026-12-08T00:10"))
        assertEquals(seventh.plusDays(1), day("2026-12-08T00:00", "2026-12-08T00:10"))
    }

    @Test
    fun aTrainingGoneOnWithManyHoursLaterCountsForTheDayItWentOn() {
        assertEquals(seventh, day("2026-12-07T23:57", "2026-12-08T02:56"))
        assertEquals(seventh.plusDays(1), day("2026-12-07T23:57", "2026-12-08T02:57"))
        assertEquals(seventh.plusDays(1), day("2026-12-07T23:57", "2026-12-08T08:00"))
        assertEquals(seventh.plusDays(2), day("2026-12-07T23:57", "2026-12-09T00:05"))
    }

    @Test
    fun theThreeHoursAreCountedInTimePassedWhenSummerTimeBegins() {
        // Three in the morning is skipped: ten past four is three hours and thirteen minutes after the start.
        assertEquals(LocalDate.of(2026, 3, 28), day("2026-03-28T23:57", "2026-03-29T02:30"))
        assertEquals(LocalDate.of(2026, 3, 29), day("2026-03-28T23:57", "2026-03-29T04:10"))
    }

    @Test
    fun inAnotherTimeZoneMidnightIsElsewhere() {
        assertEquals(seventh, day("2026-12-07T23:57", "2026-12-08T00:05", lisbon))
        assertEquals(seventh, day("2026-12-08T01:57", "2026-12-08T02:05", lisbon))
        assertEquals(seventh.plusDays(1), day("2026-12-08T01:57", "2026-12-08T02:05"))
    }
}
