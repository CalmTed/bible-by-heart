package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import java.time.LocalDate
import java.time.ZoneId

/**
 * Something reached today worth celebrating. Only what was reached today is one: the next day it
 * is gone. Error counts are never part of one.
 */
sealed interface Milestone {
    /** Today is the first day anything was trained. */
    data object FirstTraining : Milestone

    /** Today the days trained in a row add up to [months] whole months; twelve of them are a year. */
    data class StreakMonths(val months: Int) : Milestone

    /** Today the verses of the passages that reached level 5 passed [verses], one of [VERSE_STEPS]. */
    data class VersesLearned(val verses: Int) : Milestone

    /** Today's training took longer than any other day's in the last [span]. */
    data class LongestTraining(val span: Span) : Milestone

    /** Today more passages rose a level than on any other day in the last [span]. */
    data class MostLevelUps(val span: Span) : Milestone

    /** How far back a record reaches. */
    enum class Span { MONTH, YEAR }

    companion object {
        /** The steps of verses learned, past the Bible's 31 102 verses. */
        val VERSE_STEPS = listOf(10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000, 50_000)

        /**
         * The milestone reached today, [now] in [zone], of [history] and [passages], deleted ones
         * too; [streak] is the days in a row as home counts them. When several are reached, the
         * first in this order: the first training, the streak, the verses learned, the longest training, the most
         * level-ups, a year's record before a month's. Null when none is.
         */
        fun of(history: List<HistoryEntry>, passages: List<Passage>, streak: Streak, now: Long, zone: ZoneId): Milestone? =
            allOf(history, passages, streak, now, zone).firstOrNull()

        /**
         * Every milestone reached today, as [of] reads them, in its order; at most one of each kind.
         * The passages' levels count as far as they were reached by [now].
         */
        fun allOf(history: List<HistoryEntry>, passages: List<Passage>, streak: Streak, now: Long, zone: ZoneId): List<Milestone> {
            val today = dateOf(now, zone)
            val days = history.groupBy { it.day(zone) }
            val firstDay = days.keys.minOrNull()
            return listOfNotNull(
                FirstTraining.takeIf { firstDay == today },
                streakMonths(streak, today),
                versesLearned(passages, today.atStartOfDay(zone).toInstant().toEpochMilli(), now),
                record(today, firstDay, days.mapValues { (_, tests) -> tests.sumOf { it.timeMs() } })?.let(::LongestTraining),
                record(today, firstDay, levelUpsByDay(passages, now, zone))?.let(::MostLevelUps),
            )
        }

        /**
         * Whole months in a row when today closes one: a run that began on the 5th of a month
         * closes its first month on the 4th of the next.
         */
        private fun streakMonths(streak: Streak, today: LocalDate): StreakMonths? {
            if (!streak.today || streak.days == 0) return null
            val first = today.minusDays(streak.days - 1L)
            val tomorrow = today.plusDays(1)
            var months = 1L
            while (true) {
                val end = first.plusMonths(months)
                if (end == tomorrow) return StreakMonths(months.toInt())
                if (end.isAfter(tomorrow)) return null
                months++
            }
        }

        /** The highest step passed between the start of today, [dayStart], and [now]. */
        private fun versesLearned(passages: List<Passage>, dayStart: Long, now: Long): VersesLearned? {
            val before = versesAtTop(passages, dayStart)
            val after = versesAtTop(passages, now + 1)
            return VERSE_STEPS.lastOrNull { it in (before + 1)..after }?.let(::VersesLearned)
        }

        /** The verses of the passages, not deleted, that had reached level 5 before [at]. */
        private fun versesAtTop(passages: List<Passage>, at: Long): Int = passages
            .filter { passage -> !passage.deleted && passage.levelReachedAt[PassageLevel.FIVE]?.let { it < at } == true }
            .sumOf { it.address.verseCount(Numbering.of(it.translationId)) }

        /** How many passages, deleted ones too, rose a level on each day, up to [now]. */
        internal fun levelUpsByDay(passages: List<Passage>, now: Long, zone: ZoneId): Map<LocalDate, Long> {
            val passagesByDay = HashMap<LocalDate, MutableSet<String>>()
            for (passage in passages) {
                for ((level, at) in passage.levelReachedAt) {
                    if (level != PassageLevel.ONE && at <= now) passagesByDay.getOrPut(dateOf(at, zone)) { HashSet() } += passage.id
                }
            }
            return passagesByDay.mapValues { it.value.size.toLong() }
        }

        /**
         * The longest span in which today's amount in [byDay] is more than every other day's, a
         * year before a month. A span counts only when the training reaches back over all of it,
         * from [firstDay], so the first weeks are not one record after another.
         */
        private fun record(today: LocalDate, firstDay: LocalDate?, byDay: Map<LocalDate, Long>): Span? {
            val amount = byDay[today] ?: return null
            if (amount <= 0 || firstDay == null) return null
            return listOf(Span.YEAR, Span.MONTH).firstOrNull { span ->
                val start = if (span == Span.YEAR) today.minusYears(1) else today.minusMonths(1)
                !firstDay.isAfter(start) && byDay.none { (day, other) -> day != today && !day.isBefore(start) && !day.isAfter(today) && other >= amount }
            }
        }
    }
}
