package com.calmted.biblebyheart.stats

import java.util.Locale

/** [ms] as hours, minutes and seconds, "01:05:09"; the hours grow past two digits when they need to. */
fun clockTime(ms: Long): String {
    val seconds = maxOf(0L, ms) / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}

/** A change shown beside its number: "+3" when it grew or stayed, "-2" when it fell. */
fun signed(change: Int): String = if (change >= 0) "+$change" else change.toString()

/** [ms] as whole hours and the minutes left over, to the nearest minute. */
fun hoursAndMinutes(ms: Long): Pair<Long, Long> {
    val minutes = (maxOf(0L, ms) + MS_PER_MINUTE / 2) / MS_PER_MINUTE
    return minutes / MINUTES_PER_HOUR to minutes % MINUTES_PER_HOUR
}

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
