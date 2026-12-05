package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText

/**
 * Level 2, first kind: the person reads the passage and finds its address in the address
 * picker. Once the passage has a perfect run, the test may show only a run of its sentences.
 */
object Level20Generator {
    fun create(input: TestInput, passage: Passage): PlannedTest = PlannedTest(
        passageId = passage.id,
        level = TestLevel.L20,
        question = TestQuestion(sentences = partToAsk(input, passage)),
    )

    /**
     * A run of sentences anywhere in the passage, or null for the whole passage: always before a
     * perfect run, and when the run drawn is empty, too short to ask, or covers every sentence.
     */
    private fun partToAsk(input: TestInput, passage: Passage): IntRange? {
        val sentences = PassageText.sentences(input.textOf(passage))
        val start = if (sentences.size > 1) input.between(0, sentences.size - 1) else 0
        val end = if (sentences.size > 1) input.between(start, sentences.size) else sentences.size
        val whole = PerfectRun.of(input.history, passage) == 0 ||
            PassageText.joinSentences(sentences.subList(start, end)).length < TestRules.MIN_SENTENCE_LENGTH ||
            (start == 0 && end == sentences.size)
        return if (whole) null else start until end
    }
}
