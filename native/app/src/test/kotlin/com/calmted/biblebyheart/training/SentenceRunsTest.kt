package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceRunsTest {
    private val four = PassageText.sentences(LONG_TEXT)

    private fun runs(sentences: List<String>, errorWords: List<ErrorWord> = emptyList(), minCount: Int = 1) =
        seeds.map { SentenceRuns.weighted(input(emptyList(), seed = it), sentences, errorWords, minCount) }

    @Test
    fun aOneSentencePassageGivesNoRun() {
        assertTrue(runs(four.take(1)).all { it == null })
    }

    @Test
    fun aTwoSentencePassageGivesOneSentenceEitherOne() {
        val starts = runs(four.take(2)).map { requireNotNull(it).also { run -> assertEquals(1, run.count()) }.first }
        assertEquals(setOf(0, 1), starts.toSet())
    }

    @Test
    fun withoutAMinimumThereMayBeNoRun() {
        assertTrue(runs(four, minCount = 0).any { it == null })
        assertTrue(runs(four, minCount = 1).none { it == null })
    }

    @Test
    fun aLongerPassageGivesOneOrTwoSentencesNeverTheLast() {
        val found = runs(four).map { requireNotNull(it) }
        assertEquals(setOf(1, 2), found.map { it.count() }.toSet())
        assertTrue(found.all { it.first >= 0 && it.last < four.size - 1 })
    }

    @Test
    fun aSentenceWithWrongWordsStartsTheRunMoreOften() {
        val wrongInSecond = listOf(ErrorWord(15, "x", 10))
        val starts = runs(four, wrongInSecond).map { requireNotNull(it).first }
        assertTrue(starts.count { it == 1 } > 2 * starts.count { it == 0 })
    }

    @Test
    fun theLastWordOfALaterSentenceIsNotCounted() {
        val lastWordOfSecond = SentenceRuns.wordsBefore(four, 2) - 1
        assertEquals(runs(four), runs(four, listOf(ErrorWord(lastWordOfSecond, "x", 10))))
    }

    @Test
    fun wordsBeforeASentenceAreTheIndexItStartsAt() {
        assertEquals(0, SentenceRuns.wordsBefore(four, 0))
        assertEquals(13, SentenceRuns.wordsBefore(four, 1))
        assertEquals(25, SentenceRuns.wordsBefore(four, 2))
    }
}
