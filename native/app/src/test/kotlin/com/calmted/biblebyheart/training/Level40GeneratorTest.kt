package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Level40GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT, maxLevel = PassageLevel.FOUR)
    private val sentenceCount = PassageText.sentences(LONG_TEXT).size

    private fun run(length: Int) = perfectRun("j", length, TestLevel.L40)

    private fun questions(history: List<HistoryEntry> = emptyList()): List<TestQuestion> =
        seeds.map { Level40Generator.create(input(listOf(john), history, it), john).question }

    @Test
    fun asksAtLevelFourAboutThePassageWithNoWordsMissing() {
        for (seed in seeds) {
            val test = Level40Generator.create(input(listOf(john), seed = seed), john)
            assertEquals(TestLevel.L40, test.level)
            assertEquals("j", test.passageId)
            assertTrue(test.question.missingWords.isEmpty())
        }
    }

    @Test
    fun levelFiveAsksTheSameWayAtLevelFive() {
        for (seed in seeds) {
            val four = Level40Generator.create(input(listOf(john), seed = seed), john)
            val five = Level50Generator.create(input(listOf(john), seed = seed), john)
            assertEquals(TestLevel.L50, five.level)
            assertEquals(four.question, five.question)
        }
    }

    @Test
    fun aRunOfOneOrTwoSentencesOrTheWholePassageNeverReachingTheLastSentence() {
        val asked = questions(run(1)).map { it.sentences }
        assertTrue(null in asked)
        assertTrue(asked.any { it?.count() == 1 })
        assertTrue(asked.any { it?.count() == 2 })
        assertTrue(asked.filterNotNull().all { it.first >= 0 && it.last < sentenceCount - 1 })
    }

    @Test
    fun aPartMayBeAskedEvenBeforeAPerfectRun() {
        assertTrue(questions().any { it.sentences != null })
    }

    @Test
    fun theTestThatWouldCompleteTheRunToTheNextLevelAsksTheWholePassage() {
        val lastBefore = run(TestRules.PERFECT_RUN_TO_LEVEL_UP - 1)
        assertTrue(questions(lastBefore).all { it.sentences == null })
        assertTrue(questions(run(TestRules.PERFECT_RUN_TO_LEVEL_UP)).all { it.sentences == null })
        assertTrue(questions(run(TestRules.PERFECT_RUN_TO_LEVEL_UP - 2)).any { it.sentences != null })
    }

    @Test
    fun aPerfectRunAtALowerLevelDoesNotCount() {
        val lowerRun = perfectRun("j", TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.L30)
        assertTrue(questions(lowerRun).any { it.sentences != null })
    }

    @Test
    fun aSentenceWithWrongWordsIsAskedMoreOften() {
        val wrong = listOf(entry("j", 100, TestLevel.L40, errorCount = 1, wrongWords = List(10) { WrongWord(15, "x") }))
        val withErrors = questions(wrong).count { it.sentences?.first == 1 }
        val without = questions().count { it.sentences?.first == 1 }
        assertTrue("$withErrors vs $without", withErrors > 2 * without)
    }

    @Test
    fun aLongPassageStartsFromTheAddressOrTheFirstWordsByChance() {
        val shown = questions().map { it.showsAddress }
        assertTrue(true in shown)
        assertTrue(false in shown)
    }

    @Test
    fun aPassageOfAFewWordsAlwaysStartsFromTheAddress() {
        val short = passage("s", Address(42, 11, 35), text = "Jesus wept. Amen amen.", maxLevel = PassageLevel.FOUR)
        assertEquals(PassageText.FIRST_FEW_WORDS, PassageText.words(short.text).size)
        for (seed in seeds) {
            assertEquals(true, Level40Generator.create(input(listOf(short), seed = seed), short).question.showsAddress)
        }
    }

    @Test
    fun aOneSentencePassageIsAskedWhole() {
        val one = passage("o", Address(42, 11, 35), text = "For God so loved the world.", maxLevel = PassageLevel.FOUR)
        for (seed in seeds) {
            assertNull(Level40Generator.create(input(listOf(one), seed = seed), one).question.sentences)
        }
    }

    @Test
    fun anEmptyTextIsAskedWholeFromTheAddress() {
        val empty = passage("e", Address(42, 11, 35), text = "", maxLevel = PassageLevel.FOUR)
        for (seed in seeds) {
            val question = Level40Generator.create(input(listOf(empty), seed = seed), empty).question
            assertNull(question.sentences)
            assertEquals(true, question.showsAddress)
        }
    }
}
