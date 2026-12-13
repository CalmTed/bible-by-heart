package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/**
 * A passage's words cut into phrases, the pieces level 3's "in order" kind puts back: a phrase
 * ends where a word ends in punctuation, holds at least [FEWEST_WORDS] words and at most
 * [MOST_WORDS], and a text of three words or more gives at least [FEWEST_PHRASES] phrases,
 * which wins over the fewest words.
 */
object Phrases {
    const val FEWEST_WORDS = 2
    const val MOST_WORDS = 6
    const val FEWEST_PHRASES = 3

    private val ENDS_IN_PUNCTUATION = Regex("[,;:.!?-][\"')]*$")

    /** The phrases of [words] as ranges of their indexes, in order, together covering every word. */
    fun of(words: List<String>): List<IntRange> {
        if (words.isEmpty()) return emptyList()
        val cut = mutableListOf<IntRange>()
        var start = 0
        words.forEachIndexed { index, word ->
            if (index == words.lastIndex || ENDS_IN_PUNCTUATION.containsMatchIn(word)) {
                cut += start..index
                start = index + 1
            }
        }
        val pieces = merged(cut).flatMap(::split).toMutableList()
        while (pieces.size < FEWEST_PHRASES) {
            val longest = pieces.maxBy { it.count() }
            if (longest.count() < 2) break
            val at = pieces.indexOf(longest)
            val middle = longest.first + longest.count() / 2
            pieces[at] = longest.first until middle
            pieces.add(at + 1, middle..longest.last)
        }
        return pieces
    }

    /** The phrases of [words] from index [from] until [until], as indexes into [words]. */
    fun within(words: List<String>, from: Int, until: Int): List<IntRange> {
        val start = from.coerceIn(0, words.size)
        val end = until.coerceIn(start, words.size)
        return of(words.subList(start, end)).map { (it.first + start)..(it.last + start) }
    }

    /**
     * The words a sentence [range] of [text] covers, as indexes into the text's words; every word
     * for a null range. Sentences can split a word ("Hi.there"), so the end never passes the last word.
     */
    fun wordsOf(text: String, range: IntRange?): IntRange {
        val count = PassageText.words(text).size
        if (range == null) return 0 until count
        val sentences = PassageText.sentences(text)
        val first = minOf(SentenceRuns.wordsBefore(sentences, minOf(range.first, sentences.size)), count)
        val end = minOf(SentenceRuns.wordsBefore(sentences, minOf(range.last + 1, sentences.size)), count)
        return first until maxOf(first, end)
    }

    /** A piece too short joins the next one, the last one the one before it. */
    private fun merged(pieces: List<IntRange>): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var pending: IntRange? = null
        for (piece in pieces) {
            val joined = pending?.let { it.first..piece.last } ?: piece
            if (joined.count() < FEWEST_WORDS) {
                pending = joined
            } else {
                out += joined
                pending = null
            }
        }
        pending?.let { short ->
            if (out.isEmpty()) out += short else out[out.lastIndex] = out.last().first..short.last
        }
        return out
    }

    /** A piece too long cut into as few near-equal parts as keep each within [MOST_WORDS]. */
    private fun split(piece: IntRange): List<IntRange> {
        val size = piece.count()
        val parts = (size + MOST_WORDS - 1) / MOST_WORDS
        if (parts <= 1) return listOf(piece)
        return (0 until parts).map { part ->
            (piece.first + size * part / parts) until (piece.first + size * (part + 1) / parts)
        }
    }
}
