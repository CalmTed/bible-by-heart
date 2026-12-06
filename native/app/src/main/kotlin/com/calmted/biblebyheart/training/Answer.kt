package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address

/**
 * What the person gave as the answer to a test: one of its options, an address picked in the
 * address picker, or a passage found by its first words.
 */
sealed interface Answer {
    data class Option(val index: Int) : Answer

    data class At(val address: Address) : Answer

    data class Found(val passageId: String) : Answer
}
