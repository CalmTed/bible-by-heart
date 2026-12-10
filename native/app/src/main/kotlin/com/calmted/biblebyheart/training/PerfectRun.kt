package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage

/**
 * How many of a passage's latest tests in a row were passed with no error at its highest level
 * or above. The count stops at the first test that was not. Generators ask only a part of the
 * passage once there is such a run.
 */
object PerfectRun {
    fun of(history: List<HistoryEntry>, passage: Passage): Int =
        history.asSequence()
            .filter { it.passageId == passage.id }
            .sortedByDescending { it.createdAt }
            .takeWhile { counts(it, passage) }
            .count()

    /** Whether [test] keeps the perfect run of [passage]: passed with no error at its highest level or above. */
    fun counts(test: HistoryEntry, passage: Passage): Boolean = test.level.passageLevel >= passage.maxLevel && test.errorCount == 0
}
