package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.stats.TrainedDays
import com.calmted.biblebyheart.stats.finishedAt
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * When the reminder comes. The usual time is learned from the last month: each day trained counts
 * once, by when its first test was finished, so one long training weighs no more than a short one.
 * The time most days have near them is the usual one, and the reminder comes a little before it. A
 * reminder is never set for a day already trained.
 */
object ReminderTimes {
    /** The usual time when there is no recent training to learn it from. */
    val FALLBACK: LocalTime = LocalTime.of(8, 0)

    private const val LOOKBACK_DAYS = 30L
    private const val SLOT_MINUTES = 5
    private const val NEAR_MINUTES = 45
    private const val LEAD_MINUTES = 10
    private const val SEARCH_DAYS = 366

    /**
     * The first moment [usualTime] learns from: a test is read from a day earlier, since its last
     * try may finish after it is stored.
     */
    fun lookbackStart(now: Instant): Instant = now.minus(Duration.ofDays(LOOKBACK_DAYS + 1))

    /**
     * When a reminder at the usual time comes, learned from the tests of [history], which holds at
     * least those since [lookbackStart], finished in the last month before [now].
     */
    fun usualTime(history: List<HistoryEntry>, now: Instant, zone: ZoneId): LocalTime {
        val since = now.minus(Duration.ofDays(LOOKBACK_DAYS))
        val firstOfDays = history
            .map { Instant.ofEpochMilli(it.finishedAt()) }
            .filter { !it.isBefore(since) && !it.isAfter(now) }
            .map { it.atZone(zone) }
            .groupBy { it.toLocalDate() }
            .map { (_, tests) -> tests.min().let { it.hour * 60 + it.minute } }
        val minute = reminderMinute(firstOfDays) ?: return FALLBACK
        return LocalTime.of(minute / 60, minute % 60)
    }

    /**
     * The minute of the day a reminder comes at for days whose training began at [begun], minutes of
     * the day too: the middle one of the largest group within [NEAR_MINUTES] of a day's time, less
     * [LEAD_MINUTES], down to a whole five minutes and never on the day before. Of groups as large
     * the earliest counts; null with no days.
     */
    fun reminderMinute(begun: List<Int>): Int? {
        val sorted = begun.sorted()
        val group = sorted.map { time -> sorted.filter { abs(it - time) <= NEAR_MINUTES } }.maxByOrNull { it.size } ?: return null
        val usual = group[(group.size - 1) / 2]
        return maxOf(0, usual - LEAD_MINUTES) / SLOT_MINUTES * SLOT_MINUTES
    }

    /**
     * The first moment after [now] at [at] on a day not in [trained], or null when none comes
     * within a year.
     */
    fun next(now: Instant, zone: ZoneId, trained: TrainedDays, at: LocalTime): Instant? {
        var day = now.atZone(zone).toLocalDate()
        repeat(SEARCH_DAYS) {
            if (day !in trained) {
                val moment = day.atTime(at).atZone(zone).toInstant()
                if (moment.isAfter(now)) return moment
            }
            day = day.plusDays(1)
        }
        return null
    }
}
