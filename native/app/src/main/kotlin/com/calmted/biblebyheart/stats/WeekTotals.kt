package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.WeeklyMetric
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

/**
 * How much was trained on one [date], in the metric the totals were asked in; [trained] when any
 * test counts for that day, even one that adds nothing to the total.
 */
data class DayTotal(val date: LocalDate, val total: Int, val trained: Boolean)

/** What was trained on each day of a week. Error counts are never part of it. */
object WeekTotals {
    private const val MS_PER_MINUTE = 60_000.0

    /**
     * Monday to Sunday of the week [today] falls in, each day with its total in [metric]: the
     * verses of every test's passage (a passage tested twice counts twice), the minutes of every
     * try rounded up once for the whole day, or the sessions trained in. A deleted passage keeps
     * its address, so its tests still count their verses. For verses, [history] holds the tests
     * of the week.
     */
    fun of(history: HistoryDays, passages: List<Passage>, metric: WeeklyMetric, today: LocalDate): List<DayTotal> =
        days(history, passages, metric, (0L until 7L).map { monday(today).plusDays(it) })

    /** The Monday of the week [day] falls in. */
    fun monday(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /**
     * Each of [dates] with its total in [metric], counted as [of] counts a week's days. For
     * verses, [history] holds the tests of [dates].
     */
    fun days(history: HistoryDays, passages: List<Passage>, metric: WeeklyMetric, dates: List<LocalDate>): List<DayTotal> {
        val byId = passages.associateBy { it.id }
        return dates.map { date ->
            val time = history.time[date]
            val total = when (metric) {
                WeeklyMetric.VERSES -> history.testsOn(date).entries.sumOf { (id, tests) ->
                    tests * (byId[id]?.let { it.address.verseCount(Numbering.of(it.translationId)) } ?: 0)
                }
                WeeklyMetric.MINUTES -> ceil((time ?: 0L) / MS_PER_MINUTE).toInt()
                WeeklyMetric.SESSIONS -> history.sessionsByDay[date] ?: 0
            }
            DayTotal(date, total, time != null)
        }
    }
}
