package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WeeklyMetric
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekTotalsTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val newYork = ZoneId.of("America/New_York")

    /** A Sunday: its week runs from Monday 30 November. */
    private val today = LocalDate.of(2026, 12, 6)

    private val john = passage("john", Address(42, 3, 16, 3, 18))
    private val psalm = passage("psalm", Address(18, 23, 1))

    private fun passage(id: String, address: Address, translationId: String? = "kjv", deleted: Boolean = false) =
        Passage(
            id = id, updatedAt = 1L, deleted = deleted, createdAt = 1L, translationId = translationId,
            address = address, text = "",
        )

    private fun at(text: String, zone: ZoneId = kyiv): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun test(passage: Passage, session: String, vararg tries: Pair<Long, Long>) = HistoryEntry(
        id = "h${tries.last().second}${passage.id}", createdAt = tries.last().second, sessionId = session,
        passageId = passage.id, level = TestLevel.L10, tries = tries.map { TestTry(it.first, it.second) },
        question = TestQuestion(), errorCount = 3,
    )

    private fun test(passage: Passage, finishedAt: Long, session: String = "s") =
        test(passage, session, finishedAt - 1000 to finishedAt)

    private fun totals(
        vararg history: HistoryEntry,
        metric: WeeklyMetric = WeeklyMetric.VERSES,
        passages: List<Passage> = listOf(john, psalm),
        today: LocalDate = this.today,
        zone: ZoneId = kyiv,
    ): List<Int> = WeekTotals.of(HistoryDays.of(history.toList(), zone), passages, metric, today).map { it.total }

    @Test
    fun theWeekRunsMondayToSundayAroundToday() {
        val dates = WeekTotals.of(HistoryDays.NONE.copy(testsFrom = LocalDate.MIN), emptyList(), WeeklyMetric.VERSES, LocalDate.of(2026, 12, 2))
            .map { it.date }
        assertEquals(listOf(LocalDate.of(2026, 11, 30)) +(1..6).map { LocalDate.of(2026, 12, it) }, dates)
        assertEquals(dates, WeekTotals.of(HistoryDays.NONE.copy(testsFrom = LocalDate.MIN), emptyList(), WeeklyMetric.VERSES, today).map { it.date })
    }

    @Test
    fun aWeekWithNoTrainingIsAllZeros() {
        assertEquals(List(7) { 0 }, totals())
    }

    @Test
    fun versesAddUpEveryTestOfThePassage() {
        val week = totals(
            test(john, at("2026-12-01T09:00")), test(john, at("2026-12-01T09:05")),
            test(psalm, at("2026-12-01T09:10")), test(psalm, at("2026-12-06T21:00")),
        )
        assertEquals(listOf(0, 7, 0, 0, 0, 0, 1), week)
    }

    @Test
    fun versesAreCountedInThePassagesOwnNumbering() {
        // Daniel 3 runs to 30 verses in the KJV and to 100 in the Synodal.
        val kjv = passage("kjv", Address(26, 3, 1, 4, 1))
        val synodal = passage("syn", Address(26, 3, 1, 4, 1), translationId = "rus-syn")
        val week = totals(test(kjv, at("2026-12-02T09:00")), test(synodal, at("2026-12-03T09:00")), passages = listOf(kjv, synodal))
        assertEquals(listOf(0, 0, 31, 101, 0, 0, 0), week)
    }

    @Test
    fun aDeletedPassageStillCountsItsVersesAndAnUnknownOneNone() {
        val gone = passage("gone", Address(42, 3, 16, 3, 17), deleted = true)
        val unknown = passage("unknown", Address(0, 1, 1, 1, 5))
        val week = totals(test(gone, at("2026-12-04T09:00")), test(unknown, at("2026-12-04T10:00")), passages = listOf(gone))
        assertEquals(listOf(0, 0, 0, 0, 2, 0, 0), week)
    }

    @Test
    fun aDayIsTrainedWhenAnyTestCountsForItEvenOneThatAddsNoVerses() {
        val unknown = passage("unknown", Address(0, 1, 1, 1, 5))
        val week = WeekTotals.of(HistoryDays.of(listOf(test(unknown, at("2026-12-03T10:00"))), kyiv), emptyList(), WeeklyMetric.VERSES, today)
        assertEquals(listOf(false, false, false, true, false, false, false), week.map { it.trained })
        assertEquals(0, week[3].total)
    }

    @Test
    fun minutesAddUpEveryTryAndRoundUpOnceForTheDay() {
        val morning = at("2026-12-05T09:00")
        val week = totals(
            // Two tries of 40 s and 50 s, then two tests of 20 s: 130 s in all, so 3 minutes.
            test(john, "a", morning to morning + 40_000, morning + 60_000 to morning + 110_000),
            test(psalm, "a", morning + 200_000 to morning + 220_000),
            test(psalm, "b", morning + 300_000 to morning + 320_000),
            test(psalm, "c", at("2026-12-06T09:00") to at("2026-12-06T09:00") + 1),
            metric = WeeklyMetric.MINUTES,
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 3, 1), week)
    }

    @Test
    fun aTryWhoseClockWentBackAddsNoMinutes() {
        val morning = at("2026-12-05T09:00")
        val week = totals(
            test(john, "a", morning to morning + 90_000),
            test(psalm, "a", morning + 600_000 to morning + 300_000),
            metric = WeeklyMetric.MINUTES,
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 2, 0), week)
    }

    @Test
    fun sessionsCountEachSessionOnce() {
        val week = totals(
            test(john, at("2026-12-03T09:00"), "a"), test(psalm, at("2026-12-03T09:01"), "a"),
            test(john, at("2026-12-03T19:00"), "b"), test(john, at("2026-12-04T09:00"), "b"),
            metric = WeeklyMetric.SESSIONS,
        )
        assertEquals(listOf(0, 0, 0, 2, 1, 0, 0), week)
    }

    @Test
    fun onlyThisWeeksTestsCount() {
        val week = totals(
            test(john, at("2026-11-29T23:59"), "a"), test(john, at("2026-11-30T00:01"), "b"),
            test(psalm, at("2026-12-06T23:59"), "c"), test(psalm, at("2026-12-07T00:01"), "d"),
        )
        assertEquals(listOf(3, 0, 0, 0, 0, 0, 1), week)
    }

    @Test
    fun aTestCountsForTheDayItsLastTryFinished() {
        val week = totals(test(john, "s", at("2026-12-01T23:49") to at("2026-12-01T23:50"), at("2026-12-02T00:00") to at("2026-12-02T00:01")))
        assertEquals(listOf(0, 0, 3, 0, 0, 0, 0), week)
    }

    @Test
    fun anEveningTestWestOfGreenwichCountsForThatEvening() {
        // 21:00 on Sunday in New York is already Monday in UTC.
        val week = totals(test(psalm, at("2026-12-06T21:00", newYork)), zone = newYork)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), week)
    }

    @Test
    fun daysAroundTheAutumnClockChangeKeepTheirOwnTests() {
        // Sunday 25 October 2026 lasts 25 hours in Kyiv.
        val week = totals(
            test(psalm, at("2026-10-24T23:50")), test(psalm, at("2026-10-25T00:10")),
            test(psalm, at("2026-10-25T23:50")), test(psalm, at("2026-10-26T00:05")),
            today = LocalDate.of(2026, 10, 25),
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 2), week)
    }

    @Test
    fun daysAroundTheSpringClockChangeKeepTheirOwnTests() {
        // Sunday 29 March 2026 lasts 23 hours in Kyiv; the week after starts on the 30th.
        val week = totals(
            test(psalm, at("2026-03-29T00:10")), test(psalm, at("2026-03-29T23:50")),
            test(psalm, at("2026-03-30T00:05")),
            today = LocalDate.of(2026, 3, 30),
        )
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0), week)
    }
}
