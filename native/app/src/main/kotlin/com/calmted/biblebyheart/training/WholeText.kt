package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText

/**
 * A passage's whole text as a test shows it once it is done, whatever part of it was asked: the
 * [asked] part, and the sentences [before] and [after] it, empty where it starts or ends the passage.
 */
data class WholeText(val before: String, val asked: String, val after: String) {
    val text: String = listOf(before, asked, after).filter { it.isNotEmpty() }.joinToString(" ")

    /** Where in [text] the asked part starts and, exclusive, where it ends. */
    val askedFrom: Int = if (before.isEmpty()) 0 else before.length + 1
    val askedUntil: Int = askedFrom + asked.length

    /** Whether only a part of the passage was asked, so the rest of it is new to see once the test is done. */
    val isPartAsked: Boolean get() = before.isNotEmpty() || after.isNotEmpty()

    companion object {
        /**
         * [text] with the sentences of [range] asked; all of it for no range, and for one past the
         * end of a text edited since the test was planned.
         */
        fun of(text: String, range: IntRange?): WholeText {
            val sentences = PassageText.sentences(text)
            if (range == null || range.first >= sentences.size) return WholeText("", text, "")
            val end = minOf(range.last + 1, sentences.size)
            return WholeText(
                PassageText.joinSentences(sentences.subList(0, range.first)),
                PassageText.joinSentences(sentences.subList(range.first, end)),
                PassageText.joinSentences(sentences.subList(end, sentences.size)),
            )
        }
    }
}
