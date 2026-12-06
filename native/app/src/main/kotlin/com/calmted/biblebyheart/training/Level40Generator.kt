package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText

/**
 * Level 4: the person types the passage. Level 5 asks the same way, so it is made here too.
 *
 * The test may ask only one or two sentences in a row, leaning toward those with wrong words;
 * the test that would complete the run to the next level asks the whole passage. A passage of
 * more than [PassageText.FIRST_FEW_WORDS] words starts, by chance, from its address or from
 * its first words; a shorter one always from its address.
 */
object Level40Generator {
    fun create(input: TestInput, passage: Passage, level: TestLevel = TestLevel.L40): PlannedTest {
        val text = input.textOf(passage)
        val lastBeforeLevelUp = PerfectRun.of(input.history, passage) >= TestRules.PERFECT_RUN_TO_LEVEL_UP - 1
        val sentences = if (lastBeforeLevelUp) {
            null
        } else {
            SentenceRuns.weighted(input, PassageText.sentences(text), ErrorWords.of(input.history, passage.id), minCount = 0)
        }
        val showsAddress = PassageText.words(text).size <= PassageText.FIRST_FEW_WORDS || input.coin()
        return PlannedTest(
            passageId = passage.id,
            level = level,
            question = TestQuestion(showsAddress = showsAddress, sentences = sentences),
        )
    }
}
