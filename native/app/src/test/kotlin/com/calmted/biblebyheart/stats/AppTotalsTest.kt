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

class AppTotalsTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val newYork = ZoneId.of("America/New_York")
    private val minute = 60_000L

    private fun at(text: String, zone: ZoneId = kyiv): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private val now = at("2026-12-06T12:00")

    private fun passage(
        id: String,
        address: Address = Address(42, 3, 16, 3, 18),
        createdAt: Long = at("2026-01-01T00:00"),
        reached: Map<PassageLevel, Long> = emptyMap(),
        translationId: String? = "kjv",
        deleted: Boolean = false,
    ) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = createdAt, translationId = translationId,
        address = address, text = "", levelReachedAt = reached,
    )

    private var count = 0

    private fun test(
        finishedAt: Long,
        minutes: Long = 1,
        session: String = "s",
        level: TestLevel = TestLevel.L10,
        vararg moreTries: Long,
    ): HistoryEntry {
        val first = TestTry(finishedAt - minutes * minute, finishedAt)
        val tries = listOf(first) + moreTries.map { TestTry(finishedAt, finishedAt + it * minute) }
        return HistoryEntry(
            id = "h${count++}", createdAt = tries.last().finishedAt, sessionId = session, passageId = "john",
            level = level, tries = tries, question = TestQuestion(), errorCount = 4,
        )
    }

    private fun totals(
        vararg history: HistoryEntry,
        passages: List<Passage> = emptyList(),
        now: Long = this.now,
        zone: ZoneId = kyiv,
    ) = AppTotals.of(HistoryDays.of(history.toList(), zone), passages, now, zone)

    @Test
    fun noTrainingIsAllZeros() {
        val totals = totals()
        assertEquals(0L, totals.timeMs)
        assertEquals(0, totals.sessions)
        assertEquals(Average(0, 0), totals.dayAverage)
        assertEquals(0, totals.score)
        assertEquals(0, totals.scoreChange)
    }

    @Test
    fun timeAddsUpEveryTryOfEveryTest() {
        val totals = totals(test(at("2026-12-01T09:00"), 2, "a", TestLevel.L10, 3), test(at("2026-12-01T10:00"), 5, "b"))
        assertEquals(10 * minute, totals.timeMs)
    }

    @Test
    fun sessionsAreCountedOnce() {
        val totals = totals(
            test(at("2026-12-01T09:00"), 2, "a"), test(at("2026-12-01T09:05"), 4, "a"),
            test(at("2026-12-02T09:00"), 3, "b"),
        )
        assertEquals(2, totals.sessions)
    }

    @Test
    fun theDayAverageSkipsTheDaysNotTrained() {
        // Ten minutes on 1 December, twenty on the 5th: fifteen a day, not thirty over five days.
        val totals = totals(test(at("2026-12-01T09:00"), 10), test(at("2026-12-05T09:00"), 20))
        assertEquals(15 * minute, totals.dayAverage.ms)
    }

    @Test
    fun theChangeComparesTheAverageNowWithTheAverageBeforeThisMonth() {
        // Before December: 10 a day; now (10 + 10 + 40) / 3 = 20 a day, so half of today's average is this month's.
        val totals = totals(
            test(at("2026-11-20T09:00"), 10), test(at("2026-11-21T09:00"), 10),
            test(at("2026-12-02T09:00"), 40),
        )
        assertEquals(Average(20 * minute, 50), totals.dayAverage)
    }

    @Test
    fun aMonthBelowTheAverageGivesANegativeChange() {
        val totals = totals(test(at("2026-11-20T09:00"), 30), test(at("2026-12-02T09:00"), 10))
        assertEquals(Average(20 * minute, -50), totals.dayAverage)
    }

    @Test
    fun withNothingBeforeThisMonthTheWholeAverageIsTheChange() {
        val totals = totals(test(at("2026-12-02T09:00"), 10))
        assertEquals(100, totals.dayAverage.changePercent)
    }

    @Test
    fun aLateEveningCountsForThatEveningInThePersonsZone() {
        // 23:30 in New York is already the next day in Kyiv: two tests on one New York day, two days in Kyiv.
        val history = arrayOf(test(at("2026-12-02T09:00", newYork), 10), test(at("2026-12-02T23:30", newYork), 10))
        assertEquals(20 * minute, totals(*history, zone = newYork).dayAverage.ms)
        assertEquals(10 * minute, totals(*history, zone = kyiv).dayAverage.ms)
    }

    @Test
    fun aTestCountsForTheDayItsLastTryFinished() {
        // Started on 30 November, finished just after midnight on 1 December: it is this month's.
        val late = test(at("2026-11-30T23:50"), 5, "s", TestLevel.L10, 20)
        assertEquals(100, totals(late).dayAverage.changePercent)
    }

    @Test
    fun theScoreIsTheVersesTimesTheLevelsClimbed() {
        val john = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-02-01T00:00"), PassageLevel.THREE to at("2026-03-01T00:00")))
        val psalm = passage("psalm", Address(18, 23, 1), reached = mapOf(PassageLevel.FIVE to at("2026-04-01T00:00")))
        val fresh = passage("fresh", Address(1, 1, 1))
        // John 3:16-18 at level 3: 3 × 2 × 2; Psalm 23:1 at level 5: 1 × 4 × 2; a passage at level 1 adds nothing.
        assertEquals(12 + 8, totals(passages = listOf(john, psalm, fresh)).score)
    }

    @Test
    fun theScoreCountsVersesInThePassagesOwnNumbering() {
        // Daniel 3:1-4:1 is 31 verses in the KJV and 101 in the Synodal.
        val reached = mapOf(PassageLevel.TWO to at("2026-02-01T00:00"))
        val kjv = passage("kjv", Address(26, 3, 1, 4, 1), reached = reached)
        val synodal = passage("syn", Address(26, 3, 1, 4, 1), reached = reached, translationId = "rus-syn")
        assertEquals(31 * 2 + 101 * 2, totals(passages = listOf(kjv, synodal)).score)
    }

    @Test
    fun theScoreChangeIsWhatTheLastMonthAdded() {
        val john = passage(
            "john",
            reached = mapOf(PassageLevel.TWO to at("2026-10-01T00:00"), PassageLevel.FOUR to at("2026-11-20T00:00")),
        )
        // A month before 6 December noon is 6 November noon: John was at level 2 then.
        val added = passage("added", Address(18, 23, 1), createdAt = at("2026-11-10T00:00"), reached = mapOf(PassageLevel.TWO to at("2026-11-11T00:00")))
        val totals = totals(passages = listOf(john, added))
        assertEquals(3 * 3 * 2 + 1 * 2, totals.score)
        assertEquals(totals.score - 3 * 1 * 2, totals.scoreChange)
    }

    @Test
    fun aMonthBackFromTheThirtyFirstEndsOnTheLastDayOfTheShorterMonth() {
        val reached = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-11-30T18:00")))
        // A month before 31 December noon is 30 November noon, before the level was reached.
        assertEquals(6, totals(passages = listOf(reached), now = at("2026-12-31T12:00")).scoreChange)
        // A month before 30 December 20:00 is 30 November 20:00, after it.
        assertEquals(0, totals(passages = listOf(reached), now = at("2026-12-30T20:00")).scoreChange)
    }

    @Test
    fun aDeletedPassageLeavesTheScoreButItsTestsStillCount() {
        val gone = passage("john", reached = mapOf(PassageLevel.THREE to at("2026-02-01T00:00")), deleted = true)
        val totals = totals(test(at("2026-12-02T09:00"), 10), passages = listOf(gone))
        assertEquals(0, totals.score)
        assertEquals(10 * minute, totals.timeMs)
    }

    @Test
    fun levelsReachedLaterThanNowDoNotCount() {
        val ahead = passage("john", reached = mapOf(PassageLevel.TWO to at("2026-12-07T00:00")))
        assertEquals(0, totals(passages = listOf(ahead)).score)
    }
}
