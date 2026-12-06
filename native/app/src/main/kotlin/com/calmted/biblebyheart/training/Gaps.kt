package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/**
 * Level 3's missing words: the passage's [words] and the indexes of the [missing] ones in the
 * bank's order. They are put back in the order they stand in the passage, one gap after another.
 */
data class Gaps(val words: List<String>, val missing: List<Int>) {
    /** The missing words in the order they are put back: by their place in the passage. */
    val order: List<Int> = missing.sorted()

    val count: Int
        get() = missing.size

    /**
     * Whether the bank's word [word] fits gap number [gap] of [order]: it is that word, or the
     * same word standing elsewhere, as two banked "and"s are one word to read.
     */
    fun fits(gap: Int, word: Int): Boolean {
        val wanted = order.getOrNull(gap) ?: return false
        return word == wanted || PassageText.sameWord(words[word], words[wanted])
    }

    /** The bank's words not yet [used], in the bank's order. */
    fun bank(used: List<Int>): List<Int> = missing.filter { it !in used }
}
