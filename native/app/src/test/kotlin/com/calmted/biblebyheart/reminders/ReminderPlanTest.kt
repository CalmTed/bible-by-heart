package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderPlanTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")
    private val now = at("2026-12-08T10:00")

    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(kyiv).toInstant()

    private fun trainedAt(moment: Instant): HistoryEntry {
        val finished = moment.toEpochMilli()
        return HistoryEntry(
            id = "h$finished", createdAt = finished, sessionId = "s", passageId = "p",
            level = TestLevel.L10, tries = listOf(TestTry(finished - 1000, finished)),
            question = TestQuestion(), errorCount = 0,
        )
    }

    @Test
    fun noReminderWhileRemindersAreOff() {
        assertNull(ReminderPlan.next(Settings(reminders = false), emptyList(), now, kyiv))
    }

    @Test
    fun withoutHistoryTheReminderIsTomorrowAtTheFallbackTime() {
        assertEquals(at("2026-12-09T08:00"), ReminderPlan.next(Settings(), emptyList(), now, kyiv))
    }

    @Test
    fun trainingToday_movesTheReminderToTomorrowAtTheUsualTime() {
        val history = listOf(trainedAt(at("2026-12-08T09:00")))
        assertEquals(at("2026-12-09T09:00"), ReminderPlan.next(Settings(), history, now, kyiv))
    }

    @Test
    fun withTheUsualTimeOffTheSetTimeIsUsed() {
        val settings = Settings(smartReminderTime = false, reminderTime = LocalTime.of(19, 30))
        val history = listOf(trainedAt(at("2026-12-08T09:00")))
        assertEquals(at("2026-12-09T19:30"), ReminderPlan.next(settings, history, now, kyiv))
    }

    @Test
    fun withTheUsualTimeOnTheSetTimeIsIgnored() {
        val settings = Settings(smartReminderTime = true, reminderTime = LocalTime.of(19, 30))
        assertEquals(at("2026-12-09T08:00"), ReminderPlan.next(settings, emptyList(), now, kyiv))
    }

    @Test
    fun withTheUsualTimeOffATrainedDayIsSkipped() {
        val settings = Settings(smartReminderTime = false, reminderTime = LocalTime.of(19, 30))
        val history = listOf(trainedAt(at("2026-12-08T09:00")), trainedAt(at("2026-12-09T08:00")))
        assertEquals(at("2026-12-10T19:30"), ReminderPlan.next(settings, history, now, kyiv))
    }
}
