package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Settings
import java.time.Instant
import java.time.ZoneId

/**
 * When the next reminder is due: none while reminders are off; otherwise the next moment at the
 * usual time, or at the time the person set by hand when the usual time is off.
 */
object ReminderPlan {
    fun next(settings: Settings, history: List<HistoryEntry>, now: Instant, zone: ZoneId): Instant? {
        if (!settings.reminders) return null
        val at = if (settings.smartReminderTime) ReminderTimes.usualTime(history, now, zone) else settings.reminderTime
        return ReminderTimes.next(now, zone, history, at)
    }
}
