package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering

/**
 * How much ESV text the device may keep: at most [MAX_VERSES] verses in all and at most half
 * the verses of any one book, the limit Crossway's terms set for keeping its text. A verse is
 * counted once however many kept addresses share it. ESV numbers its verses as the KJV does.
 */
object EsvAllowance {
    const val MAX_VERSES = 500

    sealed interface Plan {
        /** Keep the text, after dropping the kept text of [drop]. */
        data class Keep(val drop: List<Address>) : Plan

        /** The text does not fit: it is not kept, and is fetched each time it is needed. */
        data object Skip : Plan
    }

    /**
     * Whether the text of [address] may join the text kept for [kept]. When it does not fit,
     * room is made by dropping [droppable] addresses, in their order, taking only those that
     * bring the overflow down; if even all of them cannot make room, nothing is dropped.
     */
    fun plan(kept: List<Address>, droppable: List<Address>, address: Address): Plan {
        var remaining = kept.filter { it != address }
        val dropped = mutableListOf<Address>()
        for (candidate in droppable) {
            if (overflow(remaining, address) == 0) break
            if (candidate !in remaining) continue
            val without = remaining - candidate
            if (overflow(without, address) < overflow(remaining, address)) {
                remaining = without
                dropped += candidate
            }
        }
        if (overflow(remaining, address) > 0) return Plan.Skip
        // A later, larger drop can make an earlier one needless: it goes back while the text still fits.
        for (candidate in dropped.reversed()) {
            if (overflow(remaining + candidate, address) == 0) {
                remaining = remaining + candidate
                dropped -= candidate
            }
        }
        return Plan.Keep(dropped)
    }

    /** By how many verses keeping [address] beside [kept] goes past the limit, in all and in its book. */
    private fun overflow(kept: List<Address>, address: Address): Int {
        val all = verses(kept + address)
        val inBook = all.count { it.book == address.book }
        val bookLimit = Numbering.KJV.verseCount(address.book) / 2
        return maxOf(0, all.size - MAX_VERSES) + maxOf(0, inBook - bookLimit)
    }

    private fun verses(addresses: List<Address>): Set<Verse> =
        addresses.flatMapTo(HashSet()) { a -> a.verses(Numbering.KJV).map { (chapter, verse) -> Verse(a.book, chapter, verse) } }

    private data class Verse(val book: Int, val chapter: Int, val verse: Int)
}
