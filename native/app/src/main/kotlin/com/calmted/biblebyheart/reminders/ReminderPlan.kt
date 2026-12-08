package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.Instant
import java.time.ZoneId

/** When the next reminder is due: none while reminders are off, otherwise the next usual moment. */
object ReminderPlan {
    fun next(enabled: Boolean, history: List<HistoryEntry>, now: Instant, zone: ZoneId): Instant? {
        if (!enabled) return null
        return ReminderTimes.next(now, zone, history, ReminderTimes.usualTime(history, now, zone))
    }
}
