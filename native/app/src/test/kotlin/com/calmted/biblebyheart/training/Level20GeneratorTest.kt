package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Level20GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT)

    @Test
    fun asksTheAddressOfTheWholePassageBeforeAPerfectRun() {
        for (seed in seeds) {
            val test = Level20Generator.create(input(listOf(john), seed = seed), john)
            assertEquals(TestLevel.L20, test.level)
            assertEquals("j", test.passageId)
            assertNull(test.question.sentences)
            assertTrue(test.question.addressOptions.isEmpty())
            assertTrue(test.question.passageOptionIds.isEmpty())
        }
    }

    @Test
    fun afterAPerfectRunSometimesAsksAPartAndSometimesTheWhole() {
        val ranges = seeds.map { seed ->
            Level20Generator.create(input(listOf(john), perfectRun("j"), seed), john).question.sentences
        }
        assertTrue(ranges.any { it == null })
        assertTrue(ranges.any { it != null })
    }

    @Test
    fun aPartIsARunOfSentencesInsideThePassageLongEnoughAndNeverAllOfThem() {
        val count = PassageText.sentences(LONG_TEXT).size
        for (seed in seeds) {
            val range = Level20Generator.create(input(listOf(john), perfectRun("j"), seed), john).question.sentences
                ?: continue
            assertTrue(range.first >= 0)
            assertTrue(range.last < count)
            assertTrue(!range.isEmpty())
            assertTrue(range.first > 0 || range.last < count - 1)
            assertTrue(PassageText.rangeText(LONG_TEXT, range).length >= TestRules.MIN_SENTENCE_LENGTH)
        }
    }

    @Test
    fun aPartMayStartAtTheFirstSentenceOrAtALaterOne() {
        val starts = seeds.mapNotNull { seed ->
            Level20Generator.create(input(listOf(john), perfectRun("j"), seed), john).question.sentences?.first
        }.toSet()
        assertTrue(0 in starts)
        assertTrue(starts.any { it > 0 })
    }

    @Test
    fun aOneSentencePassageIsAlwaysAskedWhole() {
        val short = passage("s", Address(42, 11, 35), text = "And Jesus wept over the city that day.")
        for (seed in seeds) {
            assertNull(Level20Generator.create(input(listOf(short), perfectRun("s"), seed), short).question.sentences)
        }
    }

    @Test
    fun partsTooShortToAskLeaveThePassageWhole() {
        val choppy = passage("c", Address(42, 11, 35), text = "Jesus wept. He did. Amen.")
        for (seed in seeds) {
            assertNull(Level20Generator.create(input(listOf(choppy), perfectRun("c"), seed), choppy).question.sentences)
        }
    }

    @Test
    fun anEmptyTextIsAskedWhole() {
        val empty = passage("e", Address(42, 11, 35), text = "")
        for (seed in seeds) {
            assertNull(Level20Generator.create(input(listOf(empty), perfectRun("e"), seed), empty).question.sentences)
        }
    }
}
