package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestOutcome
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * A passage's turn in a daily session: whether it is [due], whether it was ever [trained], how
 * much of its rest has [restPassed] since it was last trained, and its recent [slips], used inside
 * only.
 */
data class Turn(val due: Boolean, val trained: Boolean, val restPassed: Double, val slips: Int) {
    companion object {
        /** A passage never trained: due, after the trained ones that are. */
        val NEVER = Turn(due = true, trained = false, restPassed = 0.0, slips = 0)
    }
}

/**
 * The passages a daily session takes: the due ones, the weakest first, mixed with some not due
 * yet, those nearest their turn first, so a session is never a list of failures alone. A passage
 * is due when its rest is over ([SpacedGap]), or its own days are when it is repeated every so
 * many days ([RepeatEvery]).
 */
object DailyMix {
    /** The share of a session kept for passages not due yet, when there are any. */
    const val NOT_DUE_SHARE = 0.3

    /** How many of a passage's latest tests count its slips: how many of them had any error. */
    const val RECENT_TESTS = 5

    /**
     * The turn of each of [passages] on [today], from its tests [outcomes] and its recent [slips],
     * by passage id.
     */
    fun turns(
        passages: List<Passage>,
        outcomes: Map<String, List<TestOutcome>>,
        slips: Map<String, Int>,
        today: LocalDate,
    ): Map<String, Turn> = passages.associate { passage ->
        passage.id to turn(passage, SpacedGap.of(outcomes[passage.id].orEmpty()), slips[passage.id] ?: 0, today)
    }

    /** The turn of [passage], its [standing] in the rests (null for never trained), with recent [slips], on [today]. */
    fun turn(passage: Passage, standing: SpacedGap.Standing?, slips: Int, today: LocalDate): Turn {
        if (standing == null) return Turn.NEVER
        val own = RepeatEvery.days(passage) ?: return Turn(standing.dueOn(today), true, standing.sinceTrained(today), slips)
        val passed = (today.toEpochDay() - standing.lastDay.toEpochDay()).toDouble()
        return Turn(RepeatEvery.due(passage, standing.lastDay, today), true, passed / own, slips)
    }

    /**
     * The first [count] of [passages] for a session, by their [turns] (a passage missing there is
     * [Turn.NEVER]): the due ones trained before, most slips first, then most overdue; then those
     * never trained, in the order given; about [NOT_DUE_SHARE] of the session kept for those not
     * due, the longest untrained for their rest first, and filled from either side when the other runs short.
     */
    fun order(passages: List<Passage>, count: Int, turns: Map<String, Turn>): List<Passage> {
        val turnOf = { passage: Passage -> turns[passage.id] ?: Turn.NEVER }
        val (due, notDue) = passages.partition { turnOf(it).due }
        val dueFirst = due.sortedWith(
            compareBy<Passage> { !turnOf(it).trained }.thenByDescending { turnOf(it).slips }.thenByDescending { turnOf(it).restPassed },
        )
        val nearestFirst = notDue.sortedByDescending { turnOf(it).restPassed }
        val keptForNotDue = minOf((count * NOT_DUE_SHARE).roundToInt(), nearestFirst.size)
        val fromDue = minOf(dueFirst.size, count - keptForNotDue)
        val fromNotDue = minOf(nearestFirst.size, count - fromDue)
        return dueFirst.take(fromDue) + nearestFirst.take(fromNotDue)
    }
}
