package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/** Picking a run of sentences to ask, leaning toward the sentences the person gets wrong. */
object SentenceRuns {
    /**
     * A run of one or two sentences, at least [minCount], or null for none. A passage of two
     * sentences gives at most one; a passage of one gives none. Each sentence's chance to start
     * the run grows with the times its words were wrong. In a passage of three or more
     * sentences the run never reaches the last one.
     */
    fun weighted(input: TestInput, sentences: List<String>, errorWords: List<ErrorWord>, minCount: Int): IntRange? {
        if (sentences.size < 2) return null
        val count = input.between(minCount, if (sentences.size == 2) 1 else 2)
        if (count == 0) return null
        val lastStart = if (sentences.size == 2) 1 else sentences.size - 1 - count
        val starts = (0..lastStart).flatMap { i -> List(timesWrong(sentences, i, errorWords) + 1) { i } }
        val start = starts[input.between(0, starts.size - 1)]
        return start until start + count
    }

    /** How many times the words of sentence [index] were wrong; a later sentence's last word does not count. */
    private fun timesWrong(sentences: List<String>, index: Int, errorWords: List<ErrorWord>): Int {
        val first = wordsBefore(sentences, index)
        val end = first + PassageText.words(sentences[index]).size - if (index == 0) 0 else 1
        return errorWords.filter { it.index in first until end }.sumOf { it.times }
    }

    /** How many words the sentences before [index] hold: the word index the sentence starts at. */
    fun wordsBefore(sentences: List<String>, index: Int): Int =
        PassageText.words(PassageText.joinSentences(sentences.subList(0, index))).size
}
