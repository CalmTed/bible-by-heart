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
    fun usualTimeIsTheCommonHourAndSlotTenMinutesEarlier() {
        val history = listOf(
            trainedAt("2026-12-01T19:32"),
            trainedAt("2026-12-02T19:37"),
            trainedAt("2026-12-03T19:31"),
            trainedAt("2026-12-03T07:05"),
        )
        assertEquals(LocalTime.of(19, 20), ReminderTimes.usualTime(history, now, kyiv))
    }

    @Test
    fun equalCountsGoToTheEarlierHourAndSlot() {
        val history = listOf(trainedAt("2026-12-01T21:02"), trainedAt("2026-12-02T07:40"))
        assertEquals(LocalTime.of(7, 30), ReminderTimes.usualTime(history, now, kyiv))
    }

    @Test
    fun earlySlotNeverGoesBeforeTheHour() {
        val history = listOf(trainedAt("2026-12-01T19:01"))
        assertEquals(LocalTime.of(19, 0), ReminderTimes.usualTime(history, now, kyiv))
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
