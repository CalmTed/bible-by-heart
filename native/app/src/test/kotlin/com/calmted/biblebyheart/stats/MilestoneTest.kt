package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.stats.Milestone.Span
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestoneTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val minute = 60_000L

    private fun at(text: String, zone: ZoneId = kyiv): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private val now = at("2026-12-07T20:00")

    /** Ten verses, John 3:1–10. */
    private fun passage(id: String, reached: Map<PassageLevel, Long> = emptyMap(), deleted: Boolean = false) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = at("2025-01-01T00:00"), translationId = "kjv",
        address = Address(42, 3, 1, 3, 10), text = "", levelReachedAt = reached,
    )

    private var count = 0

    private fun test(finishedAt: Long, minutes: Long = 1) = HistoryEntry(
        id = "h${count++}", createdAt = finishedAt, sessionId = "s", passageId = "p", level = TestLevel.L10,
        tries = listOf(TestTry(finishedAt - minutes * minute, finishedAt)), question = TestQuestion(), errorCount = 3,
    )

    /** Days in a row ending today, or only up to yesterday when not [today]. */
    private fun streak(days: Int, today: Boolean = true) = Streak(days, today)

    private fun milestone(
        history: List<HistoryEntry> = emptyList(),
        passages: List<Passage> = emptyList(),
        streak: Streak = streak(1),
        now: Long = this.now,
    ) = Milestone.of(HistoryDays.of(history, kyiv), passages, streak, now, kyiv)

    /** The days in a row from [first] to today. */
    private fun daysSince(first: LocalDate): Int = (LocalDate.of(2026, 12, 7).toEpochDay() - first.toEpochDay() + 1).toInt()

    @Test
    fun aStreakClosesAMonthTheDayBeforeItsStartingDateComesAgain() {
        assertEquals(Milestone.StreakMonths(1), milestone(streak = streak(daysSince(LocalDate.of(2026, 11, 8)))))
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 11, 7)))))
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 11, 9)))))
    }

    @Test
    fun aStreakCountsWholeMonthsAndYears() {
        assertEquals(Milestone.StreakMonths(5), milestone(streak = streak(daysSince(LocalDate.of(2026, 7, 8)))))
        assertEquals(Milestone.StreakMonths(12), milestone(streak = streak(daysSince(LocalDate.of(2025, 12, 8)))))
        assertEquals(Milestone.StreakMonths(24), milestone(streak = streak(daysSince(LocalDate.of(2024, 12, 8)))))
    }

    @Test
    fun aStreakNotTrainedTodayIsNotCelebrated() {
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 11, 8)), today = false)))
    }

    @Test
    fun versesLearnedCelebrateTheStepPassedToday() {
        val yesterday = at("2026-12-06T10:00")
        val today = at("2026-12-07T10:00")
        val before = (1..2).map { passage("old$it", mapOf(PassageLevel.FIVE to yesterday)) }
        val reachedToday = passage("new", mapOf(PassageLevel.FIVE to today))
        assertEquals(Milestone.VersesLearned(25), milestone(passages = before + reachedToday))
        assertNull(milestone(passages = before))
    }

    @Test
    fun onlyTheHighestStepPassedTodayIsCelebrated() {
        val today = at("2026-12-07T10:00")
        val passages = (1..10).map { passage("p$it", mapOf(PassageLevel.FIVE to today)) }
        assertEquals(Milestone.VersesLearned(100), milestone(passages = passages))
    }

    @Test
    fun aLevelBelowFiveOrADeletedPassageAddsNoVerses() {
        val today = at("2026-12-07T10:00")
        assertNull(milestone(passages = listOf(passage("four", mapOf(PassageLevel.FOUR to today)))))
        assertNull(milestone(passages = listOf(passage("gone", mapOf(PassageLevel.FIVE to today), deleted = true))))
    }

    @Test
    fun verseStepsGoOnPastAThousand() {
        assertEquals(listOf(10, 25, 50, 100, 250, 500, 1000, 2500, 5000), Milestone.VERSE_STEPS.take(9))
    }

    private val lastMonth = listOf(test(at("2026-11-01T10:00"), minutes = 30), test(at("2026-11-20T10:00"), minutes = 20))

    @Test
    fun todaysTrainingLongerThanEveryDayOfTheMonthIsARecord() {
        val history = lastMonth + test(at("2026-12-07T10:00"), minutes = 25)
        assertEquals(Milestone.LongestTraining(Span.MONTH), milestone(history))
    }

    @Test
    fun aDayAsLongAsTodayInTheMonthLeavesNoRecord() {
        val history = lastMonth + test(at("2026-12-07T10:00"), minutes = 20)
        assertNull(milestone(history))
    }

    @Test
    fun aYearsRecordComesBeforeAMonths() {
        val history = listOf(test(at("2025-11-01T10:00"), minutes = 40)) + lastMonth + test(at("2026-12-07T10:00"), minutes = 25)
        assertEquals(Milestone.LongestTraining(Span.MONTH), milestone(history))
        val longer = history + test(at("2026-12-07T12:00"), minutes = 20)
        assertEquals(Milestone.LongestTraining(Span.YEAR), milestone(longer))
    }

    @Test
    fun noRecordBeforeTheTrainingReachesBackOverTheWholeMonth() {
        val history = listOf(test(at("2026-11-20T10:00"), minutes = 5), test(at("2026-12-07T10:00"), minutes = 25))
        assertNull(milestone(history))
    }

    @Test
    fun aFirstTrainingHoweverLongIsNoRecordButIsCelebratedAsTheFirst() {
        val history = listOf(test(at("2026-12-07T10:00"), minutes = 90), test(at("2026-12-07T15:00"), minutes = 30))
        assertEquals(listOf(Milestone.FirstTraining), Milestone.allOf(HistoryDays.of(history, kyiv), emptyList(), streak(1), now, kyiv))
    }

    @Test
    fun theFirstTrainingIsCelebratedOnlyOnItsDay() {
        val history = listOf(test(at("2026-12-06T10:00")), test(at("2026-12-07T10:00")))
        assertNull(milestone(history, streak = streak(2)))
        assertNull(milestone(listOf(test(at("2026-12-06T10:00"))), streak = streak(1, today = false)))
    }

    @Test
    fun mostPassagesUpALevelInADayIsARecord() {
        val history = lastMonth + test(at("2026-12-07T10:00"), minutes = 1)
        val passages = listOf(
            passage("a", mapOf(PassageLevel.TWO to at("2026-11-20T10:00"))),
            passage("b", mapOf(PassageLevel.TWO to at("2026-12-07T10:00"))),
            passage("c", mapOf(PassageLevel.ONE to at("2026-11-01T10:00"), PassageLevel.THREE to at("2026-12-07T11:00"))),
        )
        assertEquals(Milestone.MostLevelUps(Span.MONTH), milestone(history, passages))
        assertNull(milestone(history, passages.take(2)))
        assertNull(milestone(history, passages, now = at("2026-12-07T10:30")))
    }

    @Test
    fun allMilestonesOfTheDayComeInTheirOrder() {
        val today = at("2026-12-07T10:00")
        val history = lastMonth + test(today, minutes = 60)
        val learned = listOf(passage("p", mapOf(PassageLevel.FIVE to today)))
        val month = streak(daysSince(LocalDate.of(2026, 11, 8)))
        assertEquals(
            listOf(
                Milestone.StreakMonths(1),
                Milestone.VersesLearned(10),
                Milestone.LongestTraining(Span.MONTH),
                Milestone.MostLevelUps(Span.MONTH),
            ),
            Milestone.allOf(HistoryDays.of(history, kyiv), learned, month, now, kyiv),
        )
    }

    @Test
    fun theStreakComesFirstThenVersesThenTime() {
        val today = at("2026-12-07T10:00")
        val history = lastMonth + test(today, minutes = 60)
        val learned = listOf(passage("p", mapOf(PassageLevel.FIVE to today)))
        val month = streak(daysSince(LocalDate.of(2026, 11, 8)))
        assertEquals(Milestone.StreakMonths(1), milestone(history, learned, month))
        assertEquals(Milestone.VersesLearned(10), milestone(history, learned))
        assertEquals(Milestone.LongestTraining(Span.MONTH), milestone(history))
    }

    @Test
    fun nothingTrainedTodayIsNothingReached() {
        assertNull(milestone(lastMonth, streak = streak(0, today = false)))
    }
}
