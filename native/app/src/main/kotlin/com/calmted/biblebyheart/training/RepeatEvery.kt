package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import java.time.LocalDate

/**
 * A passage repeated every so many days: due again that many days after the day its last training
 * counts for, from the start of that day. Training's order and the passage editor both ask here.
 */
object RepeatEvery {
    /** The most days the editor offers between repeats. */
    const val MOST = 99

    /** How many days [passage] is repeated every; null when it is not repeated. */
    fun days(passage: Passage): Int? = passage.repeatEveryDays?.takeIf { passage.repeatReminderOn }

    /** [passage] repeated every [days] days, or not repeated when null. */
    fun set(passage: Passage, days: Int?): Passage =
        passage.copy(repeatEveryDays = days, repeatReminderOn = days != null)

    /**
     * Whether [passage], last trained on [lastDay] (null for never), is due on [today]: it is
     * repeated every so many days, and the day it is due on has come.
     */
    fun due(passage: Passage, lastDay: LocalDate?, today: LocalDate): Boolean {
        val days = days(passage) ?: return false
        return nextDay(days, lastDay, today) == today
    }

    /**
     * The day a passage repeated every [days] days and last trained on [lastDay] (null for never)
     * is due on, as shown: [today] when that day has come already.
     */
    fun nextDay(days: Int, lastDay: LocalDate?, today: LocalDate): LocalDate =
        if (lastDay == null) today else maxOf(lastDay.plusDays(days.toLong()), today)

    /** One day more than [days], from not repeated to every day; at most [MOST]. */
    fun more(days: Int?): Int = minOf((days ?: 0) + 1, MOST)

    /** One day fewer than [days]; below every day it is no longer repeated. */
    fun fewer(days: Int?): Int? = days?.takeIf { it > 1 }?.let { minOf(it, MOST + 1) - 1 }
}
