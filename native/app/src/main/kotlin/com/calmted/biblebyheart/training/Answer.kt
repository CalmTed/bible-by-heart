package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address

/**
 * What the person gave as the answer to a test: one of its options, an address picked in the
 * address picker, a passage found by its first words, a missing word put into a gap, a
 * word taken while typing, the typed passage, or text put into its field at once.
 */
sealed interface Answer {
    data class Option(val index: Int) : Answer

    data class At(val address: Address) : Answer

    data class Found(val passageId: String) : Answer

    /** The bank's word at passage index [word], put into gap number [gap] of the gaps' order. */
    data class Word(val gap: Int, val word: Int) : Answer

    /** The [word] taken from the row of a typed passage's words, with [typed] in the field. */
    data class Taken(val typed: String, val word: String) : Answer

    /** The whole passage typed, as [text]. */
    data class Typed(val text: String) : Answer

    /** Text put into the field at once, pasted or a whole word suggested, with [typed] in the field before it. */
    data class Pasted(val typed: String) : Answer

    /** Whether the answer fills the text in, before the address is asked. */
    val fills: Boolean
        get() = this is Word || this is Taken || this is Typed || this is Pasted
}
