package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TestOutcome
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.testedElsewhere
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private fun summary(vararg history: HistoryEntry) = summaryOf(john, *history)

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

    private fun asks(settings: Settings, maxLevel: PassageLevel, askedIn: String? = null): Boolean {
        val trained = summaryOf(john.copy(maxLevel = maxLevel), test("john", at = 1_000_000)).passages
        return FinishSummary.asksLevelTarget(settings, trained, "now", askedIn)
    }

    @Test
    fun howFarLevelsRiseIsAskedOnceAfterTheFirstRise() {
        assertFalse("no level rose yet", asks(Settings(), PassageLevel.ONE))
        assertTrue(asks(Settings(), PassageLevel.TWO))
        assertTrue("the same screen shown again", asks(Settings(), PassageLevel.TWO, askedIn = "now"))
        assertFalse("left unanswered before", asks(Settings(), PassageLevel.TWO, askedIn = "before"))
        assertFalse("already chosen", asks(Settings(levelTarget = LevelTarget.ADDRESS), PassageLevel.TWO))
        assertFalse("levels do not rise by themselves", asks(Settings(autoLevelUp = false), PassageLevel.TWO))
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
    fun onlyThePassagesThatSlippedAreToRepeatInTheOrderTrained() {
        val summary = summary(
            test("psalm", at = 1_000_000, errorCount = 1),
            test("john", at = 2_000_000, errorCount = 1),
        )
        assertEquals(listOf("psalm", "john"), summary.toRepeat.map { it.id })
        assertTrue(summary(test("psalm", at = 1_000_000), test("john", at = 2_000_000)).toRepeat.isEmpty())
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

    /** John, at level two and earned level three at [reachedAt], taken when [taken], else offered. */
    private fun earned(reachedAt: Long, taken: Boolean) = john.copy(
        level = if (taken) PassageLevel.THREE else PassageLevel.TWO,
        maxLevel = PassageLevel.THREE,
        levelUpAvailable = !taken,
        levelReachedAt = mapOf(PassageLevel.TWO to 10L, PassageLevel.THREE to reachedAt),
    )

    /** The summary of the session "now" in [history], with [john] as given. */
    private fun summaryOf(john: Passage, vararg history: HistoryEntry) = FinishSummary.of(
        history.filter { it.sessionId == "now" }, listOf(john, psalm), streak, testedElsewhere(history.toList()),
        textOf = { it.text }, nameOf = { it.id },
    )

    @Test
    fun aLevelEarnedInTheSessionIsOfferedOrSaidTakenAndOtherPassagesHaveNone() {
        val tests = arrayOf(test("john", at = 1_000_000), test("psalm", at = 1_500_000), test("john", at = 2_000_000))
        val offered = summaryOf(earned(reachedAt = 2_000_500, taken = false), *tests)
        assertEquals(listOf("john"), offered.offered.map { it.id })
        assertEquals(emptyList<FinishedPassage>(), offered.risen)
        assertNull(offered.passages.first { it.id == "psalm" }.newLevel)
        val taken = summaryOf(earned(reachedAt = 2_000_500, taken = true), *tests)
        assertEquals(listOf("john"), taken.risen.map { it.id })
        assertEquals(emptyList<FinishedPassage>(), taken.offered)
    }

    @Test
    fun aLevelEarnedBeforeTheSessionIsNoNews() {
        val summary = summaryOf(earned(reachedAt = 500_000, taken = false), test("john", at = 1_000_000))
        assertNull(summary.passages.single { it.id == "john" }.newLevel)
    }

    @Test
    fun aLevelEarnedInALaterSessionIsNotThisSessions() {
        val summary = summaryOf(
            earned(reachedAt = 9_000_000, taken = true),
            test("john", at = 1_000_000),
            test("john", at = 8_000_000, sessionId = "later"),
        )
        assertNull(summary.passages.single { it.id == "john" }.newLevel)
    }

    @Test
    fun anEarnedLevelPassedByInThePassageIsNotOfferedAgain() {
        val passedBy = earned(reachedAt = 2_000_000, taken = false).copy(levelUpAvailable = false)
        assertNull(summaryOf(passedBy, test("john", at = 1_000_000)).passages.single { it.id == "john" }.newLevel)
    }

    @Test
    fun theFirstLevelIsNeverNews() {
        val fresh = john.copy(levelReachedAt = mapOf(PassageLevel.ONE to 2_000_000L))
        assertNull(summaryOf(fresh, test("john", at = 1_000_000)).passages.single { it.id == "john" }.newLevel)
    }

    @Test
    fun aPassageWhoseRestLengthenedSaysWhenItComesNextAndOnlyThatOne() {
        val day = 86_400_000L
        val earlier = listOf(TestOutcome(day, LocalDate.ofEpochDay(1), false), TestOutcome(2 * day, LocalDate.ofEpochDay(2), false))
        val session = test("john", at = 5 * day + 1_000)
        val outcomes = mapOf("john" to earlier + TestOutcome(session.createdAt, LocalDate.ofEpochDay(5), false))
        val summary = FinishSummary.of(
            listOf(session, test("psalm", at = 5 * day + 2_000)), listOf(john, psalm), streak, testedElsewhere(emptyList()),
            textOf = { it.text }, nameOf = { it.id },
            restGrewTo = { FinishSummary.restGrewTo(it, outcomes[it.id].orEmpty(), session.createdAt, session.createdAt) },
        )
        assertEquals(7, summary.passages.first { it.id == "john" }.againInDays)
        assertNull("trained the first time: no rest grew", summary.passages.first { it.id == "psalm" }.againInDays)
        val ownDays = RepeatEvery.set(john, 2)
        assertNull("the person's own days stay", FinishSummary.restGrewTo(ownDays, outcomes.getValue("john"), session.createdAt, session.createdAt))
    }
}
