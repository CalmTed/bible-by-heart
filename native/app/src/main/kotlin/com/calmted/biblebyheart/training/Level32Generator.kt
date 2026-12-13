package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText
import java.text.Collator

/**
 * Level 3's "in order" kind: the passage cut into [Phrases], every phrase missing, put back in
 * order from a bank.
 *
 * The whole passage is asked while it holds at most [MOST_PHRASES] phrases; a longer one asks a
 * run of whole sentences that holds about that many, its first sentence drawn leaning toward
 * those with wrong words. The question's missing words are the phrases' first words, in the
 * bank's order: alphabetical by the phrase.
 */
object Level32Generator {
    const val MOST_PHRASES = 12

    fun create(input: TestInput, passage: Passage): PlannedTest {
        val text = input.textOf(passage)
        val words = PassageText.words(text)
        val range = if (Phrases.of(words).size <= MOST_PHRASES) null else sentenceRun(input, passage, text, words)
        val asked = Phrases.wordsOf(text, range)
        val phrases = Phrases.within(words, asked.first, asked.last + 1)
        val collator = Collator.getInstance()
        return PlannedTest(
            passageId = passage.id,
            level = TestLevel.L32,
            question = TestQuestion(
                missingWords = phrases.sortedWith(compareBy(collator) { phraseText(words, it) }).map { it.first },
                sentences = range,
            ),
        )
    }

    /**
     * A run of sentences of [text] starting at one drawn with a chance that grows with the times
     * its words were wrong, and taking the sentences after it while the run holds at most
     * [MOST_PHRASES] phrases; at least its first sentence, however long.
     */
    private fun sentenceRun(input: TestInput, passage: Passage, text: String, words: List<String>): IntRange? {
        val sentences = PassageText.sentences(text)
        if (sentences.isEmpty()) return null
        val errorWords = ErrorWords.of(input.history, passage.id)
        val starts = sentences.indices.flatMap { i -> List(SentenceRuns.timesWrong(sentences, i, errorWords) + 1) { i } }
        val start = starts[input.between(0, starts.size - 1)]
        var end = start
        while (end + 1 < sentences.size) {
            val covered = Phrases.wordsOf(text, start..end + 1)
            if (Phrases.within(words, covered.first, covered.last + 1).size > MOST_PHRASES) break
            end++
        }
        return start..end
    }

    private fun phraseText(words: List<String>, phrase: IntRange): String = words.subList(phrase.first, phrase.last + 1).joinToString(" ")
}
