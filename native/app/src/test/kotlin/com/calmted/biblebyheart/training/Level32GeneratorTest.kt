package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Collator

class Level32GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT, maxLevel = PassageLevel.THREE)

    // Twelve sentences of about three phrases each: far more phrases than one test asks.
    private val longText = (1..12).joinToString(" ") { "Sentence $it begins here, it goes on a little, and it ends now." }
    private val psalm = passage("p", Address(18, 78, 1), text = longText, maxLevel = PassageLevel.THREE)

    @Test
    fun aShortPassageIsAskedWholeEveryPhraseMissingInTheBanksAlphabeticalOrder() {
        val words = PassageText.words(LONG_TEXT)
        val phrases = Phrases.of(words)
        assertTrue(phrases.size <= Level32Generator.MOST_PHRASES)
        for (seed in seeds.take(20)) {
            val test = Level32Generator.create(input(listOf(john), seed = seed), john)
            assertEquals(TestLevel.L32, test.level)
            assertNull(test.question.sentences)
            val missing = test.question.missingWords
            assertEquals(phrases.map { it.first }.toSet(), missing.toSet())
            val texts = missing.map { first -> phrases.first { it.first == first }.joinToString(" ") { words[it] } }
            assertEquals(texts.sortedWith(Collator.getInstance()), texts)
        }
    }

    @Test
    fun aLongPassageAsksARunOfWholeSentencesOfAtMostTheMostPhrases() {
        val words = PassageText.words(longText)
        for (seed in seeds) {
            val test = Level32Generator.create(input(listOf(psalm), seed = seed), psalm)
            val range = requireNotNull(test.question.sentences)
            val asked = Phrases.wordsOf(longText, range)
            val phrases = Phrases.within(words, asked.first, asked.last + 1)
            assertTrue(phrases.size in 1..Level32Generator.MOST_PHRASES)
            assertEquals(phrases.map { it.first }.toSet(), test.question.missingWords.toSet())
        }
        // Three phrases a sentence: four sentences from where the run starts, fewer only at the end.
        for (seed in seeds) {
            val range = requireNotNull(Level32Generator.create(input(listOf(psalm), seed = seed), psalm).question.sentences)
            assertEquals(minOf(4, 12 - range.first), range.count())
        }
    }

    @Test
    fun theRunLeansTowardTheSentencesWithWrongWords() {
        // Word 97 stands in the eighth sentence: it was wrong many times.
        val wrong = (1..30).map { entry("p", it.toLong(), TestLevel.L30, errorCount = 1, wrongWords = listOf(WrongWord(97, "x"))) }
        val withErrors = seeds.count { seed ->
            val range = requireNotNull(Level32Generator.create(input(listOf(psalm), wrong, seed), psalm).question.sentences)
            97 in Phrases.wordsOf(longText, range)
        }
        val without = seeds.count { seed ->
            val range = requireNotNull(Level32Generator.create(input(listOf(psalm), seed = seed), psalm).question.sentences)
            97 in Phrases.wordsOf(longText, range)
        }
        assertTrue("$withErrors vs $without", withErrors > without * 2)
    }

    @Test
    fun aOneSentencePassageLongerThanTheMostIsStillAskedWhole() {
        val text = (1..20).joinToString(", ") { "and then $it more" } + "."
        val single = passage("s", Address(1, 1, 1), text = text, maxLevel = PassageLevel.THREE)
        val test = Level32Generator.create(input(listOf(single)), single)
        assertEquals(0..0, test.question.sentences)
        assertEquals(20, test.question.missingWords.size)
    }
}
