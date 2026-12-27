package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HistoryDaysTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private var count = 0

    private fun test(session: String, passage: String, finished: String, ms: Long = 30_000) = at(finished).let { end ->
        HistoryEntry("h${count++}", end, session, passage, TestLevel.L10, listOf(TestTry(end - ms, end)), TestQuestion(), 0)
    }

    /** A morning session; an evening one that runs past midnight; the next day's session. */
    private val history = listOf(
        test("morning", "john", "2026-12-03T08:00"),
        test("morning", "psalm", "2026-12-03T08:01"),
        test("evening", "john", "2026-12-03T23:50"),
        test("evening", "john", "2026-12-04T00:02"),
        test("evening", "psalm", "2026-12-04T00:03"),
        test("next", "psalm", "2026-12-04T09:00"),
    )

    private val sessionOf = { id: String -> history.filter { it.sessionId == id } }

    private fun assertWithoutIsAsNeverTested(removed: List<HistoryEntry>) {
        val kept = history - removed.toSet()
        assertEquals(HistoryDays.of(kept, kyiv), HistoryDays.of(history, kyiv).without(removed, kyiv, sessionOf))
    }

    @Test
    fun withoutTheLatestTestsTheDaysAreAsIfTheyWereNeverTaken() {
        for (from in history.indices) assertWithoutIsAsNeverTested(history.drop(from))
    }

    @Test
    fun aSessionOverMidnightKeepsTheDayItStillHasATestOn() {
        assertWithoutIsAsNeverTested(history.filter { it.createdAt > at("2026-12-04T00:00") })
        assertWithoutIsAsNeverTested(listOf(history[2]))
    }

    /** An evening session, one begun just before midnight with a missed test come back last, and one after it. */
    private val late = listOf(
        test("evening", "john", "2026-12-03T21:00"),
        test("late", "psalm", "2026-12-04T00:01"),
        test("late", "acts", "2026-12-04T00:06"),
        test("late", "john", "2026-12-04T00:09", ms = 12 * 60_000),
        test("night", "john", "2026-12-04T00:30"),
    )

    @Test
    fun aTrainingBegunJustBeforeMidnightCountsForTheDayItBeganAsAWhole() {
        val days = HistoryDays.of(late, kyiv)
        val third = LocalDate.of(2026, 12, 3)
        val fourth = LocalDate.of(2026, 12, 4)
        assertEquals(mapOf(third to 4, fourth to 1), days.testCounts)
        assertEquals(mapOf(third to 2, fourth to 1), days.sessionsByDay)
        assertEquals(mapOf(third to at("2026-12-04T00:09")), days.lateUntil)
        assertEquals(third, days.dayOf(at("2026-12-04T00:09"), kyiv))
        assertEquals(fourth, days.dayOf(at("2026-12-04T00:10"), kyiv))
        assertEquals(at("2026-12-05T00:00"), days.endOf(fourth, kyiv))
    }

    @Test
    fun withoutALateTrainingTheDayEndsAtMidnightAgain() {
        val sessionOf = { id: String -> late.filter { it.sessionId == id } }
        for (removed in listOf(late.drop(1), late.drop(4), late.filter { it.sessionId == "late" })) {
            assertEquals(HistoryDays.of(late - removed.toSet(), kyiv), HistoryDays.of(late, kyiv).without(removed, kyiv, sessionOf))
        }
    }

    @Test
    fun removingNothingChangesNothing() {
        val days = HistoryDays.of(history, kyiv)
        assertEquals(days, days.without(emptyList(), kyiv, sessionOf))
    }

    @Test
    fun aDayWhoseTestsWereNotReadCannotBeTakenFrom() {
        val days = HistoryDays.of(history, kyiv).copy(testsFrom = LocalDate.of(2026, 12, 4), tests = emptyMap())
        assertThrows(IllegalArgumentException::class.java) { days.without(listOf(history.first()), kyiv, sessionOf) }
    }
}
