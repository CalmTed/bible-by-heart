package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.TrainedDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderTimesTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val now = at("2026-12-08T10:00")

    private fun at(text: String, zone: ZoneId = kyiv): Instant =
        LocalDateTime.parse(text).atZone(zone).toInstant()

    private fun trainedAt(text: String): HistoryEntry = trainedAt(at(text))

    private fun trainedAt(moment: Instant): HistoryEntry {
        val finished = moment.toEpochMilli()
        return HistoryEntry(
            id = "h$finished", createdAt = finished, sessionId = "s", passageId = "p",
            level = TestLevel.L10, tries = listOf(TestTry(finished - 1000, finished)),
            question = TestQuestion(), errorCount = 0,
        )
    }

    @Test
    fun noRecentTrainingUsesTheFallbackTime() {
        assertEquals(ReminderTimes.FALLBACK, ReminderTimes.usualTime(emptyList(), now, kyiv))
        val old = listOf(trainedAt("2026-09-01T19:32"))
        assertEquals(ReminderTimes.FALLBACK, ReminderTimes.usualTime(old, now, kyiv))
    }

    @Test
    fun usualTimeIsTenMinutesBeforeTheTimeMostDaysBeginNear() {
        val history = listOf(
            trainedAt("2026-12-01T19:32"),
            trainedAt("2026-12-02T19:37"),
            trainedAt("2026-12-03T19:31"),
            trainedAt("2026-12-03T07:05"),
        )
        assertEquals(LocalTime.of(19, 20), ReminderTimes.usualTime(history, now, kyiv))
    }

    @Test
    fun ofTimesAsCommonTheEarlierCounts() {
        val history = listOf(trainedAt("2026-12-01T21:02"), trainedAt("2026-12-02T07:40"))
        assertEquals(LocalTime.of(7, 30), ReminderTimes.usualTime(history, now, kyiv))
    }

    @Test
    fun theReminderIsBeforeATrainingAtTheStartOfAnHour() {
        assertEquals(LocalTime.of(18, 50), ReminderTimes.usualTime(listOf(trainedAt("2026-12-01T19:01")), now, kyiv))
    }

    @Test
    fun oneLongTrainingWeighsNoMoreThanAShortOne() {
        val evenings = (1..5).map { trainedAt("2026-12-0${it}T21:15") }
        val long = (0..59).map { trainedAt("2026-12-06T13:%02d".format(it)) }
        assertEquals(LocalTime.of(21, 5), ReminderTimes.usualTime(evenings + long, now, kyiv))
    }

    @Test
    fun timesOnBothSidesOfAnHourAreNearEachOther() {
        val history = listOf("01T07:55", "02T08:05", "03T07:58", "04T20:10", "05T20:20").map { trainedAt("2026-12-$it") }
        assertEquals(LocalTime.of(7, 45), ReminderTimes.usualTime(history, now, kyiv))
    }

    @Test
    fun aTrainingJustAfterMidnightIsNeverRemindedOfTheDayBefore() {
        assertEquals(0, ReminderTimes.reminderMinute(listOf(4)))
    }

    private fun trained(history: List<HistoryEntry>) = TrainedDays.of(HistoryDays.of(history, kyiv), kyiv)

    @Test
    fun nextIsLaterTodayWhenNotTrainedYet() {
        val next = ReminderTimes.next(now, kyiv, trained(emptyList()), LocalTime.of(18, 0))
        assertEquals(at("2026-12-08T18:00"), next)
    }

    @Test
    fun nextIsTomorrowWhenTodaysTimeHasPassed() {
        val next = ReminderTimes.next(now, kyiv, trained(emptyList()), LocalTime.of(8, 0))
        assertEquals(at("2026-12-09T08:00"), next)
    }

    @Test
    fun nextIsNotTodayWhenTodayIsTrained() {
        val history = listOf(trainedAt("2026-12-08T09:00"))
        val next = ReminderTimes.next(now, kyiv, trained(history), LocalTime.of(18, 0))
        assertEquals(at("2026-12-09T18:00"), next)
    }

    @Test
    fun nextSkipsEveryTrainedDay() {
        val history = listOf(trainedAt("2026-12-08T09:00"), trainedAt("2026-12-09T20:00"))
        val next = ReminderTimes.next(now, kyiv, trained(history), LocalTime.of(18, 0))
        assertEquals(at("2026-12-10T18:00"), next)
    }

    @Test
    fun nextIsNullWhenEveryDayOfTheYearIsTrained() {
        val start = at("2026-12-08T12:00")
        val history = (0L..366L).map { trainedAt(start.plusSeconds(it * 86_400)) }
        assertNull(ReminderTimes.next(now, kyiv, trained(history), LocalTime.of(18, 0)))
    }
}
