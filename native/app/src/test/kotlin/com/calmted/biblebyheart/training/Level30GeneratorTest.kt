package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Level30GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT, maxLevel = PassageLevel.THREE)
    private val wordCount = PassageText.words(LONG_TEXT).size

    private fun run(length: Int) = perfectRun("j", length, TestLevel.L30)

    private fun missing(history: List<HistoryEntry>, seed: Int) =
        Level30Generator.create(input(listOf(john), history, seed), john).question.missingWords

    @Test
    fun asksAtLevelThreeWithDistinctWordsOfThePassage() {
        for (length in listOf(0, 1, 2, 4)) {
            for (seed in seeds) {
                val test = Level30Generator.create(input(listOf(john), run(length), seed), john)
                assertEquals(TestLevel.L30, test.level)
                assertEquals("j", test.passageId)
                val words = test.question.missingWords
                assertTrue(words.all { it in 0 until wordCount })
                assertEquals(words.size, words.toSet().size)
            }
        }
    }

    @Test
    fun theTestThatCompletesTheRunToTheNextLevelAsksEveryWord() {
        for (seed in seeds) {
            assertEquals((0 until wordCount).toSet(), missing(run(TestRules.PERFECT_RUN_TO_LEVEL_UP), seed).toSet())
        }
    }

    @Test
    fun missingWordsComeInTheBanksAlphabeticalOrderWhateverTheirCase() {
        val short = passage("s", Address(42, 11, 35), text = "world Son and God.", maxLevel = PassageLevel.THREE)
        val test = Level30Generator.create(input(listOf(short), perfectRun("s", 4, TestLevel.L30)), short)
        assertEquals(listOf(2, 3, 1, 0), test.question.missingWords)
    }

    @Test
    fun beforeAPerfectRunAFewSmallIslandsGoMissing() {
        val sizes = seeds.map { missing(emptyList(), it).size }
        assertTrue(sizes.all { it <= 3 * 5 })
        assertTrue(sizes.any { it > 0 })
    }

    @Test
    fun afterAPerfectRunTheFirstOrSecondSentenceOrBothMayGoMissingWhole() {
        val first = 0 until 13
        val second = 13 until 25
        val asked = seeds.map { missing(run(1), it).toSet() }
        assertTrue(first.toSet() in asked)
        assertTrue(second.toSet() in asked)
        assertTrue((0 until 25).toSet() in asked)
    }

    @Test
    fun aPerfectRunAtALowerLevelDoesNotCount() {
        val lowerRun = perfectRun("j", 4, TestLevel.L20)
        for (seed in seeds) {
            assertTrue(missing(lowerRun, seed).size <= 3 * 5)
        }
    }

    @Test
    fun wordsTheyGotWrongGoMissingMoreOften() {
        val wrong = listOf(entry("j", 100, TestLevel.L30, errorCount = 1, wrongWords = List(5) { WrongWord(30, "x") }))
        val withErrors = seeds.count { 30 in missing(wrong, it) }
        val without = seeds.count { 30 in missing(emptyList(), it) }
        assertTrue("$withErrors vs $without", withErrors > 2 * without)
    }

    @Test
    fun aWordSplitBetweenSentencesNeverAsksPastTheLastWord() {
        val joined = passage(
            "h", Address(42, 11, 35), maxLevel = PassageLevel.THREE,
            text = "Hi.there friend.and.so. Next one here.now. Third one.is.long here.",
        )
        val count = PassageText.words(joined.text).size
        for (seed in seeds) {
            val test = Level30Generator.create(input(listOf(joined), perfectRun("h", 1, TestLevel.L30), seed), joined)
            assertTrue(test.question.missingWords.all { it in 0 until count })
        }
    }

    @Test
    fun anEmptyTextAsksNoWords() {
        val empty = passage("e", Address(42, 11, 35), text = "", maxLevel = PassageLevel.THREE)
        for (seed in seeds) {
            assertTrue(Level30Generator.create(input(listOf(empty), seed = seed), empty).question.missingWords.isEmpty())
        }
    }
}
