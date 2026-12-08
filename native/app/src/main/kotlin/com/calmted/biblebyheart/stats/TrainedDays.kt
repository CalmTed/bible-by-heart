package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.LocalDate
import java.time.ZoneId

/** A run of days in a row: how many ([days]) and the [last] of them. */
data class Run(val days: Int, val last: LocalDate)

/** The calendar days the person trained on, in their own time zone (see [day]). */
class TrainedDays private constructor(private val days: Set<LocalDate>) {
    /** How many days were trained in all. */
    val count: Int get() = days.size

    /** Whether the person trained on [day]. */
    operator fun contains(day: LocalDate): Boolean = day in days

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

    /** The longest run of days in a row anywhere in the history, the latest one of the longest; null with no days. */
    fun bestRun(): Run? {
        var best: Run? = null
        for (day in days.sorted()) {
            if (day.minusDays(1) in days) continue
            var length = 1
            while (day.plusDays(length.toLong()) in days) length++
            if (best == null || length >= best.days) best = Run(length, day.plusDays(length - 1L))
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
            for (entry in history) days += entry.day(zone)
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
    }
}
