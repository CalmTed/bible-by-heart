package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.Milestone
import com.calmted.biblebyheart.stats.Streak
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinishMilestoneTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private val now = at("2026-12-07T20:00")
    private val morning = at("2026-12-07T09:00")
    private val evening = at("2026-12-07T19:00")
    private val lastWeek = at("2026-11-30T10:00")

    /** Ten verses, John 3:1–10, at level 5 since [reachedFive] when it is given. */
    private fun passage(id: String, reachedFive: Long? = null) = Passage(
        id = id, updatedAt = 1L, createdAt = at("2025-01-01T00:00"), translationId = "kjv",
        address = Address(42, 3, 1, 3, 10), text = "",
        level = if (reachedFive != null) PassageLevel.FIVE else PassageLevel.ONE,
        levelReachedAt = reachedFive?.let { mapOf(PassageLevel.FIVE to it) }.orEmpty(),
    )

    private var count = 0

    private fun test(session: String, finishedAt: Long) = HistoryEntry(
        id = "h${count++}", createdAt = finishedAt, sessionId = session, passageId = "p", level = TestLevel.L10,
        tries = listOf(TestTry(finishedAt - 1000, finishedAt)), question = TestQuestion(), errorCount = 0,
    )

    /** Days in a row that close a month on the day trained: thirty, from the 8th of November, once today is trained. */
    private val streakAt = { days: HistoryDays, time: Long ->
        val today = Instant.ofEpochMilli(time).atZone(kyiv).toLocalDate() in days.days
        Streak(if (today) 30 else 29, today)
    }

    private fun milestone(history: List<HistoryEntry>, passages: List<Passage>, session: String = "evening") =
        FinishSummary.milestoneOf(
            HistoryDays.of(history, kyiv), history.filter { it.sessionId == session }, history,
            { id -> history.filter { it.sessionId == id } }, passages, streakAt, now, kyiv,
        )

    @Test
    fun theDaysFirstSessionReachesTheStreaksMonth() {
        val history = listOf(test("last week", lastWeek), test("evening", evening))
        assertEquals(Milestone.StreakMonths(1), milestone(history, emptyList()))
    }

    @Test
    fun aMilestoneAnEarlierSessionReachedTodayIsNotThisSessions() {
        val history = listOf(test("last week", lastWeek), test("morning", morning), test("evening", evening))
        assertNull(milestone(history, listOf(passage("p", reachedFive = morning + 1))))
        assertEquals(Milestone.StreakMonths(1), milestone(history, emptyList(), session = "morning"))
    }

    @Test
    fun aSessionAfterAnotherTodayCelebratesWhatItReachedItself() {
        val history = listOf(test("last week", lastWeek), test("morning", morning), test("evening", evening))
        assertEquals(Milestone.VersesLearned(5), milestone(history, listOf(passage("p", reachedFive = evening + 1))))
    }

    @Test
    fun aLaterSessionsMilestoneIsNotThisSessions() {
        // Yesterday's finish screen, seen again today after the evening's session closed the month.
        val history = listOf(test("last week", lastWeek), test("yesterday", at("2026-12-06T09:00")), test("evening", evening))
        assertNull(milestone(history, emptyList(), session = "yesterday"))
    }

    @Test
    fun aNewcomersFirstSessionIsCelebratedAndTheSecondOfThatDayIsNot() {
        val history = listOf(test("morning", morning), test("evening", evening))
        assertEquals(Milestone.FirstTraining, milestone(history, emptyList(), session = "morning"))
        assertNull(milestone(history, emptyList(), session = "evening"))
    }

    @Test
    fun aSessionNotInTheHistoryReachedNothing() {
        val history = listOf(test("last week", lastWeek), test("evening", evening))
        assertNull(milestone(history, emptyList(), session = "gone"))
    }
}
