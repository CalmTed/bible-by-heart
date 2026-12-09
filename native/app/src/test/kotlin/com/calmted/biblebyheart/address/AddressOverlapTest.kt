package com.calmted.biblebyheart.address

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressOverlapTest {
    private val john = 42

    @Test
    fun aVerseInsideARangeSharesVerses() {
        assertTrue(Address(john, 3, 16).sharesVerseWith(Address(john, 3, 1, 3, 21)))
        assertTrue(Address(john, 3, 1, 3, 21).sharesVerseWith(Address(john, 3, 16)))
    }

    @Test
    fun rangesThatTouchOnlyAtOneVerseShareIt() {
        assertTrue(Address(john, 3, 1, 3, 5).sharesVerseWith(Address(john, 3, 5, 3, 9)))
    }

    @Test
    fun adjacentVersesAndOtherBooksDoNotShare() {
        assertFalse(Address(john, 3, 1, 3, 5).sharesVerseWith(Address(john, 3, 6, 3, 9)))
        assertFalse(Address(john, 3, 16).sharesVerseWith(Address(john, 3, 17)))
        assertFalse(Address(john, 3, 16).sharesVerseWith(Address(john - 1, 3, 16)))
    }

    @Test
    fun aRangeAcrossChaptersSharesTheVersesOfBothChapters() {
        val across = Address(john, 3, 36, 4, 2)
        assertTrue(across.sharesVerseWith(Address(john, 4, 1)))
        assertTrue(across.sharesVerseWith(Address(john, 3, 36)))
        assertFalse(across.sharesVerseWith(Address(john, 4, 3)))
        assertFalse(across.sharesVerseWith(Address(john, 3, 35)))
    }
}
