package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinishSummaryTest {
    private val john = passage("john", Address(43, 3, 16), text = "For God so loved the world, that he gave")
    private val psalm = passage("psalm", Address(19, 23, 1), text = "The Lord is my shepherd; I shall not want.", maxLevel = PassageLevel.TWO)
    private val streak = Streak(6, today = true)

    /** A test of [passageId] in the session [sessionId], finished at [at] after [ms] milliseconds. */
    private fun test(
        passageId: String,
        at: Long,
        ms: Long = 60_000,
        sessionId: String = "now",
        errorCount: Int = 0,
        wrongWords: List<WrongWord> = emptyList(),
    ): HistoryEntry = entry(passageId, at, errorCount = errorCount, wrongWords = wrongWords)
        .copy(sessionId = sessionId, tries = listOf(TestTry(at - ms, at)))

    private fun summary(vararg history: HistoryEntry) = FinishSummary.of(
        history.toList(), "now", listOf(john, psalm), streak, textOf = { it.text }, nameOf = { it.id },
    )

    @Test
    fun onlyTheSessionsTestsCountInTheOrderItsPassagesWereFirstTrained() {
        val summary = summary(
            test("john", at = 5_000_000, ms = 120_000),
            test("psalm", at = 4_000_000, ms = 60_000),
            test("john", at = 6_000_000, ms = 60_000),
            test("john", at = 1_000_000, ms = 600_000, sessionId = "before"),
        )
        assertEquals(listOf("psalm", "john"), summary.passages.map { it.id })
        assertEquals(240_000L, summary.timeMs)
        assertEquals(180_000L, summary.passages[1].timeMs)
        assertEquals(streak, summary.streak)
    }

    @Test
    fun aPassageShowsItsLevelsAfterTheSessionAndItsAddressAsNamed() {
        val trained = summary(test("psalm", at = 1_000_000)).passages.single()
        assertEquals("psalm", trained.address)
        assertEquals(2, trained.level)
        assertEquals(2, trained.maxLevel)
    }

    @Test
    fun aPassageWithAnySlipIsWorthRepeatingWithTheWordsThatSlippedInTheirOrder() {
        val summary = summary(
            test("john", at = 1_000_000, errorCount = 2, wrongWords = listOf(WrongWord(5, "earth"), WrongWord(2, "too"))),
            test("john", at = 2_000_000, errorCount = 1, wrongWords = listOf(WrongWord(5, "land"))),
            test("psalm", at = 3_000_000),
        )
        val john = summary.passages.first { it.id == "john" }
        assertTrue(john.worthRepeating)
        assertEquals(listOf("so", "world"), john.slippedWords)
        assertFalse(summary.passages.first { it.id == "psalm" }.worthRepeating)
    }

    @Test
    fun aSlipWithoutAWordStillMarksThePassageWorthRepeating() {
        val trained = summary(test("psalm", at = 1_000_000, errorCount = 1)).passages.single()
        assertTrue(trained.worthRepeating)
        assertEquals(emptyList<String>(), trained.slippedWords)
    }

    @Test
    fun atMostAFewSlippedWordsAreShown() {
        val slips = (0 until 8).map { WrongWord(it, "x") }
        val trained = summary(test("john", at = 1_000_000, errorCount = 8, wrongWords = slips)).passages.single()
        assertEquals(FinishSummary.SLIPPED_WORDS_SHOWN, trained.slippedWords.size)
        assertEquals("For", trained.slippedWords.first())
    }

    @Test
    fun aPassageNoLongerThereIsLeftOutWithItsTime() {
        val summary = summary(test("gone", at = 1_000_000), test("john", at = 2_000_000))
        assertEquals(listOf("john"), summary.passages.map { it.id })
        assertEquals(60_000L, summary.timeMs)
    }

    @Test
    fun minutesAreRoundedAndNeverZero() {
        assertEquals(1, FinishSummary.minutes(0))
        assertEquals(1, FinishSummary.minutes(89_999))
        assertEquals(2, FinishSummary.minutes(90_000))
        assertEquals(12, FinishSummary.minutes(12 * 60_000L + 10_000))
    }
}
