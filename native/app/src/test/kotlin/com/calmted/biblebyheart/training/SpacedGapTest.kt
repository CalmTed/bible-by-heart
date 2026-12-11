package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.TestOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class SpacedGapTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val start = LocalDate.of(2026, 1, 1)
    private val dayMs = 86_400_000L

    /** A test on the day [day] after [start], at noon, [slipped] or clean. */
    private fun test(day: Int, slipped: Boolean = false, hour: Int = 12) =
        TestOutcome(start.plusDays(day.toLong()).toEpochDay() * dayMs + hour * 3_600_000L, slipped)

    @Test
    fun cleanDaysOnTimeLengthenTheRestOneStepAtATime() {
        var day = 0
        val tests = ArrayList<TestOutcome>()
        val rests = ArrayList<Int>()
        repeat(SpacedGap.DAYS.size + 2) {
            tests += test(day)
            val standing = requireNotNull(SpacedGap.of(tests, zone))
            rests += standing.days
            day += standing.days
        }
        assertEquals(listOf(1, 3, 7, 14, 30, 60, 120, 240, 365, 365, 365), rests)
    }

    @Test
    fun aSlipShortensTheRestByOneStepAndNeverBelowTheFirst() {
        val clean = listOf(test(0), test(1), test(4), test(11))
        assertEquals(14, SpacedGap.of(clean, zone)?.days)
        assertEquals(7, SpacedGap.of(clean + test(25, slipped = true), zone)?.days)
        assertEquals(1, SpacedGap.of(listOf(test(0, slipped = true), test(1, slipped = true)), zone)?.days)
    }

    @Test
    fun aDayWithAnySlipCountsAsSlippedHoweverManyCleanTestsItHas() {
        val day = listOf(test(0), test(1), test(4, hour = 9), test(4, slipped = true, hour = 10), test(4, hour = 11))
        assertEquals(1, SpacedGap.of(day, zone)?.days)
    }

    @Test
    fun aCleanDayBeforeHalfTheRestChangesNothingButTheLastDayTrained() {
        val early = SpacedGap.of(listOf(test(0), test(1), test(2)), zone)
        assertEquals(3, early?.days)
        assertEquals("the rest runs on from where it began", start.plusDays(4), early?.dueDay)
        assertEquals(start.plusDays(2), early?.lastDay)
        assertEquals(7, SpacedGap.of(listOf(test(0), test(1), test(2), test(3)), zone)?.days)
    }

    @Test
    fun aCleanDayGrowsTheRestOnceHalfOfItHasPassed() {
        val week = listOf(test(0), test(1), test(4))
        assertEquals(7, SpacedGap.of(week, zone)?.days)
        assertEquals(7, SpacedGap.of(week + test(7), zone)?.days)
        assertEquals(14, SpacedGap.of(week + test(8), zone)?.days)
    }

    @Test
    fun manyTestsOnOneDayLengthenTheRestOnce() {
        assertEquals(1, SpacedGap.of(listOf(test(0, hour = 8), test(0, hour = 9), test(0, hour = 20)), zone)?.days)
    }

    @Test
    fun dueFromTheDayTheRestIsOver() {
        val standing = SpacedGap.Standing(step = 2, restFrom = start, lastDay = start.plusDays(5))
        assertFalse(standing.dueOn(start.plusDays(6)))
        assertTrue(standing.dueOn(start.plusDays(7)))
        assertEquals(3.0 / 7, standing.restPassed(start.plusDays(3)), 0.0001)
        assertEquals(2.0, standing.restPassed(start.plusDays(14)), 0.0001)
        assertEquals(1.0, standing.sinceTrained(start.plusDays(12)), 0.0001)
    }

    @Test
    fun noTestsNoStanding() {
        assertNull(SpacedGap.of(emptyList(), zone))
    }

    @Test
    fun theRestGrewInASessionOnlyWhenItsCleanTestsCameOnTime() {
        val earlier = listOf(test(0), test(1))
        val session = listOf(test(4, hour = 9), test(4, hour = 10))
        val from = session.first().at
        val until = session.last().at
        assertEquals(7, SpacedGap.grewTo(earlier + session, from, until, zone))
        assertNull("too early", SpacedGap.grewTo(earlier + test(2), test(2).at, test(2).at, zone))
        assertNull("slipped", SpacedGap.grewTo(earlier + test(4, slipped = true), test(4).at, test(4).at, zone))
        assertNull("first day ever", SpacedGap.grewTo(listOf(test(0)), test(0).at, test(0).at, zone))
        assertNull("grown earlier the same day", SpacedGap.grewTo(earlier + session + test(4, hour = 20), test(4, hour = 20).at, test(4, hour = 20).at, zone))
        assertEquals("later tests are not the session's", 7, SpacedGap.grewTo(earlier + session + test(11), from, until, zone))
    }
}
