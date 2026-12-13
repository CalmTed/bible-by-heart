package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsRepeatTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private val text = "In the beginning God created the heaven and the earth"

    private fun passage(id: String, deleted: Boolean = false) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = at("2025-01-01T00:00"), translationId = "kjv",
        address = Address(1, 1, 1, 1, 9), text = text,
    )

    private var count = 0

    private fun test(passageId: String, sessionId: String, finishedAt: String, slips: List<Int> = emptyList()) = HistoryEntry(
        id = "h${count++}", createdAt = at(finishedAt), sessionId = sessionId, passageId = passageId, level = TestLevel.L10,
        tries = listOf(TestTry(at(finishedAt) - 60_000, at(finishedAt))), question = TestQuestion(),
        errorCount = slips.size, wrongWords = slips.map { WrongWord(it, "x") },
    )

    private fun repeat(history: List<HistoryEntry>, passages: List<Passage>) =
        StatsRepeat.of(latestSessions(history), passages, { it.text }) { it.id }

    /** Each passage's tests of the session it was last trained in, as the history store reads them. */
    private fun latestSessions(history: List<HistoryEntry>): Map<String, List<HistoryEntry>> =
        history.groupBy { it.passageId }.mapValues { (_, tests) ->
            val newest = tests.maxBy { it.createdAt }
            tests.filter { it.sessionId == newest.sessionId }
        }

    @Test
    fun aPassageWhoseLastSessionSlippedIsWorthRepeating() {
        val history = listOf(test("a", "s1", "2026-12-07T09:00", slips = listOf(2, 4)))
        assertEquals(
            listOf(RepeatPassage("a", "a", listOf("beginning", "created"), at("2026-12-07T09:00"))),
            repeat(history, listOf(passage("a"))),
        )
    }

    @Test
    fun aPassageCleanInItsLastSessionIsNotWorthRepeatingEvenIfItSlippedBefore() {
        val history = listOf(
            test("a", "s1", "2026-12-01T09:00", slips = listOf(0)),
            test("a", "s2", "2026-12-07T09:00"),
        )
        assertEquals(emptyList<RepeatPassage>(), repeat(history, listOf(passage("a"))))
    }

    @Test
    fun anySlipInTheLastSessionCountsEvenWhenAnotherTestOfItWasClean() {
        val history = listOf(
            test("a", "s1", "2026-12-07T09:00"),
            test("a", "s1", "2026-12-07T09:10", slips = listOf(2)),
        )
        assertEquals(listOf("a"), repeat(history, listOf(passage("a"))).map { it.id })
    }

    @Test
    fun deletedPassagesAndPassagesNeverTrainedAreLeftOut() {
        val history = listOf(test("gone", "s1", "2026-12-07T09:00", slips = listOf(0)))
        assertEquals(emptyList<RepeatPassage>(), repeat(history, listOf(passage("gone", deleted = true), passage("new"))))
    }

    @Test
    fun theLatestPassageComesFirstWhenTheSameShareOfItsWordsSlipped() {
        val history = listOf(
            test("older", "s1", "2026-12-01T09:00", slips = listOf(0)),
            test("newer", "s2", "2026-12-07T09:00", slips = listOf(0)),
        )
        assertEquals(
            listOf("newer", "older"),
            repeat(history, listOf(passage("older"), passage("newer"))).map { it.id },
        )
    }

    @Test
    fun theWeakestPassageComesFirstEvenWhenItsSlipIsOlder() {
        val history = listOf(
            test("heavy", "s1", "2026-12-01T09:00", slips = listOf(0, 1, 2)),
            test("light", "s2", "2026-12-07T09:00", slips = listOf(0)),
        )
        assertEquals(
            listOf("heavy", "light"),
            repeat(history, listOf(passage("heavy"), passage("light"))).map { it.id },
        )
    }

    @Test
    fun onlyTheTenWeakestArePassagesWorthRepeating() {
        val passages = (0 until 12).map { passage("p$it") }
        val history = (0 until 12).map { test("p$it", "s$it", "2026-12-01T09:00", slips = (0..it).toList()) }
        val listed = repeat(history, passages)
        assertEquals(10, listed.size)
        assertEquals((11 downTo 2).map { "p$it" }, listed.map { it.id })
    }
}
