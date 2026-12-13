package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.WeeklyMetric
import java.time.YearMonth

/**
 * What was trained in one month: the time its tests took, the verses tested (null when the
 * passages could not be read), the sessions and the days trained. Error counts are never part of it.
 */
data class MonthTotals(val timeMs: Long, val verses: Int?, val sessions: Int, val daysTrained: Int) {
    companion object {
        /**
         * The totals of [month] from [history], whose tests cover the month, each day counted as
         * home counts a week's days; verses from [passages], deleted ones too, as their tests still
         * count. A session over midnight counts on both its days, as on home.
         */
        fun of(history: HistoryDays, passages: List<Passage>?, month: YearMonth): MonthTotals {
            val dates = (1..month.lengthOfMonth()).map(month::atDay)
            val sessions = WeekTotals.days(history, emptyList(), WeeklyMetric.SESSIONS, dates)
            return MonthTotals(
                timeMs = dates.sumOf { history.time[it] ?: 0L },
                verses = passages?.let { WeekTotals.days(history, it, WeeklyMetric.VERSES, dates).sumOf(DayTotal::total) },
                sessions = sessions.sumOf(DayTotal::total),
                daysTrained = sessions.count(DayTotal::trained),
            )
        }
    }
}
