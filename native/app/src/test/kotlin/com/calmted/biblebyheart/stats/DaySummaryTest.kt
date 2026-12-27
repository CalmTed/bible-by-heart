package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.training.GeneratorFixtures.testedElsewhere
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DaySummaryTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val minute = 60_000L
    private val day = LocalDate.of(2026, 12, 3)

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    /** John 3:16–18 (three verses) unless another address is given. */
    private fun passage(
        id: String,
        address: Address = Address(42, 3, 16, 3, 18),
        reached: Map<PassageLevel, Long> = emptyMap(),
        deleted: Boolean = false,
    ) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = at("2026-01-01T00:00"), translationId = "kjv",
        address = address, text = "For God so loved the world, that he gave", level = reached.keys.maxByOrNull { it.number } ?: PassageLevel.ONE, levelReachedAt = reached,
    )

    private var count = 0

    private fun test(
        finishedAt: String,
        passageId: String = "john",
        session: String = "s1",
        level: TestLevel = TestLevel.L10,
        minutes: Long = 1,
        wrongWords: List<WrongWord> = emptyList(),
        errorCount: Int = wrongWords.size,
    ): HistoryEntry {
        val end = at(finishedAt)
        return HistoryEntry(
            id = "h${count++}", createdAt = end, sessionId = session, passageId = passageId, level = level,
            tries = listOf(TestTry(end - minutes * minute, end)), question = TestQuestion(),
            errorCount = errorCount, wrongWords = wrongWords,
        )
    }

    private fun summary(history: List<HistoryEntry>, passages: List<Passage>, day: LocalDate = this.day) =
        DaySummary.of(
            HistoryDays.of(history, kyiv), history, { id -> history.filter { it.sessionId == id } }, testedElsewhere(history),
            passages, day, kyiv, now = at("2026-12-31T00:00"), textOf = { it.text }, nameOf = { it.id },
        )

    @Test
    fun theDaysNumbersCountItsOwnTestsOnly() {
        val passages = listOf(
            passage("john", reached = mapOf(PassageLevel.TWO to at("2026-12-03T20:00"), PassageLevel.THREE to at("2026-12-04T09:00"))),
            passage("psalm", address = Address(19, 23, 1)),
        )
        val history = listOf(
            test("2026-12-02T23:50", minutes = 30),
            test("2026-12-03T09:00", minutes = 2),
            test("2026-12-03T09:05", passageId = "psalm", minutes = 3),
            test("2026-12-03T21:00", session = "s2", minutes = 4),
            test("2026-12-04T00:10", session = "s2", minutes = 20),
        )
        val summary = summary(history, passages)
        assertEquals(9 * minute, summary.timeMs)
        assertEquals(2, summary.sessions.size)
        // John's three verses were tested twice, the psalm's one once.
        assertEquals(7, summary.verses)
        // At the day's end John had reached level 2, not yet 3: 3 verses × (2 − 1) × 2.
        assertEquals(6, summary.score)
    }

    @Test
    fun aTrainingBegunJustBeforeMidnightIsWholeOnTheDayItBeganWithWhatItReached() {
        val midnight = at("2026-12-04T00:04")
        val passages = listOf(passage("john", reached = mapOf(PassageLevel.FIVE to midnight)), passage("acts", reached = mapOf(PassageLevel.FIVE to midnight)))
        val history = listOf(
            test("2026-12-02T09:00", session = "a"),
            test("2026-12-03T23:59", session = "late", minutes = 3),
            test("2026-12-04T00:04", session = "late", level = TestLevel.L40),
        )
        val third = summary(history, passages)
        assertEquals(1, third.sessions.size)
        assertEquals(listOf(null, 5), third.sessions.single().tests.map { it.newLevel })
        assertEquals(listOf(Milestone.VersesLearned(5)), third.milestones)
        // Both passages stand at level 5 at the day's end: 2 × 3 verses × (5 − 1) × 2.
        assertEquals(48, third.score)
        val fourth = summary(history, passages, LocalDate.of(2026, 12, 4))
        assertTrue(fourth.sessions.isEmpty())
        assertEquals(0, fourth.inARow)
        assertEquals(emptyList<Milestone>(), fourth.milestones)
    }

    @Test
    fun sessionsRunFromTheirFirstStartToTheirLastFinishInTheOrderTaken() {
        val history = listOf(
            test("2026-12-03T21:00", session = "evening", minutes = 5),
            test("2026-12-03T09:00", session = "morning", minutes = 2),
            test("2026-12-03T09:10", session = "morning", passageId = "psalm", minutes = 3),
        )
        val summary = summary(history, listOf(passage("john"), passage("psalm")))
        assertEquals(listOf(at("2026-12-03T08:58"), at("2026-12-03T20:55")), summary.sessions.map { it.startedAt })
        assertEquals(listOf(at("2026-12-03T09:10"), at("2026-12-03T21:00")), summary.sessions.map { it.finishedAt })
        assertEquals(listOf("john", "psalm"), summary.sessions.first().tests.map { it.address })
    }

    @Test
    fun aLevelReachedInASessionShowsOnItsLastTestAtTheLevelBelow() {
        val john = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-12-03T09:11")))
        val history = listOf(
            test("2026-12-03T09:00", level = TestLevel.L10),
            test("2026-12-03T09:10", level = TestLevel.L11),
        )
        val tests = summary(history, listOf(john)).sessions.single().tests
        assertEquals(listOf(1, 1), tests.map { it.level })
        assertEquals(listOf(null, 2), tests.map { it.newLevel })
    }

    @Test
    fun aLevelReachedInAnotherSessionIsNotShown() {
        val john = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-12-03T21:00")))
        val history = listOf(
            test("2026-12-03T09:00", session = "morning"),
            test("2026-12-03T20:59", session = "evening"),
        )
        val sessions = summary(history, listOf(john)).sessions
        assertEquals(listOf(null), sessions.first().tests.map { it.newLevel })
        assertEquals(listOf(2), sessions.last().tests.map { it.newLevel })
    }

    @Test
    fun aSlipMarksItsTestWithTheWordsThatSlippedAndNoCount() {
        val history = listOf(
            test("2026-12-03T09:00", wrongWords = listOf(WrongWord(5, "word"), WrongWord(3, "x"), WrongWord(5, "worl"))),
            test("2026-12-03T09:05", errorCount = 2),
            test("2026-12-03T09:10"),
        )
        val tests = summary(history, listOf(passage("john"))).sessions.single().tests
        assertEquals(listOf(true, true, false), tests.map { it.slipped })
        assertEquals(listOf("loved", "world"), tests.first().slippedWords)
        assertTrue(tests[1].slippedWords.isEmpty())
    }

    @Test
    fun aDeletedPassageKeepsItsCardAndAMissingOneOnlyItsTime() {
        val history = listOf(
            test("2026-12-03T09:00", passageId = "gone", minutes = 2),
            test("2026-12-03T09:05", passageId = "lost", minutes = 3),
        )
        val summary = summary(history, listOf(passage("gone", deleted = true)))
        assertEquals(listOf("gone"), summary.sessions.single().tests.map { it.address })
        assertEquals(5 * minute, summary.timeMs)
        assertEquals(3, summary.verses)
        assertEquals(0, summary.score)
    }

    @Test
    fun theNearestDaysTrainedAroundTheDayAreKnown() {
        val history = listOf(test("2026-11-20T09:00"), test("2026-12-03T09:00"), test("2026-12-10T09:00"))
        val summary = summary(history, listOf(passage("john")))
        assertEquals(LocalDate.of(2026, 11, 20), summary.dayBefore)
        assertEquals(LocalDate.of(2026, 12, 10), summary.dayAfter)
        val first = summary(history, listOf(passage("john")), LocalDate.of(2026, 11, 20))
        assertNull(first.dayBefore)
    }

    @Test
    fun aDayNotTrainedHasNoSessions() {
        val summary = summary(listOf(test("2026-12-01T09:00")), listOf(passage("john")), LocalDate.of(2026, 12, 2))
        assertTrue(summary.sessions.isEmpty())
        assertEquals(0L, summary.timeMs)
        assertFalse(summary.dayBefore == null)
    }

    @Test
    fun theRunInARowEndsOnTheDayAndIsZeroOnADayNotTrained() {
        val history = listOf(
            test("2026-12-01T09:00"), test("2026-12-02T09:00"), test("2026-12-03T09:00"), test("2026-12-05T09:00"),
        )
        val passages = listOf(passage("john"))
        assertEquals(3, summary(history, passages, LocalDate.of(2026, 12, 3)).inARow)
        assertEquals(1, summary(history, passages, LocalDate.of(2026, 12, 5)).inARow)
        assertEquals(0, summary(history, passages, LocalDate.of(2026, 12, 4)).inARow)
    }

    @Test
    fun theWeekHoldsTrainedDaysFromMondayToSundayOnly() {
        val history = listOf(
            test("2026-11-29T09:00"), test("2026-11-30T09:00"), test("2026-12-03T09:00"),
            test("2026-12-06T09:00"), test("2026-12-07T09:00"),
        )
        val week = summary(history, listOf(passage("john")), LocalDate.of(2026, 12, 3)).trainedWeek
        assertEquals(setOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 6)), week)
    }

    @Test
    fun theMilestonesReachedOnTheDayAreShownOnItAndNoRecordIs() {
        val reached = at("2026-12-03T09:11")
        val passages = listOf(
            passage("john", reached = mapOf(PassageLevel.FIVE to reached)),
            passage("acts", reached = mapOf(PassageLevel.FIVE to reached)),
            passage("later", reached = mapOf(PassageLevel.FIVE to at("2026-12-04T09:00"))),
        )
        val history = listOf(
            test("2026-12-02T09:00", minutes = 5, session = "a"),
            test("2026-12-03T09:00", minutes = 50, session = "b"),
            test("2026-12-04T09:00", minutes = 1, session = "c"),
        )
        assertEquals(listOf(Milestone.VersesLearned(5)), summary(history, passages).milestones)
        assertEquals(listOf(Milestone.FirstTraining), summary(history, passages, LocalDate.of(2026, 12, 2)).milestones)
        assertEquals(emptyList<Milestone>(), summary(history, passages, LocalDate.of(2026, 12, 4)).milestones)
    }

    @Test
    fun aSessionNamesThePartOfTheDayItStartedIn() {
        val history = listOf(
            test("2026-12-03T09:00", session = "morning"),
            test("2026-12-03T21:00", session = "evening"),
        )
        val sessions = summary(history, listOf(passage("john"))).sessions
        assertEquals(listOf(DayPart.MORNING, DayPart.EVENING), sessions.map { it.part })
    }

    @Test
    fun theDayPartChangesAtFiveTwelveSeventeenAndTwentyTwo() {
        assertEquals(DayPart.NIGHT, DayPart.of(at("2026-12-03T04:59"), kyiv))
        assertEquals(DayPart.MORNING, DayPart.of(at("2026-12-03T05:00"), kyiv))
        assertEquals(DayPart.AFTERNOON, DayPart.of(at("2026-12-03T12:00"), kyiv))
        assertEquals(DayPart.EVENING, DayPart.of(at("2026-12-03T17:00"), kyiv))
        assertEquals(DayPart.NIGHT, DayPart.of(at("2026-12-03T22:00"), kyiv))
    }

    @Test
    fun theDaysSlippedPassagesAreToRepeatEachOnceAndOnlyThoseThatSlipped() {
        val history = listOf(
            test("2026-12-03T09:00", passageId = "john", errorCount = 1, session = "a"),
            test("2026-12-03T21:00", passageId = "john", errorCount = 2, session = "b"),
            test("2026-12-03T09:10", passageId = "psalm", session = "a"),
            test("2026-12-03T09:20", passageId = "acts", errorCount = 1, session = "a"),
        )
        val passages = listOf(passage("john"), passage("psalm"), passage("acts"))
        assertEquals(listOf(DayRepeat("john", "john"), DayRepeat("acts", "acts")), summary(history, passages).toRepeat)
        assertTrue(summary(history, passages, LocalDate.of(2026, 12, 4)).toRepeat.isEmpty())
    }

    @Test
    fun aDeletedPassageThatSlippedIsNotToRepeatButKeepsItsCard() {
        val history = listOf(test("2026-12-03T09:00", passageId = "gone", errorCount = 1))
        val summary = summary(history, listOf(passage("gone", deleted = true)))
        assertEquals(listOf("gone"), summary.sessions.single().tests.map { it.address })
        assertTrue(summary.toRepeat.isEmpty())
    }

    @Test
    fun aDayWhereAPassageRoseIsMarkedRose() {
        val john = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-12-03T09:11")))
        val risen = listOf(
            test("2026-12-03T09:00", level = TestLevel.L10),
            test("2026-12-03T09:10", level = TestLevel.L11),
        )
        assertEquals(listOf("john" to 2), summary(risen, listOf(john)).risen.map { it.passageId to it.newLevel })
        assertTrue(summary(listOf(test("2026-12-03T09:00")), listOf(passage("john"))).risen.isEmpty())
    }
}
