package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.stats.DayTotal
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.WeekTotals
import java.time.LocalDate

/**
 * The days trained as home shows them as of [today]: the [form] that fits how much the person
 * trains, each of its [days] with its total in [metric], whole weeks from Monday to Sunday, and
 * what the summary line under them says. Error counts are never part of it.
 */
data class HomeDays(val form: DaysForm, val days: List<DayTotal>, val metric: WeeklyMetric, val today: LocalDate) {
    /** Everything trained on the days shown, in [metric]. */
    val total: Int get() = days.sumOf { it.total }

    val daysTrained: Int get() = days.count { it.trained }

    companion object {
        /** From this day on [of] needs the tests of every day. */
        fun testsFrom(today: LocalDate): LocalDate = WeekTotals.firstDay(today, DaysForm.entries.last().weeks)

        /** The days of [history] up to [today], counted in [metric] as [WeekTotals.of] counts them. */
        fun of(history: HistoryDays, passages: List<Passage>, metric: WeeklyMetric, today: LocalDate): HomeDays {
            val form = DaysForm.of(history.days, today)
            return HomeDays(form, WeekTotals.of(history, passages, metric, today, form.weeks), metric, today)
        }
    }
}
