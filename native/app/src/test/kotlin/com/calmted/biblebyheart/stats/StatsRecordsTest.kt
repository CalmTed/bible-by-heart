package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsRecordsTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val minute = 60_000L

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private val now = at("2026-12-08T12:00")

    private fun passage(
        id: String,
        reached: Map<PassageLevel, Long> = emptyMap(),
        deleted: Boolean = false,
    ) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = at("2025-01-01T00:00"), translationId = "kjv",
        address = Address(42, 3, 1, 3, 10), text = "", level = reached.keys.maxByOrNull { it.number } ?: PassageLevel.ONE, levelReachedAt = reached,
    )

    private var count = 0

    private fun test(passageId: String, finishedAt: Long, minutes: Long = 1) = HistoryEntry(
        id = "h${count++}", createdAt = finishedAt, sessionId = "s$finishedAt", passageId = passageId, level = TestLevel.L10,
        tries = listOf(TestTry(finishedAt - minutes * minute, finishedAt)), question = TestQuestion(), errorCount = 3,
    )

    private fun records(
        history: List<HistoryEntry> = emptyList(),
        passages: List<Passage> = emptyList(),
        streak: Streak = Streak(0, false),
    ) = StatsRecords.of(HistoryDays.of(history, kyiv), passages, streak, now, kyiv) { it.id }

    @Test
    fun theRecordsShowTheWayToTheNextMilestoneOfEachKind() {
        val learned = at("2026-12-01T10:00")
        val passages = (1..3).map { passage("p$it", mapOf(PassageLevel.FIVE to learned)) }
        val history = listOf(test("p1", at("2026-12-07T09:00"), minutes = 90))
        assertEquals(
            listOf(
                Milestone.Progress(Milestone.StreakDays(10), 2, 10),
                Milestone.Progress(Milestone.VersesLearned(50), 30, 50),
                Milestone.Progress(Milestone.PassagesLearned(5), 3, 5),
                Milestone.Progress(Milestone.TrainingHours(5), 90 * minute, 5 * 60 * minute),
                Milestone.Progress(Milestone.Repetitions(100), 1, 100),
            ),
            records(history, passages, Streak(2, today = false)).milestones,
        )
    }

    @Test
    fun recentLevelUpsAreNewestFirstAndLeaveOutLevelOneDeletedAndFuture() {
        val passages = listOf(
            passage("john", mapOf(PassageLevel.ONE to at("2026-12-01T10:00"), PassageLevel.TWO to at("2026-12-05T10:00"))),
            passage("psalm", mapOf(PassageLevel.FIVE to at("2026-12-07T10:00"))),
            passage("gone", mapOf(PassageLevel.FOUR to at("2026-12-07T11:00")), deleted = true),
            passage("romans", mapOf(PassageLevel.THREE to at("2026-12-02T10:00"))),
            passage("later", mapOf(PassageLevel.TWO to at("2026-12-09T10:00"))),
            passage("isaiah", mapOf(PassageLevel.TWO to at("2026-11-20T10:00"))),
        )
        assertEquals(
            listOf("psalm" to PassageLevel.FIVE, "john" to PassageLevel.TWO, "romans" to PassageLevel.THREE),
            records(passages = passages).recentLevelUps.map { it.name to it.level },
        )
    }
}
