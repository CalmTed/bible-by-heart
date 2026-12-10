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
        test("evening", "john", "2026-12-03T23:58"),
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
