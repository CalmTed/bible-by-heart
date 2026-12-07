package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** The tests taken at one passage level and the time they took. */
data class LevelTotal(val tests: Int, val timeMs: Long)

/**
 * An average over the days or weeks trained, never over the ones skipped. [changePercent] says how
 * far this month moved it: how much higher the average is now than it was before this month, as a
 * share of the average now (100 when nothing was trained before this month, 0 when nothing at all).
 */
data class Average(val ms: Long, val changePercent: Int)

/**
 * The totals of all training, for the stats screen. Error counts are never part of them.
 *
 * [score] grows as passages climb levels: each passage adds its verses × (its highest level − 1) × 2.
 * [scoreChange] is how much it grew over the last month, the score now against the score at the
 * same moment of the month before.
 */
data class AppTotals(
    val timeMs: Long,
    val tests: Int,
    val sessions: Int,
    val averageTestMs: Long,
    val averageSessionMs: Long,
    val byLevel: Map<PassageLevel, LevelTotal>,
    val dayAverage: Average,
    val weekAverage: Average,
    val score: Int,
    val scoreChange: Int,
) {
    companion object {
        private const val SCORE_PER_LEVEL = 2

        /**
         * A test's time is all its tries ([HistoryEntry.timeMs]); it counts for its [day], and for the week from
         * the Monday before that day. A deleted passage's tests still count; the deleted passage
         * itself adds nothing to the score.
         */
        fun of(history: List<HistoryEntry>, passages: List<Passage>, now: Long, zone: ZoneId): AppTotals {
            val timeMs = history.sumOf { it.timeMs() }
            val sessions = history.groupBy { it.sessionId }
            val byLevel = history.groupBy { it.level.passageLevel }
            val monthStart = dateOf(now, zone).withDayOfMonth(1)

            val byDay = timeBy(history) { it.day(zone) }
            val byWeek = timeBy(history) { mondayOf(it.day(zone)) }
            val monthBefore = Instant.ofEpochMilli(now).atZone(zone).minusMonths(1).toInstant().toEpochMilli()
            val score = score(passages, now)
            return AppTotals(
                timeMs = timeMs,
                tests = history.size,
                sessions = sessions.size,
                averageTestMs = average(timeMs, history.size),
                averageSessionMs = average(timeMs, sessions.size),
                byLevel = PassageLevel.entries.associateWith { level ->
                    val tests = byLevel[level].orEmpty()
                    LevelTotal(tests.size, tests.sumOf { it.timeMs() })
                },
                dayAverage = average(byDay) { it < monthStart },
                weekAverage = average(byWeek) { it < mondayOf(monthStart) },
                score = score,
                scoreChange = score - score(passages, monthBefore),
            )
        }

        private fun mondayOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        private fun timeBy(history: List<HistoryEntry>, key: (HistoryEntry) -> LocalDate): Map<LocalDate, Long> =
            history.groupBy(key).mapValues { (_, tests) -> tests.sumOf { it.timeMs() } }

        private fun average(totals: Map<LocalDate, Long>, beforeThisMonth: (LocalDate) -> Boolean): Average {
            val now = average(totals.values.sum(), totals.size)
            if (now == 0L) return Average(0, 0)
            val before = totals.filterKeys(beforeThisMonth).values
            val then = average(before.sum(), before.size)
            return Average(now, 100 - (100.0 * then / now).roundToInt())
        }

        private fun average(sum: Long, count: Int): Long = if (count == 0) 0 else sum / count

        /** The score as it stood at [at]: the passages added by then, at the levels reached by then. */
        internal fun score(passages: List<Passage>, at: Long): Int = passages
            .filter { !it.deleted && it.createdAt < at }
            .sumOf { passage ->
                val level = passage.levelReachedAt.filterValues { it < at }.keys.maxOfOrNull { it.number } ?: 1
                passage.address.verseCount(Numbering.of(passage.translationId)) * (level - 1) * SCORE_PER_LEVEL
            }
    }
}
