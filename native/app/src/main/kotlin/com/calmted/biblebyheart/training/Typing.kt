package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/**
 * Level 4's typing: the asked [text] typed out from [start], the opening words a test gives
 * instead of the address, or nothing. A part of a longer passage has the sentences around it,
 * [before] and [after], shown quiet as they are read; empty where the part starts or ends the passage. A word is typed by hand or taken from the row of the
 * passage's own words that start with what is typed; a word taken where another stands is a
 * wrong answer, letters that do not fit are only shown as such.
 *
 * What is typed is split on single spaces, as a field holds it: "In the " is two words and an
 * empty third one being typed.
 */
data class Typing(val text: String, val start: String = "", val before: String = "", val after: String = "") {
    val words: List<String> = PassageText.words(text)

    /** The text as it is typed: its words with one space between them. */
    private val spaced = words.joinToString(" ")

    /** How many characters of [typed] fit the passage from its start, forgiven as [done] forgives. */
    fun fitting(typed: String): Int = minOf(PassageText.typedFitLength(typed, spaced), typed.length)

    /** Whether [typed] is the whole text, lookalikes, case and ungraded punctuation forgiven. */
    fun done(typed: String): Boolean = PassageText.typedEquals(typed, text)

    /** The index of the word [typed] is in the middle of, or about to start. */
    fun at(typed: String): Int = typed.split(" ").size - 1

    /**
     * The words to take for the one being typed in [typed]: the passage's own words from its
     * place on that start with it, each once, the likest first. None while nothing of it is
     * typed, or once it is typed out exactly.
     */
    fun row(typed: String): List<String> {
        val partial = typed.split(" ").last()
        if (partial.isEmpty()) return emptyList()
        val index = at(typed)
        val word = words.getOrNull(index)
        if (word != null && typedOut(partial, word)) return emptyList()
        return words.drop(index)
            .filter { PassageText.typedStartsWith(it, partial) }
            .distinct()
            .sortedByDescending { PassageText.wordSimilarity(partial, it) }
    }

    /** Whether [word], taken with [typed] in the field, is the word that stands there. */
    fun isRight(typed: String, word: String): Boolean =
        words.getOrNull(at(typed))?.let { PassageText.typedEquals(word, it) } == true

    /**
     * [typed] with the word being typed replaced by [word] and a space after it. A right word
     * is put in as the passage writes it; when a lone mark, a dash or a colon, stands after it,
     * the mark comes along, so nobody hunts for it on the keyboard.
     */
    fun take(typed: String, word: String): String {
        val before = typed.split(" ").dropLast(1)
        val index = before.size
        if (!isRight(typed, word)) return (before + word).joinToString(" ") + " "
        val mark = words.getOrNull(index + 1)?.takeIf { PassageText.foldTypeable(it) in LONE_MARKS }
        return (before + words[index] + listOfNotNull(mark)).joinToString(" ") + " "
    }

    /** Whether [partial] is [word] letter for letter, lookalikes and case forgiven. */
    private fun typedOut(partial: String, word: String): Boolean =
        PassageText.foldTypeable(partial).length == PassageText.foldTypeable(word).length &&
            PassageText.typedStartsWith(word, partial)

    companion object {
        /** Marks a passage may hold as a word of their own, between two clauses. */
        private val LONE_MARKS = setOf("-", ":", ";", ".", ",")
    }
}
