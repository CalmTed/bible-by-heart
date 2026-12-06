package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry

/**
 * How long a test took, in milliseconds: every try at it added up. A try whose clock went
 * backwards counts as no time rather than taking time away.
 */
internal fun HistoryEntry.timeMs(): Long = tries.sumOf { maxOf(0L, it.finishedAt - it.startedAt) }
