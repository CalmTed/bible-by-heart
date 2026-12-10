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
        address = Address(42, 3, 1, 3, 10), text = "", levelReachedAt = reached,
    )

    private var count = 0

    private fun test(passageId: String, finishedAt: Long, minutes: Long = 1) = HistoryEntry(
        id = "h${count++}", createdAt = finishedAt, sessionId = "s$finishedAt", passageId = passageId, level = TestLevel.L10,
        tries = listOf(TestTry(finishedAt - minutes * minute, finishedAt)), question = TestQuestion(), errorCount = 3,
    )

    private fun records(
        history: List<HistoryEntry> = emptyList(),
        passages: List<Passage> = emptyList(),
        verses: Int = 0,
    ) = StatsRecords.of(HistoryDays.of(history, kyiv), passages, null, verses, now, kyiv) { it.id }

    @Test
    fun theLongestTrainingIsTheDayWithTheMostTimeOfAll() {
        val history = listOf(
            test("p", at("2026-11-02T09:00"), minutes = 40),
            test("p", at("2026-11-02T10:00"), minutes = 5),
            test("p", at("2026-12-07T09:00"), minutes = 30),
        )
        assertEquals(DayRecord(LocalDate.of(2026, 11, 2), 45 * minute), records(history).longestTraining)
    }

    @Test
    fun noTrainingHasNoLongestDay() {
        assertNull(records().longestTraining)
    }

    @Test
    fun aPassageRisingSeveralLevelsOnOneDayCountsOnce() {
        val day = at("2026-12-02T10:00")
        val passages = listOf(
            passage("a", mapOf(PassageLevel.TWO to day, PassageLevel.THREE to day + minute)),
            passage("b", mapOf(PassageLevel.TWO to day)),
            passage("c", mapOf(PassageLevel.TWO to at("2026-12-01T10:00"))),
        )
        assertEquals(DayRecord(LocalDate.of(2026, 12, 2), 2), records(passages = passages).mostLevelUps)
    }

    @Test
    fun theLevelOneIsNotALevelUp() {
        val passages = listOf(passage("a", mapOf(PassageLevel.ONE to at("2026-12-02T10:00"))))
        assertNull(records(passages = passages).mostLevelUps)
    }

    @Test
    fun theNextVerseStepIsTheFirstAboveTheVersesMastered() {
        assertEquals(10, records(verses = 0).nextVerses)
        assertEquals(50, records(verses = 34).nextVerses)
        assertNull(records(verses = 50_000).nextVerses)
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
