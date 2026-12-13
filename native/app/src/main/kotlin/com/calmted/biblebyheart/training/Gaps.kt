package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/**
 * Level 3's missing pieces: the passage's [words] and the first word index of each [missing]
 * piece in the bank's order. A piece is one word, or, where [ends] gives the index it stops
 * before, a phrase from its first word. They are put back in the order they stand in the
 * passage, one gap after another.
 */
data class Gaps(val words: List<String>, val missing: List<Int>, val ends: Map<Int, Int> = emptyMap()) {
    /** The missing pieces in the order they are put back: by their place in the passage. */
    val order: List<Int> = missing.sorted()

    private val gapOfWord: Map<Int, Int> = buildMap {
        order.forEachIndexed { gap, first -> for (word in span(first)) put(word, gap) }
    }

    val count: Int
        get() = missing.size

    /** The word indexes of the piece that starts at [first]. */
    fun span(first: Int): IntRange = first until (ends[first] ?: (first + 1)).coerceAtMost(words.size)

    /** The piece that starts at [first], as it reads. */
    fun text(first: Int): String = span(first).joinToString(" ") { words[it] }

    /** Which gap of [order] the word at [index] stands in; null for a word that is not missing. */
    fun gapOf(index: Int): Int? = gapOfWord[index]

    /**
     * Whether the bank's piece [word] fits gap number [gap] of [order]: it is that piece, or one
     * that reads the same standing elsewhere, as two banked "and"s are one word to read.
     */
    fun fits(gap: Int, word: Int): Boolean {
        val wanted = order.getOrNull(gap) ?: return false
        if (word == wanted) return true
        val given = span(word).map { words[it] }
        val right = span(wanted).map { words[it] }
        return given.size == right.size && given.indices.all { PassageText.sameWord(given[it], right[it]) }
    }

    /** The bank's pieces not yet [used], in the bank's order. */
    fun bank(used: List<Int>): List<Int> = missing.filter { it !in used }

    companion object {
        /**
         * Level 3's "in order" kind: [words] with the phrases starting at [firsts] (in the bank's
         * order) missing, the last of them reaching to [end].
         */
        fun ofPhrases(words: List<String>, firsts: List<Int>, end: Int): Gaps {
            val sorted = firsts.sorted()
            val ends = sorted.zipWithNext().toMap() + (sorted.lastOrNull()?.let { mapOf(it to end) } ?: emptyMap())
            return Gaps(words, firsts, ends)
        }
    }
}
