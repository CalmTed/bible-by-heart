package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import kotlin.random.Random

/**
 * What a generator draws on: the library to take options from, the history to learn from, the
 * text of each passage, and the source of chance (fixed in tests).
 *
 * [textOf] answers with a passage's text wherever it lives, so an ESV passage, which keeps no
 * text of its own, still has sentences.
 */
class TestInput(
    passages: List<Passage>,
    val history: List<HistoryEntry>,
    val textOf: (Passage) -> String,
    val random: Random = Random.Default,
) {
    /** The live passages; a deleted one is never offered as an option. */
    val passages: List<Passage> = passages.filter { !it.deleted }

    /** A whole number from [from] to [to], both included; [from] when the range is empty. */
    fun between(from: Int, to: Int): Int = if (to <= from) from else random.nextInt(from, to + 1)

    /** True half of the time. */
    fun coin(): Boolean = random.nextBoolean()
}
