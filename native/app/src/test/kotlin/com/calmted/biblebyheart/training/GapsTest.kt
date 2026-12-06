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
}
