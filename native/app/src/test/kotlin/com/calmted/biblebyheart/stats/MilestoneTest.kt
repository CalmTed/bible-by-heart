package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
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
        address = Address(42, 3, 1, 3, 10), text = "", level = reached.keys.maxByOrNull { it.number } ?: PassageLevel.ONE, levelReachedAt = reached,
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
        assertEquals(Milestone.StreakMonths(12), milestone(streak = streak(daysSince(LocalDate.of(2025, 12, 8)))))
        assertEquals(Milestone.StreakMonths(24), milestone(streak = streak(daysSince(LocalDate.of(2024, 12, 8)))))
    }

    @Test
    fun aStreakNotTrainedTodayIsNotCelebrated() {
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 11, 8)), today = false)))
    }

    @Test
    fun aStreakCelebratesTenDaysFiveHundredAndAThousand() {
        assertEquals(Milestone.StreakDays(10), milestone(streak = streak(10)))
        assertEquals(Milestone.StreakDays(500), milestone(streak = streak(500)))
        assertEquals(Milestone.StreakDays(1000), milestone(streak = streak(1000)))
        assertNull(milestone(streak = streak(11)))
        assertNull(milestone(streak = streak(100)))
    }

    @Test
    fun aStreakCelebratesOneAndSixMonthsAndWholeYearsOnly() {
        assertEquals(Milestone.StreakMonths(6), milestone(streak = streak(daysSince(LocalDate.of(2026, 6, 8)))))
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 7, 8)))))
        assertNull(milestone(streak = streak(daysSince(LocalDate.of(2026, 3, 8)))))
        assertEquals(Milestone.StreakMonths(36), milestone(streak = streak(daysSince(LocalDate.of(2023, 12, 8)))))
    }

    @Test
    fun theStreakStepsInOrderAreTheWholeNumbersAsked() {
        assertEquals(listOf(1, 6, 12, 24, 36), Milestone.streakMonths(36))
        assertEquals(listOf(10, 500, 1000), Milestone.STREAK_DAYS)
    }

    @Test
    fun versesLearnedCelebrateTheStepPassedToday() {
        val yesterday = at("2026-12-06T10:00")
        val today = at("2026-12-07T10:00")
        val before = listOf(passage("old", mapOf(PassageLevel.FIVE to yesterday)))
        val reachedToday = passage("new", mapOf(PassageLevel.FIVE to today))
        assertEquals(Milestone.VersesLearned(20), milestone(passages = before + reachedToday))
        assertNull(milestone(passages = before))
    }

    @Test
    fun onlyTheLargestStepPassedTodayIsCelebrated() {
        val today = at("2026-12-07T10:00")
        val passages = (1..3).map { passage("p$it", mapOf(PassageLevel.FIVE to today)) }
        assertEquals(Milestone.VersesLearned(20), milestone(passages = passages))
    }

    @Test
    fun aLevelBelowFiveOrADeletedPassageAddsNoVerses() {
        val today = at("2026-12-07T10:00")
        assertNull(milestone(passages = listOf(passage("four", mapOf(PassageLevel.FOUR to today)))))
        assertNull(milestone(passages = listOf(passage("gone", mapOf(PassageLevel.FIVE to today), deleted = true))))
    }

    @Test
    fun aPassageThatDroppedBelowFiveAddsNoVerses() {
        val today = at("2026-12-07T10:00")
        val dropped = passage("dropped", mapOf(PassageLevel.FIVE to today)).copy(level = PassageLevel.FOUR)
        assertEquals(Milestone.VersesLearned(5), milestone(passages = listOf(dropped, passage("kept", mapOf(PassageLevel.FIVE to today)))))
    }

    @Test
    fun theStepsOfVersesAndPassagesBeginAtFiveTwentyFiftyAndAHundred() {
        assertEquals(listOf(5, 20, 50, 100), Milestone.VERSE_STEPS.take(4))
        assertEquals(listOf(5, 20, 50, 100), Milestone.PASSAGE_STEPS.take(4))
    }

    @Test
    fun passagesLearnedCelebrateTheStepPassedToday() {
        val yesterday = at("2026-12-06T10:00")
        val today = at("2026-12-07T10:00")
        val passages = (1..4).map { passage("old$it", mapOf(PassageLevel.FIVE to yesterday)) } +
            passage("new", mapOf(PassageLevel.FIVE to today))
        assertEquals(
            listOf(Milestone.VersesLearned(50), Milestone.PassagesLearned(5)),
            Milestone.allOf(HistoryDays.NONE, passages, streak(1), now, kyiv),
        )
    }

    private val lastMonth = listOf(test(at("2026-11-01T10:00"), minutes = 30), test(at("2026-11-20T10:00"), minutes = 20))

    @Test
    fun theHoursOfAllTrainingAreCelebratedOnTheDayTheyPassAWholeStep() {
        assertEquals(Milestone.TrainingHours(1), milestone(lastMonth + test(at("2026-12-07T10:00"), minutes = 10)))
        assertNull(milestone(lastMonth + test(at("2026-12-07T10:00"), minutes = 9)))
        assertNull(milestone(lastMonth + test(at("2026-12-06T10:00"), minutes = 10) + test(at("2026-12-07T10:00"), minutes = 10)))
    }

    @Test
    fun theRepetitionsOfAllTrainingAreCelebratedAtAHundred() {
        val earlier = (1..99).map { test(at("2026-11-01T10:00") + it * minute, minutes = 0) }
        assertEquals(Milestone.Repetitions(100), milestone(earlier + test(at("2026-12-07T10:00"), minutes = 0)))
        assertNull(milestone(earlier.drop(1) + test(at("2026-12-07T10:00"), minutes = 0)))
    }

    @Test
    fun aLongTrainingOrManyLevelsInADayIsNoMilestone() {
        val history = lastMonth + test(at("2026-12-07T10:00"), minutes = 5)
        val passages = listOf(
            passage("a", mapOf(PassageLevel.TWO to at("2026-12-07T10:00"))),
            passage("b", mapOf(PassageLevel.THREE to at("2026-12-07T10:00"))),
        )
        assertEquals(emptyList<Milestone>(), Milestone.allOf(HistoryDays.of(history, kyiv), passages, streak(1), now, kyiv))
    }

    @Test
    fun aFirstTrainingIsCelebratedAsTheFirst() {
        val history = listOf(test(at("2026-12-07T10:00"), minutes = 20), test(at("2026-12-07T15:00"), minutes = 30))
        assertEquals(listOf(Milestone.FirstTraining), Milestone.allOf(HistoryDays.of(history, kyiv), emptyList(), streak(1), now, kyiv))
    }

    @Test
    fun theFirstTrainingIsCelebratedOnlyOnItsDay() {
        val history = listOf(test(at("2026-12-06T10:00")), test(at("2026-12-07T10:00")))
        assertNull(milestone(history, streak = streak(2)))
        assertNull(milestone(listOf(test(at("2026-12-06T10:00"))), streak = streak(1, today = false)))
    }

    @Test
    fun allMilestonesOfTheDayComeInTheirOrder() {
        val today = at("2026-12-07T10:00")
        val earlier = (1..99).map { test(at("2026-11-01T10:00") + it * minute, minutes = 0) }
        val history = lastMonth + earlier.drop(2) + test(today, minutes = 60)
        val learned = (1..5).map { passage("p$it", mapOf(PassageLevel.FIVE to today)) }
        val month = streak(daysSince(LocalDate.of(2026, 11, 8)))
        assertEquals(
            listOf(
                Milestone.StreakMonths(1),
                Milestone.VersesLearned(50),
                Milestone.PassagesLearned(5),
                Milestone.TrainingHours(1),
                Milestone.Repetitions(100),
            ),
            Milestone.allOf(HistoryDays.of(history, kyiv), learned, month, now, kyiv),
        )
        assertEquals(Milestone.StreakMonths(1), milestone(history, learned, month))
    }

    @Test
    fun theWayToTheNextStreakStepCountsTheRunsOwnMonths() {
        // A run from the 8th of November, trained today, the 7th of December: thirty days, one month.
        val progress = Milestone.progress(HistoryDays.NONE, emptyList(), streak(30), now, kyiv).first()
        assertEquals(Milestone.Progress(Milestone.StreakMonths(6), 30, 181L), progress)
    }

    @Test
    fun aKindPastItsLastStepHasNoNextMilestone() {
        val learned = at("2026-12-01T10:00")
        val passages = (1..1001).map { passage("p$it", mapOf(PassageLevel.FIVE to learned)) }
        val kinds = Milestone.progress(HistoryDays.NONE, passages, streak(0, today = false), now, kyiv).map { it.next::class }
        assertEquals(
            listOf(Milestone.StreakDays::class, Milestone.VersesLearned::class, Milestone.TrainingHours::class, Milestone.Repetitions::class),
            kinds,
        )
    }

    @Test
    fun nothingTrainedTodayIsNothingReached() {
        assertNull(milestone(lastMonth, streak = streak(0, today = false)))
    }
}
