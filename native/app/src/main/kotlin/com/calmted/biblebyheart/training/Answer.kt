package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address

/**
 * What the person gave as the answer to a test: one of its options, an address picked in the
 * address picker, a passage found by its first words, or a missing word put into a gap.
 */
sealed interface Answer {
    data class Option(val index: Int) : Answer

    data class At(val address: Address) : Answer

    data class Found(val passageId: String) : Answer

    /** The bank's word at passage index [word], put into gap number [gap] of the gaps' order. */
    data class Word(val gap: Int, val word: Int) : Answer
}
