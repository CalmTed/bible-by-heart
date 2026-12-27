package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * A whole number of something reached, worth celebrating on the day it is reached: days in a row,
 * verses and passages learned, hours trained, repetitions done. Nothing that can be beaten later
 * ("the longest", "the most in a day") is one. Error counts are never part of one.
 */
sealed interface Milestone {
    /** The first day anything was trained. */
    data object FirstTraining : Milestone

    /** The days trained in a row reached [days], one of [STREAK_DAYS]. */
    data class StreakDays(val days: Int) : Milestone

    /** The days trained in a row add up to [months] whole months, one of [streakMonths]; twelve of them are a year. */
    data class StreakMonths(val months: Int) : Milestone

    /** The verses of the passages at level 5 passed [verses], one of [VERSE_STEPS]. */
    data class VersesLearned(val verses: Int) : Milestone

    /** The passages at level 5 passed [passages], one of [PASSAGE_STEPS]. */
    data class PassagesLearned(val passages: Int) : Milestone

    /** All the training together passed [hours] hours, one of [HOUR_STEPS]. */
    data class TrainingHours(val hours: Int) : Milestone

    /** All the tests ever taken passed [tests], one of [REPETITION_STEPS]. */
    data class Repetitions(val tests: Int) : Milestone

    /**
     * The way to the [next] milestone of one kind: [amount] reached of the [target] it needs, in
     * days, verses, passages, milliseconds or tests.
     */
    data class Progress(val next: Milestone, val amount: Long, val target: Long)

