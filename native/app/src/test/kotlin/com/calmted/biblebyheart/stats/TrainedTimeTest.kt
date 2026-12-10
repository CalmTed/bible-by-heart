package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainedTimeTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    /** A test finished at [finishedAt] that took [seconds]. */
    private fun test(finishedAt: String, seconds: Long) = at(finishedAt).let { end ->
        HistoryEntry(
            id = "h$end", createdAt = end, sessionId = "s", passageId = "p", level = TestLevel.L10,
            tries = listOf(TestTry(end - seconds * 1000, end)), question = TestQuestion(), errorCount = 0,
        )
    }

    private fun time(vararg history: HistoryEntry) = TrainedTime.of(HistoryDays.of(history.toList(), kyiv))

    @Test
    fun theLongestDayIsFullyShadedAndOthersByTheirShare() {
        val time = time(
            test("2026-12-03T09:00", 60), test("2026-12-03T21:00", 60),
            test("2026-12-05T09:00", 60), test("2026-12-06T09:00", 0),
        )
        assertEquals(1f, time.shade(LocalDate.of(2026, 12, 3)), 0.001f)
        assertEquals(TrainedTime.LEAST_SHADE + (1 - TrainedTime.LEAST_SHADE) / 2, time.shade(LocalDate.of(2026, 12, 5)), 0.001f)
        assertEquals(TrainedTime.LEAST_SHADE, time.shade(LocalDate.of(2026, 12, 6)), 0.001f)
        assertEquals(0f, time.shade(LocalDate.of(2026, 12, 4)), 0f)
    }

    @Test
    fun aDayWithATestIsTrainedEvenWhenItTookNoTime() {
        val time = time(test("2026-12-06T09:00", 0))
        assertTrue(time.trained(LocalDate.of(2026, 12, 6)))
        assertFalse(time.trained(LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun aTestLateInTheEveningCountsForThatEveningInThePersonsZone() {
        val time = time(test("2026-12-06T23:30", 60))
        assertTrue(time.trained(LocalDate.of(2026, 12, 6)))
        assertFalse(time.trained(LocalDate.of(2026, 12, 7)))
    }

    @Test
    fun theArrowsGoToTheNearestMonthTrainedSkippingEmptyOnes() {
        val time = time(test("2026-07-31T09:00", 60), test("2026-10-01T09:00", 60), test("2027-02-10T09:00", 60))
        val december = YearMonth.of(2026, 12)
        assertEquals(YearMonth.of(2026, 10), time.monthBefore(december))
        assertEquals(YearMonth.of(2026, 7), time.monthBefore(YearMonth.of(2026, 10)))
        assertNull(time.monthBefore(YearMonth.of(2026, 7)))
        assertEquals(YearMonth.of(2027, 2), time.monthAfter(december))
        assertEquals(YearMonth.of(2026, 10), time.monthAfter(YearMonth.of(2026, 7)))
        assertNull(time.monthAfter(YearMonth.of(2027, 2)))
    }

    @Test
    fun noHistoryGoesNowhere() {
        val time = time()
        assertNull(time.monthBefore(YearMonth.of(2026, 12)))
        assertNull(time.monthAfter(YearMonth.of(2026, 12)))
    }
}
