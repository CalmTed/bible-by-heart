package com.calmted.biblebyheart.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GapsTest {
    // "and" twice, a lone dash, and the bank in alphabetical order.
    private val gaps = Gaps(listOf("Love", "and", "peace", "-", "and", "joy."), missing = listOf(1, 4, 3, 5))

    @Test
    fun isFilledInTheOrderOfThePassage() {
        assertEquals(listOf(1, 3, 4, 5), gaps.order)
    }

    @Test
    fun aGapTakesItsWordOrTheSameWordStandingElsewhere() {
        assertTrue(gaps.fits(0, 1))
        assertTrue(gaps.fits(0, 4))
        assertFalse(gaps.fits(0, 5))
        assertFalse(gaps.fits(4, 5))
    }

    @Test
    fun aWordWithNoLettersFitsOnlyItsOwnGap() {
        assertTrue(gaps.fits(1, 3))
        assertFalse(gaps.fits(1, 1))
    }

    @Test
    fun theBankLosesTheWordsUsed() {
        assertEquals(listOf(1, 3, 5), gaps.bank(listOf(4)))
    }

    // Phrases from word 2 to the end of the asked part at word 8; words 0, 1 and 8 are not asked.
    private val words = listOf("So", "then:", "and", "he", "said,", "and", "he", "said.", "Amen.")
    private val phrases = Gaps.ofPhrases(words, firsts = listOf(5, 2), end = 8)

    @Test
    fun aPhraseReachesToTheNextPhraseOrTheEndOfTheAskedPart() {
        assertEquals(listOf(2, 5), phrases.order)
        assertEquals(2..4, phrases.span(2))
        assertEquals(5..7, phrases.span(5))
        assertEquals("and he said,", phrases.text(2))
        assertEquals("and he said.", phrases.text(5))
    }

    @Test
    fun everyWordOfAPhraseStandsInItsGap() {
        assertEquals(listOf(null, null, 0, 0, 0, 1, 1, 1, null), words.indices.map(phrases::gapOf))
        assertEquals(listOf(0, 1, 2, 3, null), listOf(1, 3, 4, 5, 0).map(gaps::gapOf))
    }

    @Test
    fun aGapTakesItsPhraseOrOneThatReadsTheSame() {
        assertTrue(phrases.fits(0, 2))
        assertTrue(phrases.fits(0, 5))
        assertTrue(phrases.fits(1, 2))
        assertFalse(Gaps.ofPhrases(words, listOf(2, 4), end = 8).fits(0, 4))
    }
}