    companion object {
        /** The runs of days in a row counted in days; the others are whole months and years. */
        val STREAK_DAYS = listOf(10, 500, 1000)

        /** The steps of verses learned, up to near the Bible's 31 102 verses. */
        val VERSE_STEPS = listOf(5, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10_000, 20_000, 30_000)

        /** The steps of passages learned. */
        val PASSAGE_STEPS = listOf(5, 20, 50, 100, 200, 500, 1000)

        /** The steps of hours trained in all. */
        val HOUR_STEPS = listOf(1, 5, 10, 20, 50, 100, 200, 500, 1000)

        /** The steps of tests taken in all. */
        val REPETITION_STEPS = listOf(100, 500, 1000, 2000, 5000, 10_000, 20_000, 50_000, 100_000)

        private const val HOUR_MS = 3_600_000L
        private const val MONTHS_IN_YEAR = 12

        /**
         * The milestone reached today, [now] in [zone], of [history] (no test after [now]) and
         * [passages], deleted ones too; [streak] is the days in a row as of [now]. When several
         * are reached, the first in [allOf]'s order. Null when none is.
         */
        fun of(history: HistoryDays, passages: List<Passage>, streak: Streak, now: Long, zone: ZoneId): Milestone? =
            allOf(history, passages, streak, now, zone).firstOrNull()

        /**
         * Every milestone reached on [today], the day of [now] unless another is given, as [of] reads them, in this order: the first training, the
         * days in a row, the verses, the passages, the hours, the repetitions; at most one of each
         * kind, the largest step passed today. The passages' levels count as far as they were
         * reached by [now].
         */
        fun allOf(
            history: HistoryDays,
            passages: List<Passage>,
            streak: Streak,
            now: Long,
            zone: ZoneId,
            today: LocalDate = dateOf(now, zone),
        ): List<Milestone> {
            val before = Totals.of(history, passages, today, now, zone)
            val after = Totals.of(history, passages, today.plusDays(1), now, zone)
            return listOfNotNull(
                FirstTraining.takeIf { history.first == today },
                streakReached(streak, today),
                passed(VERSE_STEPS, before.verses, after.verses)?.let { VersesLearned(it.toInt()) },
                passed(PASSAGE_STEPS, before.passages, after.passages)?.let { PassagesLearned(it.toInt()) },
                passed(HOUR_STEPS, before.timeMs, after.timeMs, HOUR_MS)?.let { TrainingHours(it.toInt()) },
                passed(REPETITION_STEPS, before.tests, after.tests)?.let { Repetitions(it.toInt()) },
            )
        }

        /**
         * The way to the next milestone of each kind as of [now] in [zone], in [allOf]'s order
         * without the first training; a kind past its last step is left out.
         */
        fun progress(history: HistoryDays, passages: List<Passage>, streak: Streak, now: Long, zone: ZoneId): List<Progress> {
            val today = dateOf(now, zone)
            val totals = Totals.of(history, passages, today.plusDays(1), now, zone)
            val lastDay = if (streak.today) today else today.minusDays(1)
            val first = lastDay.minusDays(streak.days - 1L)
            return listOfNotNull(
                streakSteps(first, streak.days + 1).firstOrNull { it.second > streak.days }
                    ?.let { (next, days) -> Progress(next, streak.days.toLong(), days.toLong()) },
                next(VERSE_STEPS, totals.verses)?.let { Progress(VersesLearned(it), totals.verses, it.toLong()) },
                next(PASSAGE_STEPS, totals.passages)?.let { Progress(PassagesLearned(it), totals.passages, it.toLong()) },
                next(HOUR_STEPS, totals.timeMs, HOUR_MS)?.let { Progress(TrainingHours(it), totals.timeMs, it * HOUR_MS) },
                next(REPETITION_STEPS, totals.tests)?.let { Progress(Repetitions(it), totals.tests, it.toLong()) },
            )
        }

        /** The months of the runs counted in months: one, six, then every whole year. */
        fun streakMonths(upTo: Int): List<Int> =
            listOf(1, 6) + (MONTHS_IN_YEAR..upTo step MONTHS_IN_YEAR)

        /** The streak step [streak] closes today; a step counts only on a day trained. */
        private fun streakReached(streak: Streak, today: LocalDate): Milestone? {
            if (!streak.today || streak.days == 0) return null
            val first = today.minusDays(streak.days - 1L)
            return streakSteps(first, streak.days).firstOrNull { it.second == streak.days }?.first
        }

        /**
         * The streak steps of a run that began on [first], each with the days in a row it needs,
         * fewest first, at least up to [days]: a month closes the day before the starting date
         * comes again, so a run that began on the 5th closes its first month on the 4th of the next.
         */
        private fun streakSteps(first: LocalDate, days: Int): List<Pair<Milestone, Int>> {
            val months = streakMonths(days / 365 * MONTHS_IN_YEAR + MONTHS_IN_YEAR).map { months ->
                StreakMonths(months) to ChronoUnit.DAYS.between(first, first.plusMonths(months.toLong())).toInt()
            }
            return (STREAK_DAYS.map { StreakDays(it) to it } + months).sortedBy { it.second }
        }

        /** The largest of [steps], in units of [unit], above [before] and at most [after]. */
        private fun passed(steps: List<Int>, before: Long, after: Long, unit: Long = 1): Long? =
            steps.lastOrNull { it * unit in (before + 1)..after }?.toLong()

        /** The first of [steps], in units of [unit], above [amount]. */
        private fun next(steps: List<Int>, amount: Long, unit: Long = 1): Int? = steps.firstOrNull { it * unit > amount }
    }
}

/** What the milestones count up to a moment: verses and passages at level 5, time trained and tests taken. */
private data class Totals(val verses: Long, val passages: Long, val timeMs: Long, val tests: Long) {
    companion object {
        /**
         * The totals of the days of [history] before [until] and of the passages, not deleted,
         * that had reached level 5 on one of them in [zone], by [now].
         */
        fun of(history: HistoryDays, passages: List<Passage>, until: LocalDate, now: Long, zone: ZoneId): Totals {
            val learned = passages.filter { passage ->
                val reachedAt = passage.levelReachedAt[PassageLevel.FIVE]
                !passage.deleted && passage.level == PassageLevel.FIVE && reachedAt != null &&
                    reachedAt <= now && history.dayOf(reachedAt, zone).isBefore(until)
            }
            return Totals(
                verses = learned.sumOf { it.address.verseCount(Numbering.of(it.translationId)).toLong() },
                passages = learned.size.toLong(),
                timeMs = history.time.headMap(until).values.sum(),
                tests = history.testCounts.filterKeys { it.isBefore(until) }.values.sumOf { it.toLong() },
            )
        }
    }
}
