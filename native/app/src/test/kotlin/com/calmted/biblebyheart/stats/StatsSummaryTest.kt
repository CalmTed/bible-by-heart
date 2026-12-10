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
import org.junit.Test

class StatsSummaryTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(kyiv).toInstant().toEpochMilli()

    private val now = at("2026-12-08T12:00")

    private fun passage(id: String, address: Address, level: PassageLevel = PassageLevel.ONE, deleted: Boolean = false) = Passage(
        id = id, updatedAt = 1L, createdAt = 1L, translationId = "kjv", address = address, text = "", level = level, deleted = deleted,
    )

    private val john = passage("john", Address(42, 3, 16, 3, 18))
    private val psalm = passage("psalm", Address(18, 23, 1, 23, 6), PassageLevel.THREE)
    private val romans = passage("romans", Address(44, 8, 28), PassageLevel.THREE)

    private var count = 0

    private fun test(passageId: String, finishedAt: Long) = HistoryEntry(
        id = "h${count++}", createdAt = finishedAt, sessionId = "s$finishedAt", passageId = passageId,
        level = TestLevel.L10, tries = listOf(TestTry(finishedAt - 60_000, finishedAt)), question = TestQuestion(), errorCount = 2,
    )

    private fun summary(history: List<HistoryEntry> = emptyList(), passages: List<Passage> = listOf(john, psalm, romans), kept: LongRange? = null) =
        StatsSummary.of(HistoryDays.of(history, kyiv), emptyMap(), passages, kept, now, kyiv, { "" }) { it.id }

    @Test
    fun everyLevelIsListedWithThePassagesSetToItNow() {
        assertEquals(
            mapOf(
                PassageLevel.ONE to PassageCount(1, 3),
                PassageLevel.TWO to PassageCount(0, 0),
                PassageLevel.THREE to PassageCount(2, 7),
                PassageLevel.FOUR to PassageCount(0, 0),
                PassageLevel.FIVE to PassageCount(0, 0),
            ),
            summary().byLevel,
        )
    }

    @Test
    fun aDeletedPassageIsInNoLevelButItsTestsStillCountTheirVerses() {
        val gone = passage("gone", Address(18, 23, 1, 23, 2), PassageLevel.FIVE, deleted = true)
        val summary = summary(listOf(test("gone", at("2026-12-08T09:00"))), listOf(gone))
        assertEquals(PassageCount(0, 0), summary.byLevel[PassageLevel.FIVE])
        assertEquals(2, summary.days.recent.last().total)
    }

    @Test
    fun theDaysCountTheRunTheLongestRunAndEveryDayTrained() {
        val history = listOf(
            "2026-11-01T09:00", "2026-11-02T09:00", "2026-11-03T09:00",
            "2026-12-07T09:00", "2026-12-08T09:00", "2026-12-08T10:00",
        ).map { test("john", at(it)) }
        val days = summary(history).days
        assertEquals(2, days.inARow)
        assertEquals(3, days.longest)
        assertEquals(5, days.trained)
    }

    @Test
    fun theOldAppsKeptTimeCountsAsTrainedAsOnHome() {
        val kept = at("2026-12-06T20:00")..at("2026-12-07T08:00")
        val days = summary(listOf(test("john", at("2026-12-08T09:00"))), kept = kept).days
        assertEquals(3, days.inARow)
    }

    @Test
    fun theHeatmapDaysRunFromAYearBackToTodayWithTheirVerses() {
        val history = listOf(test("john", at("2026-12-08T09:00")), test("psalm", at("2026-12-08T10:00")), test("romans", at("2026-12-01T10:00")))
        val recent = summary(history).days.recent
        assertEquals(StatsSummary.HEATMAP_WEEKS * 7, recent.size)
        assertEquals(LocalDate.of(2026, 12, 8), recent.last().date)
        assertEquals(LocalDate.of(2026, 12, 8).minusDays(StatsSummary.HEATMAP_WEEKS * 7L - 1), recent.first().date)
        assertEquals(DayTotal(LocalDate.of(2026, 12, 8), 3 + 6, true), recent.last())
        assertEquals(DayTotal(LocalDate.of(2026, 12, 1), 1, true), recent[recent.size - 8])
        assertEquals(DayTotal(LocalDate.of(2026, 12, 7), 0, false), recent[recent.size - 2])
    }

    @Test
    fun timeIsWrittenAsHoursMinutesAndSeconds() {
        assertEquals("00:00:00", clockTime(0))
        assertEquals("00:00:00", clockTime(-5000))
        assertEquals("01:05:09", clockTime((3600 + 5 * 60 + 9) * 1000L + 999))
        assertEquals("100:00:00", clockTime(100 * 3600 * 1000L))
    }

    @Test
    fun aChangeAlwaysShowsItsSign() {
        assertEquals("+3", signed(3))
        assertEquals("+0", signed(0))
        assertEquals("-2", signed(-2))
    }
}
