package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthTotalsTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val december = YearMonth.of(2026, 12)

    private val john = passage("john", Address(42, 3, 16, 3, 18))
    private val psalm = passage("psalm", Address(18, 23, 1))

    private fun passage(id: String, address: Address, deleted: Boolean = false) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = 1L, translationId = "kjv", address = address, text = "",
    )

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private fun test(passage: Passage, finishedAt: String, session: String, seconds: Long = 30) = HistoryEntry(
        id = "h$finishedAt${passage.id}", createdAt = at(finishedAt), sessionId = session, passageId = passage.id,
        level = TestLevel.L10, tries = listOf(TestTry(at(finishedAt) - seconds * 1000, at(finishedAt))),
        question = TestQuestion(), errorCount = 2,
    )

    private fun totals(vararg history: HistoryEntry, passages: List<Passage>? = listOf(john, psalm), month: YearMonth = december) =
        CalendarDays(HistoryDays.of(history.toList(), kyiv), passages).totals(month)

    @Test
    fun aMonthAddsUpItsDaysTimeVersesSessionsAndDaysTrained() {
        val month = totals(
            test(john, "2026-12-01T09:00", "a", seconds = 40), test(psalm, "2026-12-01T09:01", "a", seconds = 20),
            test(john, "2026-12-01T19:00", "b", seconds = 60), test(psalm, "2026-12-31T23:59", "c", seconds = 5),
        )
        assertEquals(MonthTotals(timeMs = 125_000, verses = 3 + 1 + 3 + 1, sessions = 3, daysTrained = 2), month)
    }

    @Test
    fun onlyTheMonthsOwnDaysCount() {
        val month = totals(
            test(john, "2026-11-30T23:59", "a"), test(psalm, "2026-12-15T12:00", "b"), test(john, "2027-01-01T00:00", "c"),
        )
        assertEquals(MonthTotals(timeMs = 30_000, verses = 1, sessions = 1, daysTrained = 1), month)
    }

    @Test
    fun aMonthBeforeTheFirstDayTrainedIsAllZeros() {
        val month = totals(test(john, "2026-12-15T12:00", "a"), month = YearMonth.of(2026, 10))
        assertEquals(MonthTotals(timeMs = 0, verses = 0, sessions = 0, daysTrained = 0), month)
    }

    @Test
    fun aDeletedPassageStillCountsItsVerses() {
        val gone = passage("gone", Address(42, 3, 16, 3, 17), deleted = true)
        assertEquals(2, totals(test(gone, "2026-12-03T10:00", "a"), passages = listOf(gone)).verses)
    }

    @Test
    fun versesAreLeftOutWhenThePassagesCouldNotBeRead() {
        val month = totals(test(john, "2026-12-03T10:00", "a"), passages = null)
        assertEquals(MonthTotals(timeMs = 30_000, verses = null, sessions = 1, daysTrained = 1), month)
    }
}
