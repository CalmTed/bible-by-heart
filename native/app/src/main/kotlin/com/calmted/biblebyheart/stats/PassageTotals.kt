package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel

/**
 * The totals of one passage's training, for its screen.
 *
 * [hardWords] and [mixedUpWith] come from the errors and are only for guidance (which words to
 * mark softly, which passage it is often mixed up with); how often is used for ranking and is
 * never shown as a count.
 */
data class PassageTotals(
    val timeMs: Long,
    val tests: Int,
    val averageTestMs: Long,
    val byLevel: Map<PassageLevel, LevelTotal>,
    /** How often each word slipped, by its index in the passage; words that never slipped are left out. */
    val hardWords: Map<Int, Int>,
    /** The addresses given in place of this one, most often first, at most [MIXED_UP_LIMIT]. */
    val mixedUpWith: List<Address>,
    /** The address given most often in place of this one, once it was given at least [OFTEN] times; null for none. */
    val oftenMixedUpWith: Address? = null,
) {
    /**
     * The words that slip most, to mark softly: those that slipped at least [OFTEN] times, the
     * [SLIPPING_MARKED] that slipped most, a tie going to the word earlier in the passage.
     */
    fun slipping(): Set<Int> = hardWords.entries
        .filter { it.value >= OFTEN }
        .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
        .take(SLIPPING_MARKED)
        .mapTo(HashSet()) { it.key }

    companion object {
        const val MIXED_UP_LIMIT = 10

        /** How many times a word slips, or an address is given in place of this one, before it counts as often. */
        const val OFTEN = 2

        /** The most words marked as slipping. */
        const val SLIPPING_MARKED = 3

        /**
         * A test's time is all its tries ([HistoryEntry.timeMs]). A wrong address and a wrong passage
         * picked in its place both count as a mix-up, the passage by its address; a deleted
         * passage's address still counts, a passage no longer known adds nothing. Addresses that
         * start on the same verse count as one, under the address given first.
         */
        fun of(passage: Passage, history: List<HistoryEntry>, passages: List<Passage>): PassageTotals {
            val tests = history.filter { it.passageId == passage.id }
            val timeMs = tests.sumOf { it.timeMs() }
            val byLevel = tests.groupBy { it.level.passageLevel }
            val addressOf = passages.associate { it.id to it.address }
            val given = tests.flatMap { test -> test.wrongAddresses + test.wrongPassageIds.mapNotNull(addressOf::get) }
            val ranked = mostOften(given)
            return PassageTotals(
                timeMs = timeMs,
                tests = tests.size,
                averageTestMs = if (tests.isEmpty()) 0 else timeMs / tests.size,
                byLevel = PassageLevel.entries.associateWith { level ->
                    val atLevel = byLevel[level].orEmpty()
                    LevelTotal(atLevel.size, atLevel.sumOf { it.timeMs() })
                },
                hardWords = tests.flatMap { it.wrongWords }.groupingBy { it.index }.eachCount(),
                mixedUpWith = ranked.take(MIXED_UP_LIMIT).map { it.first },
                oftenMixedUpWith = ranked.firstOrNull()?.takeIf { it.second >= OFTEN }?.first,
            )
        }

        /** The addresses ranked by how often they were given, with how often, ties in the order first given. */
        private fun mostOften(given: List<Address>): List<Pair<Address, Int>> {
            val counted = mutableListOf<Pair<Address, Int>>()
            for (address in given) {
                val at = counted.indexOfFirst { it.first.distanceTo(address) == 0 }
                if (at < 0) counted += address to 1 else counted[at] = counted[at].let { it.first to it.second + 1 }
            }
            return counted.sortedByDescending { it.second }
        }
    }
}
