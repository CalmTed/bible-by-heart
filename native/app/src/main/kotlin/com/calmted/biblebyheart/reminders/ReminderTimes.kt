package com.calmted.biblebyheart.reminders

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.stats.TrainedDays
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * When the reminder comes. The usual time is learned from the last month of training: the hour
 * trained in most often, then the five-minute slot in that hour, and the reminder comes ten minutes
 * before that slot. A reminder is never set for a day already trained.
 */
object ReminderTimes {
    /** The usual time when there is no recent training to learn it from. */
    val FALLBACK: LocalTime = LocalTime.of(8, 0)

    private const val LOOKBACK_DAYS = 30L
    private const val SLOT_MINUTES = 5
    private const val LEAD_MINUTES = 10
    private const val SEARCH_DAYS = 366

    /**
     * The first moment [usualTime] learns from: a test is read from a day earlier, since its last
     * try may finish after it is stored.
     */
    fun lookbackStart(now: Instant): Instant = now.minus(Duration.ofDays(LOOKBACK_DAYS + 1))

    /**
     * The usual time of day the person trains, learned from the tests of [history], which holds at
     * least those since [lookbackStart], finished in the last month before [now].
     */
    fun usualTime(history: List<HistoryEntry>, now: Instant, zone: ZoneId): LocalTime {
        val since = now.minus(Duration.ofDays(LOOKBACK_DAYS))
        val times = history
            .map { finishedAt(it) }
            .filter { !it.isBefore(since) && !it.isAfter(now) }
            .map { it.atZone(zone).toLocalTime() }
        val hour = mostCommon(times.map { it.hour }) ?: return FALLBACK
        val slot = mostCommon(times.filter { it.hour == hour }.map { it.minute / SLOT_MINUTES })
            ?: return FALLBACK
        return LocalTime.of(hour, maxOf(0, slot * SLOT_MINUTES - LEAD_MINUTES))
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

    private fun finishedAt(entry: HistoryEntry): Instant =
        Instant.ofEpochMilli(entry.tries.lastOrNull()?.finishedAt ?: entry.createdAt)

    /** The value that comes up most; a tie goes to the smaller value, so the result is always the same. */
    private fun mostCommon(values: List<Int>): Int? = values
        .groupingBy { it }
        .eachCount()
        .entries
        .minWithOrNull(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        ?.key
}
