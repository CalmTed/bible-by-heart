package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.stats.DayTotal
import java.time.LocalDate

/**
 * This week on home as of [today]: each day's total in [metric], Monday to Sunday, and what the summary line
 * under the bars says of them. Error counts are never part of it.
 */
data class HomeWeek(val days: List<DayTotal>, val metric: WeeklyMetric, val today: LocalDate) {
    /** Everything trained this week, in [metric]. */
    val total: Int get() = days.sumOf { it.total }

    val daysTrained: Int get() = days.count { it.trained }
}
