package com.calmted.biblebyheart.ui.motion

import com.calmted.biblebyheart.ui.theme.Motion

/**
 * How long a view that came back into sight with its screen waits before it moves, so that what
 * changed meanwhile is seen changing, not hidden in the screen's own move. A view on the display for the
 * first time waits for nothing. [nowNanos] is the clock's time.
 */
class Arrival(private val nowNanos: () -> Long) {
    private var wasSeen = false
    private var restsAt = Long.MIN_VALUE

    /** The view came into a window. */
    fun arrived() {
        if (wasSeen) restsAt = nowNanos() + Motion.AFTER_ENTER_MS * NANOS_PER_MS
        wasSeen = true
    }

    /** What is left of the wait, in milliseconds; 0 once the screen rests. */
    val waitMs: Long
        get() = if (restsAt == Long.MIN_VALUE) 0L else ((restsAt - nowNanos()) / NANOS_PER_MS).coerceAtLeast(0L)

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
    }
}
