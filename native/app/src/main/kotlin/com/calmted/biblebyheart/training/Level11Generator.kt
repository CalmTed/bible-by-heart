package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.text.PassageText

/**
 * Level 1, second kind: the person reads the address and picks the passage's text among
 * [TestRules.OPTION_COUNT] passages of the same translation, the ones nearest to it in the Bible
 * the most likely. Once the passage has a perfect run, every option shows the same part.
 *
 * Its options come only from the library, counted inside the passage's own translation: when
 * that cannot offer enough of them, the test becomes level 1's first kind, which needs no
 * library.
 */
object Level11Generator {
    /** How many of the nearest passages the wrong options are drawn from. */
    private const val NEAREST_POOL = TestRules.OPTION_COUNT * 4

    private const val OTHER_BOOK = 1_000_000
    private const val OTHER_DETAIL = 100_000

    fun create(input: TestInput, passage: Passage): PlannedTest {
        val sameTranslation = input.passages.filter { it.translationId == passage.translationId }
        if (sameTranslation.size < TestRules.OPTION_COUNT) return Level10Generator.create(input, passage)

        val verseCount = passage.address.verseCount(Numbering.of(passage.translationId))
        val nearest = sameTranslation
            .filter { it.address.distanceTo(passage.address) != 0 }
            .sortedBy { remoteness(it, passage, verseCount) }
            .take(NEAREST_POOL)
        val wrong = nearest.filter { it.id != passage.id }.shuffled(input.random).take(TestRules.OPTION_COUNT - 1)
        val options = (wrong + passage).shuffled(input.random)

        val mostSentences = options.maxOf { PassageText.sentences(input.textOf(it)).size }
        val range = if (PerfectRun.of(input.history, passage) == 0 || mostSentences == 0) {
            null
        } else {
            val start = input.between(0, mostSentences - 1)
            start until input.between(start + 1, mostSentences)
        }

        return PlannedTest(
            passageId = passage.id,
            level = TestLevel.L11,
            question = TestQuestion(passageOptionIds = options.map { it.id }, sentences = range),
        )
    }

    /** How unlike [target] a passage is: another book outweighs everything else together. */
    private fun remoteness(other: Passage, target: Passage, targetVerseCount: Int): Int {
        var weight = 0
        if (other.address.book != target.address.book) weight += OTHER_BOOK
        if (other.address.startChapter != target.address.startChapter) weight += OTHER_DETAIL
        if (other.address.startVerse != target.address.startVerse) weight += OTHER_DETAIL
        if (other.address.verseCount(Numbering.of(other.translationId)) != targetVerseCount) weight += OTHER_DETAIL
        return weight
    }
}
