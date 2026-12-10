package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.oldapp.OldAppCopy
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TrainedDaysTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val newYork = ZoneId.of("America/New_York")
    private val today = LocalDate.of(2026, 12, 6)

    private fun at(text: String, zone: ZoneId = kyiv): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun test(vararg finishedAt: Long) = HistoryEntry(
        id = "h${finishedAt.last()}", createdAt = finishedAt.last(), sessionId = "s", passageId = "p",
        level = TestLevel.L10, tries = finishedAt.map { TestTry(it - 1000, it) }, question = TestQuestion(),
        errorCount = 0,
    )

    private fun days(vararg history: HistoryEntry, zone: ZoneId = kyiv, kept: LongRange? = null) =
        TrainedDays.of(HistoryDays.of(history.toList(), zone), zone, kept)

    @Test
    fun noHistoryHasNoStreak() {
        assertEquals(Streak(0, false), days().streak(today))
        assertEquals(0, days().bestRun()?.days ?: 0)
    }

    @Test
    fun daysInARowEndingTodayAreTheStreak() {
        val trained = days(
            test(at("2026-12-04T09:00")), test(at("2026-12-05T22:00")),
            test(at("2026-12-06T07:00")), test(at("2026-12-06T08:00")),
        )
        assertEquals(Streak(3, true), trained.streak(today))
    }

    @Test
    fun aStreakEndingYesterdayIsStillAlive() {
        val trained = days(test(at("2026-12-04T09:00")), test(at("2026-12-05T09:00")))
        assertEquals(Streak(2, false), trained.streak(today))
    }

    @Test
    fun aWholeMissedDayEndsTheStreak() {
        val trained = days(test(at("2026-12-03T09:00")), test(at("2026-12-04T09:00")))
        assertEquals(Streak(0, false), trained.streak(today))
    }

    @Test
    fun aGapBeforeTheStreakIsNotCounted() {
        val trained = days(test(at("2026-12-01T09:00")), test(at("2026-12-05T09:00")), test(at("2026-12-06T09:00")))
        assertEquals(Streak(2, true), trained.streak(today))
    }

    @Test
    fun aTestCountsForTheDayItsLastTryFinished() {
        val trained = days(test(at("2026-12-05T23:59"), at("2026-12-06T00:01")))
        assertEquals(Streak(1, true), trained.streak(today))
    }

    @Test
    fun anEveningTestWestOfGreenwichCountsForThatEvening() {
        // 20:00 in New York is already the next day in UTC.
        val trained = days(test(at("2026-12-05T20:00", newYork)), test(at("2026-12-06T20:00", newYork)), zone = newYork)
        assertEquals(Streak(2, true), trained.streak(today))
    }

    @Test
    fun theSameMomentIsADifferentDayInAnotherZone() {
        val moment = at("2026-12-06T01:00")
        assertEquals(Streak(1, true), days(test(moment)).streak(today))
        assertEquals(Streak(1, false), days(test(moment), zone = newYork).streak(today))
    }

    @Test
    fun daysAroundTheSpringClockChangeStayInARow() {
        // 29 March 2026 lasts 23 hours in Kyiv.
        val trained = days(
            test(at("2026-03-28T23:30")), test(at("2026-03-29T00:10")),
            test(at("2026-03-30T00:05")), test(at("2026-03-30T23:50")),
        )
        assertEquals(Streak(3, true), trained.streak(LocalDate.of(2026, 3, 30)))
    }

    @Test
    fun daysAroundTheAutumnClockChangeStayInARow() {
        // 25 October 2026 lasts 25 hours in Kyiv.
        val trained = days(test(at("2026-10-24T23:50")), test(at("2026-10-25T23:50")), test(at("2026-10-26T00:05")))
        assertEquals(Streak(3, true), trained.streak(LocalDate.of(2026, 10, 26)))
    }

    @Test
    fun theBestStreakIsTheLongestRunAnywhere() {
        val trained = days(
            test(at("2026-11-01T09:00")), test(at("2026-11-02T09:00")), test(at("2026-11-03T09:00")),
            test(at("2026-11-04T09:00")), test(at("2026-11-10T09:00")),
            test(at("2026-12-05T09:00")), test(at("2026-12-06T09:00")),
        )
        assertEquals(4, trained.bestRun()?.days)
        assertEquals(Streak(2, true), trained.streak(today))
    }

    @Test
    fun theBestRunEndsOnItsLastDay() {
        val trained = days(
            test(at("2026-11-01T09:00")), test(at("2026-11-02T09:00")),
            test(at("2026-12-01T09:00")), test(at("2026-12-02T09:00")), test(at("2026-12-03T09:00")),
        )
        assertEquals(Run(3, LocalDate.of(2026, 12, 3)), trained.bestRun())
        assertEquals(null, days().bestRun())
    }

    @Test
    fun theBestStreakOfOneDayIsOne() {
        assertEquals(1, days(test(at("2026-11-01T09:00")), test(at("2026-11-03T09:00"))).bestRun()?.days)
    }

    @Test
    fun theBestStreakRunsAcrossTheYearsEnd() {
        val trained = days(test(at("2025-12-31T12:00")), test(at("2026-01-01T12:00")), test(at("2026-01-02T12:00")))
        assertEquals(3, trained.bestRun()?.days)
    }

    @Test
    fun theTimeKeptAfterAMoveFromTheCopyJoinsTheStreak() {
        // Trained on the 3rd, the copy was made on the 4th at noon and is kept until noon on the 5th.
        val kept = OldAppCopy.keptSpan(at("2026-12-04T12:00"), at("2026-12-06T08:00"))
        assertEquals(Streak(3, false), days(test(at("2026-12-03T09:00")), kept = kept).streak(today))
        val trainedToday = days(test(at("2026-12-03T09:00")), test(at("2026-12-06T09:00")), kept = kept)
        assertEquals(Streak(4, true), trainedToday.streak(today))
        assertEquals(4, trainedToday.bestRun()?.days)
    }

    @Test
    fun theKeptTimeCountsEveryDayItTouches() {
        val kept = OldAppCopy.keptSpan(at("2026-12-04T23:00"), at("2026-12-06T08:00"))
        assertEquals(Streak(2, false), days(kept = kept).streak(today))
    }

    @Test
    fun theKeptTimeEndsAtTheMove() {
        val kept = OldAppCopy.keptSpan(at("2026-12-05T10:00"), at("2026-12-05T10:30"))
        assertEquals(Streak(1, false), days(kept = kept).streak(today))
    }
}
