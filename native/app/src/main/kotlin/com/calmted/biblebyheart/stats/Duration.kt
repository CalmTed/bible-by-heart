package com.calmted.biblebyheart.stats

import android.content.res.Resources
import com.calmted.biblebyheart.R
import kotlin.math.max

/** A duration split for display: whole [minutes] and the [seconds] left, to the nearest second. */
data class ShownDuration(val minutes: Long, val seconds: Long)

/** [ms] split for display: under a minute only seconds, from a minute on minutes and the seconds left. */
fun shownDuration(ms: Long): ShownDuration {
    val seconds = (max(0L, ms) + MS_PER_SECOND / 2) / MS_PER_SECOND
    return ShownDuration(seconds / SECONDS_PER_MINUTE, seconds % SECONDS_PER_MINUTE)
}

/** [ms] as the interface says it: "45 s" under a minute, "1 min 5 s" from a minute on. */
fun Resources.duration(ms: Long): String {
    val shown = shownDuration(ms)
    return if (shown.minutes == 0L) {
        getString(R.string.duration_seconds, shown.seconds)
    } else {
        getString(R.string.duration_minutes_seconds, shown.minutes, shown.seconds)
    }
}

private const val MS_PER_SECOND = 1_000L
private const val SECONDS_PER_MINUTE = 60L
