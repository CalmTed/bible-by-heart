package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PassageAboutTest {
    private val minute = 60_000L
    private val john318 = Address(42, 3, 18)
    private val john = Passage(
        id = "john", updatedAt = 1L, createdAt = 100L, translationId = "kjv", address = Address(42, 3, 16), text = "For God so loved",
        levelReachedAt = mapOf(PassageLevel.THREE to 3_000L, PassageLevel.ONE to 100L, PassageLevel.TWO to 2_000L),
    )

    private fun test(at: Long, session: String, passageId: String = "john", wrongWords: List<Int> = emptyList(), wrongAddresses: List<Address> = emptyList()) =
        HistoryEntry(
            id = "h$at", createdAt = at, sessionId = session, passageId = passageId, level = TestLevel.L10,
            tries = listOf(TestTry(at - minute, at)), question = TestQuestion(), errorCount = wrongWords.size + wrongAddresses.size,
            wrongWords = wrongWords.map { WrongWord(it, "x") }, wrongAddresses = wrongAddresses,
        )

    private fun about(passage: Passage, history: List<HistoryEntry>, passages: List<Passage>) =
        PassageAbout.of(passage, history, passages, ZoneOffset.UTC) { id -> history.filter { it.sessionId == id } }

    @Test
    fun aPassageNeverTrainedTellsOnlyWhenItWasAddedAndItsLevels() {
        val about = about(john, emptyList(), emptyList())
        assertEquals(100L, about.addedAt)
        assertNull(about.lastTrainedDay)
        assertEquals(0, about.sessions)
        assertEquals(0L, about.timeMs)
        assertEquals(emptySet<Int>(), about.slipping)
        assertNull(about.oftenMixedUpWith)
    }

    @Test
    fun itCountsSessionsNotTestsAndAddsUpTheTime() {
        val history = listOf(test(10 * minute, "a"), test(11 * minute, "a"), test(50 * minute, "b"), test(60 * minute, "c", passageId = "other"))
        val about = about(john, history, listOf(john))
        assertEquals(2, about.sessions)
        assertEquals(3 * minute, about.timeMs)
        assertEquals(LocalDate.of(1970, 1, 1), about.lastTrainedDay)
    }

    @Test
    fun theLevelsReachedComeLowestFirst() {
        val about = about(john, emptyList(), emptyList())
        assertEquals(listOf(PassageLevel.ONE, PassageLevel.TWO, PassageLevel.THREE), about.levelsReached.map { it.first })
    }

    @Test
    fun aTrainingBegunJustBeforeMidnightIsTheLastDayTrainedAndTheDayItsLevelWasReached() {
        val midnight = LocalDate.of(2026, 12, 8).toEpochDay() * 24 * 60 * minute
        val history = listOf(test(midnight - minute, "late", passageId = "other"), test(midnight + 2 * minute, "late"))
        val about = about(john.copy(levelReachedAt = mapOf(PassageLevel.TWO to midnight + 2 * minute)), history, emptyList())
        assertEquals(LocalDate.of(2026, 12, 7), about.lastTrainedDay)
        assertEquals(listOf(PassageLevel.TWO to LocalDate.of(2026, 12, 7)), about.levelsReached)
    }

    @Test
    fun theWordsThatSlipAndTheAddressMixedUpComeFromTheErrors() {
        val history = listOf(
            test(10 * minute, "a", wrongWords = listOf(2), wrongAddresses = listOf(john318)),
            test(20 * minute, "b", wrongWords = listOf(2), wrongAddresses = listOf(john318)),
        )
        val about = about(john, history, listOf(john))
        assertEquals(setOf(2), about.slipping)
        assertEquals(john318, about.oftenMixedUpWith)
    }
}
