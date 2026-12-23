package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.stats.TrainedDays
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * When the next reminder is due: none while reminders are off; otherwise the next moment at the
 * usual time, or at the time the person set by hand when the usual time is off.
 */
object ReminderPlan {
    /**
     * The next reminder as of [now] in [zone], from the history stored in [parts]: its days
     * trained and its last month. Disk work: run it through [Storage].
     */
    fun load(parts: Storage.Parts, settings: Settings, now: Instant, zone: ZoneId): Instant? {
        if (!settings.reminders) return null
        val recent = parts.history.since(ReminderTimes.lookbackStart(now).toEpochMilli())
        return next(settings, TrainedDays.of(parts.history.days(zone, testsFrom = null), zone), recent, now, zone)
    }

    /** The time a reminder at the usual time comes at as of [now] in [zone]. Disk work: run it through [Storage]. */
    fun usualTime(parts: Storage.Parts, now: Instant, zone: ZoneId): LocalTime =
        ReminderTimes.usualTime(parts.history.since(ReminderTimes.lookbackStart(now).toEpochMilli()), now, zone)

    /** Whether the day of [now] in [zone] is trained already, so nothing reminds of it. Disk work: run it through [Storage]. */
    fun trainedToday(parts: Storage.Parts, now: Instant, zone: ZoneId): Boolean =
        now.atZone(zone).toLocalDate() in TrainedDays.of(parts.history.days(zone, testsFrom = null), zone)

    /**
     * The next reminder as of [now] in [zone]; [trained] are the days trained, [recent] the history
     * of at least the last month (see [ReminderTimes.usualTime]).
     */
    fun next(settings: Settings, trained: TrainedDays, recent: List<HistoryEntry>, now: Instant, zone: ZoneId): Instant? {
        if (!settings.reminders) return null
        val at = if (settings.smartReminderTime) ReminderTimes.usualTime(recent, now, zone) else settings.reminderTime
        return ReminderTimes.next(now, zone, trained, at)
    }
}
