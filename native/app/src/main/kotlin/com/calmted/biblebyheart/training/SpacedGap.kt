package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.TestOutcome
import com.calmted.biblebyheart.stats.dateOf
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * How long a passage rests before training brings it again, read from its history alone. A day
 * trained with no slip, once at least [GROWS_FROM] of its rest has passed, lengthens the rest to
 * the next of [DAYS]; a day with any slip shortens it to the one before; both start the new rest
 * that day. A clean day sooner changes nothing: the rest runs on from where it began. A passage's
 * first day trained starts it at the first. Repeating a passage every so many days, set by the
 * person, takes its place ([RepeatEvery]).
 */
object SpacedGap {
    /** The rests in days, shortest first; the last one is never lengthened. */
    val DAYS = listOf(1, 3, 7, 14, 30, 60, 120, 240, 365)

    /**
     * The share of its rest after which a clean day lengthens it. Under 1, so a passage a session
     * takes a little before its turn, to mix in some not due, still grows.
     */
    const val GROWS_FROM = 0.5

    /**
     * Where a passage stands: its rest [DAYS] at [step], begun on [restFrom], and [lastDay], the
     * last day it was trained, which is never before it.
     */
    data class Standing(val step: Int, val restFrom: LocalDate, val lastDay: LocalDate = restFrom) {
        /** The rest in days. */
        val days: Int get() = DAYS[step]

        /** The first day the passage is due again. */
        val dueDay: LocalDate get() = restFrom.plusDays(days.toLong())

        /** Whether the passage is due on [today]. */
        fun dueOn(today: LocalDate): Boolean = !today.isBefore(dueDay)

        /** How much of its rest has passed on [today]: 0 the day it began, 1 the day it is due, more when overdue. */
        fun restPassed(today: LocalDate): Double = share(restFrom, today)

        /** How much of its rest has gone by on [today] since it was last trained. */
        fun sinceTrained(today: LocalDate): Double = share(lastDay, today)

        private fun share(from: LocalDate, today: LocalDate): Double = ChronoUnit.DAYS.between(from, today).coerceAtLeast(0L).toDouble() / days
    }

    /** The standing after the tests [outcomes] of one passage, in [zone]; null when it has none. */
    fun of(outcomes: List<TestOutcome>, zone: ZoneId): Standing? =
        outcomes.groupBy { dateOf(it.at, zone) }.toSortedMap().entries.fold(null as Standing?) { standing, (day, tests) ->
            after(standing, day, slipped = tests.any { it.slipped })
        }

    /** The standing after a day trained, [day], [slipped] or clean, from [before] (null for never trained). */
    fun after(before: Standing?, day: LocalDate, slipped: Boolean): Standing {
        if (before == null) return Standing(0, day)
        return when {
            slipped -> Standing(maxOf(before.step - 1, 0), day)
            before.restPassed(day) >= GROWS_FROM -> Standing(minOf(before.step + 1, DAYS.lastIndex), day)
            else -> before.copy(lastDay = day)
        }
    }

    /**
     * The rest in days a passage's tests [outcomes] in [zone] lengthened to in the session from
     * [sessionStart] to [sessionEnd]: null when the session did not lengthen it.
     */
    fun grewTo(outcomes: List<TestOutcome>, sessionStart: Long, sessionEnd: Long, zone: ZoneId): Int? {
        val before = of(outcomes.filter { it.at < sessionStart }, zone)
        val after = of(outcomes.filter { it.at <= sessionEnd }, zone) ?: return null
        return after.days.takeIf { before != null && after.step > before.step }
    }
}
