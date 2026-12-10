package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.Streak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class HomeSummaryTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String, zone: ZoneId = kyiv): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun test(finishedAt: Long) = HistoryEntry(
        id = "h$finishedAt", createdAt = finishedAt, sessionId = "s", passageId = "p",
        level = TestLevel.L10, tries = listOf(TestTry(finishedAt - 1000, finishedAt)), question = TestQuestion(),
        errorCount = 0,
    )

    private fun summary(
        vararg history: HistoryEntry,
        now: Long = at("2026-12-06T09:00"),
        zone: ZoneId = kyiv,
        copiedAt: Long? = null,
        movedAt: Long? = null,
    ) = HomeSummary.of(HistoryDays.of(history.toList(), zone), hasPassages = true, copiedAt, movedAt, now, zone)

    @Test
    fun daysTrainedUpToTodayAreInARowAndTodayIsMarked() {
        val home = summary(test(at("2026-12-05T20:00")), test(at("2026-12-06T08:00")))
        assertEquals(Streak(2, today = true), home.streak)
    }

    @Test
    fun beforeTodaysTrainingTheRowUpToYesterdayStillCountsButTodayIsNotMarked() {
        val home = summary(test(at("2026-12-04T20:00")), test(at("2026-12-05T20:00")))
        assertEquals(Streak(2, today = false), home.streak)
    }

    @Test
    fun todayIsTheDayWhereThePhoneIsNow() {
        // 23:30 in Kyiv is already the next day in Tokyo.
        val late = test(at("2026-12-05T23:30"))
        val now = at("2026-12-06T09:00", ZoneId.of("Asia/Tokyo"))
        assertTrue(summary(late, now = now, zone = kyiv).streak.today.not())
        assertTrue(summary(late, now = now, zone = ZoneId.of("Asia/Tokyo")).streak.today)
    }

    @Test
    fun timeKeptFromTheOldAppsDailyCopyCountsAsTrained() {
        val copiedAt = at("2026-12-05T10:00")
        val movedAt = at("2026-12-06T08:00")
        val home = summary(test(at("2026-12-04T20:00")), copiedAt = copiedAt, movedAt = movedAt)
        assertEquals(Streak(3, today = true), home.streak)
        assertEquals(Streak(1, today = false), summary(test(at("2026-12-05T20:00"))).streak)
    }

    @Test
    fun aCopyWithoutAMoveKeepsNothing() {
        val home = summary(copiedAt = at("2026-12-05T10:00"))
        assertEquals(Streak(0, today = false), home.streak)
    }

    @Test
    fun whetherThereArePassagesIsPassedOn() {
        assertFalse(HomeSummary.of(HistoryDays.NONE, hasPassages = false, null, null, 0L, kyiv).hasPassages)
        assertTrue(HomeSummary.of(HistoryDays.NONE, hasPassages = true, null, null, 0L, kyiv).hasPassages)
    }
}
