package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R
import kotlin.math.max

/**
 * A duration split for display: whole [hours], the [minutes] left and the [seconds] left. From an
 * hour on the seconds are dropped and the minutes rounded to the nearest; below it the seconds are
 * rounded to the nearest.
 */
data class ShownDuration(val hours: Long, val minutes: Long, val seconds: Long)

/** [ms] split for display: under a minute only seconds, then minutes and seconds, from an hour on hours and minutes. */
fun shownDuration(ms: Long): ShownDuration {
    val seconds = (max(0L, ms) + MS_PER_SECOND / 2) / MS_PER_SECOND
    if (seconds < SECONDS_PER_HOUR) return ShownDuration(0, seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
    val minutes = (seconds + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE
    return ShownDuration(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR, 0)
}

/** [ms] as the interface says it: "45 s" under a minute, "1 min 5 s" from a minute on, "2 h 5 min" from an hour on. */
fun Resources.duration(ms: Long): String {
    val shown = shownDuration(ms)
    return when {
        shown.hours > 0 -> getString(R.string.duration_hours_minutes, shown.hours, shown.minutes)
        shown.minutes > 0 -> getString(R.string.duration_minutes_seconds, shown.minutes, shown.seconds)
        else -> getString(R.string.duration_seconds, shown.seconds)
    }
}

private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val SECONDS_PER_HOUR = SECONDS_PER_MINUTE * MINUTES_PER_HOUR
