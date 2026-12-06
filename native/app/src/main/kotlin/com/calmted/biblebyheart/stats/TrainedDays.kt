package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The calendar days the person trained on, in their own time zone. Days are compared as dates,
 * never as spans of milliseconds: a day around a daylight-saving change lasts 23 or 25 hours,
 * and a test late in the evening must count for that evening's date wherever the phone is.
 */
class TrainedDays private constructor(private val days: Set<LocalDate>) {

    /**
     * The run of days in a row that ends today or yesterday, so a streak stays alive until a whole
     * day is missed. [Streak.today] says whether today is already part of it.
     */
    fun streak(today: LocalDate): Streak {
        val trainedToday = today in days
        var day = if (trainedToday) today else today.minusDays(1)
        var length = 0
        while (day in days) {
            length++
            day = day.minusDays(1)
        }
        return Streak(length, trainedToday)
    }

    /** The longest run of days in a row anywhere in the history. */
    fun best(): Int {
        var best = 0
        for (day in days) {
            if (day.minusDays(1) in days) continue
            var length = 1
            while (day.plusDays(length.toLong()) in days) length++
            if (length > best) best = length
        }
        return best
    }

    companion object {
        /**
         * A test counts for the day its last try finished. [kept] is time to count as trained
         * although no test is recorded in it (see `OldAppCopy.keptSpan`): every day it touches
         * counts.
         */
        fun of(history: List<HistoryEntry>, zone: ZoneId, kept: LongRange? = null): TrainedDays {
            val days = HashSet<LocalDate>()
            for (entry in history) days += dateOf(entry.tries.lastOrNull()?.finishedAt ?: entry.createdAt, zone)
            if (kept != null) {
                var day = dateOf(kept.first, zone)
                val last = dateOf(kept.last, zone)
                while (!day.isAfter(last)) {
                    days += day
                    day = day.plusDays(1)
                }
            }
            return TrainedDays(days)
        }

        private fun dateOf(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    }
}
