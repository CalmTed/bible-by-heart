package com.calmted.biblebyheart.training

/**
 * Passages that slip come to training more often. A passage's slips are how many of its
 * [RECENT_TESTS] latest tests had any error; each slip shortens the wait before it comes again,
 * so one slip brings it about twice as often, two slips three times, and clean runs bring it back
 * to its turn. The slips are used inside only, never shown.
 */
object Slipping {
    /** How many of a passage's latest tests count its slips. */
    const val RECENT_TESTS = 5

    /**
     * How long a passage last trained at [lastTrainedAt] (null for never) has waited at [now], as
     * training weighs it: the time since then, times one more than its [slips]. Never trained has
     * waited the longest of all, slips or not.
     */
    fun waited(lastTrainedAt: Long?, slips: Int, now: Long): Long {
        if (lastTrainedAt == null) return Long.MAX_VALUE
        return maxOf(0L, now - lastTrainedAt) * (1 + slips.coerceIn(0, RECENT_TESTS))
    }
}
