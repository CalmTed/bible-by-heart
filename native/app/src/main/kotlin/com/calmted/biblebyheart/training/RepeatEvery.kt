package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import java.time.LocalDate

/**
 * A passage repeated every so many days: due again that many days after its last training, from
 * the start of that day. Training's order and the passage editor both ask here.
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
     * Whether [passage], last trained at [lastTrainedAt] (null for never), is due at [now]: it is
     * repeated every so many days, and the day it is due on has begun.
     */
    fun due(passage: Passage, lastTrainedAt: Long?, now: Long): Boolean {
        val days = days(passage) ?: return false
        return now > dueDay(days, lastTrainedAt) * DAY_MS
    }

    /**
     * The day a passage repeated every [days] days and last trained at [lastTrainedAt] (null for
     * never) is due on, as shown: [today] when that day has come already.
     */
    fun nextDay(days: Int, lastTrainedAt: Long?, today: LocalDate): LocalDate =
        maxOf(LocalDate.ofEpochDay(dueDay(days, lastTrainedAt)), today)

    /** One day more than [days], from not repeated to every day; at most [MOST]. */
    fun more(days: Int?): Int = minOf((days ?: 0) + 1, MOST)

    /** One day fewer than [days]; below every day it is no longer repeated. */
    fun fewer(days: Int?): Int? = days?.takeIf { it > 1 }?.let { minOf(it, MOST + 1) - 1 }

    /** The day, counted from the epoch, a passage repeated every [days] days is due on. */
    private fun dueDay(days: Int, lastTrainedAt: Long?): Long = ((lastTrainedAt ?: 0L) + days * DAY_MS) / DAY_MS

    private const val DAY_MS = 24 * 60 * 60 * 1000L
}
