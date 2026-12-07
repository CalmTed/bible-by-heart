package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.TreeMap

/**
 * The time trained on each calendar day, in the person's own time zone, for the calendar. A day
 * with any test is trained, even when its tests took no time. A test counts for its [day], with
 * all its tries ([timeMs]).
 */
class TrainedTime private constructor(private val byDay: TreeMap<LocalDate, Long>) {
    private val most: Long = byDay.values.maxOrNull() ?: 0L

    /** Whether any test counts for [day]. */
    fun trained(day: LocalDate): Boolean = day in byDay

    /**
     * How strongly [day] is shaded, from [LEAST_SHADE] for the shortest training up to 1 for the
     * longest day ever trained; 0 for a day not trained.
     */
    fun shade(day: LocalDate): Float {
        val time = byDay[day] ?: return 0f
        return LEAST_SHADE + (1 - LEAST_SHADE) * (if (most > 0) time.toFloat() / most else 0f)
    }

    /** The nearest month before [month] with a day trained, null when there is none. */
    fun monthBefore(month: YearMonth): YearMonth? = byDay.lowerKey(month.atDay(1))?.let(YearMonth::from)

    /** The nearest month after [month] with a day trained, null when there is none. */
    fun monthAfter(month: YearMonth): YearMonth? = byDay.higherKey(month.atEndOfMonth())?.let(YearMonth::from)

    /** The nearest day trained before [day], null when there is none. */
    fun dayBefore(day: LocalDate): LocalDate? = byDay.lowerKey(day)

    /** The nearest day trained after [day], null when there is none. */
    fun dayAfter(day: LocalDate): LocalDate? = byDay.higherKey(day)

    companion object {
        /** The shade of a trained day with the least time, so every trained day stays visible. */
        const val LEAST_SHADE = 0.05f

        fun of(history: List<HistoryEntry>, zone: ZoneId): TrainedTime {
            val byDay = TreeMap<LocalDate, Long>()
            for (entry in history) byDay.merge(entry.day(zone), entry.timeMs(), Long::plus)
            return TrainedTime(byDay)
        }
    }
}
