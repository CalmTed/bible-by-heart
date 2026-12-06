package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.WeeklyMetric
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

/** How much was trained on one [date], in the metric the totals were asked in. */
data class DayTotal(val date: LocalDate, val total: Int)

/** What was trained on each day of a week. Error counts are never part of it. */
object WeekTotals {
    private const val MS_PER_MINUTE = 60_000.0

    /**
     * Monday to Sunday of the week [today] falls in, each day with its total in [metric]: the
     * verses of every test's passage (a passage tested twice counts twice), the minutes of every
     * try rounded up once for the whole day, or the sessions trained in. A test counts for its
     * [day]. A deleted passage keeps its address, so its tests still count their verses.
     */
    fun of(
        history: List<HistoryEntry>,
        passages: List<Passage>,
        metric: WeeklyMetric,
        today: LocalDate,
        zone: ZoneId,
    ): List<DayTotal> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = (0L until 7L).map { monday.plusDays(it) }
        val byDay = history.groupBy { it.day(zone) }
        val byId = passages.associateBy { it.id }
        return week.map { date -> DayTotal(date, total(byDay[date].orEmpty(), byId, metric)) }
    }

    private fun total(tests: List<HistoryEntry>, passages: Map<String, Passage>, metric: WeeklyMetric): Int =
        when (metric) {
            WeeklyMetric.VERSES -> tests.sumOf { test ->
                passages[test.passageId]?.let { it.address.verseCount(Numbering.of(it.translationId)) } ?: 0
            }
            WeeklyMetric.MINUTES -> {
                val ms = tests.sumOf { test -> test.tries.sumOf { maxOf(0L, it.finishedAt - it.startedAt) } }
                ceil(ms / MS_PER_MINUTE).toInt()
            }
            WeeklyMetric.SESSIONS -> tests.distinctBy { it.sessionId }.size
        }
}
