package com.calmted.biblebyheart.address

import org.junit.Assert.assertEquals
import org.junit.Test

class AddressNextToTest {
    private val verses = Address(42, 3, 16, 3, 18)

    /** Asked from both sides: which of the two comes first does not matter. */
    private fun check(expected: Boolean, a: Address, b: Address, numbering: Numbering = Numbering.KJV) {
        assertEquals("$a, $b", expected, a.isNextTo(b, numbering))
        assertEquals("$b, $a", expected, b.isNextTo(a, numbering))
    }

    @Test
    fun theVerseRightAfterOrBeforeIsNext() {
        check(true, verses, Address(42, 3, 19))
        check(true, verses, Address(42, 3, 14, 3, 15))
    }

    @Test
    fun aGapASharedVerseTheSameVersesAndAnotherBookAreNotNext() {
        check(false, verses, Address(42, 3, 20))
        check(false, verses, Address(42, 3, 18, 3, 19))
        check(false, verses, verses)
        check(false, verses, Address(41, 3, 19))
    }

    @Test
    fun aChapterGoesOnInTheNextOne() {
        val lastOfThree = Address(42, 3, 36)
        check(true, lastOfThree, Address(42, 4, 1, 4, 3))
        check(false, lastOfThree, Address(42, 4, 2))
        check(false, Address(42, 3, 35), Address(42, 4, 1))
        check(true, Address(42, 3, 30, 4, 2), Address(42, 4, 3))
    }

    @Test
    fun theSpanReachesFromTheFirstVerseToTheLast() {
        assertEquals(Address(42, 3, 14, 3, 18), verses.spanWith(Address(42, 3, 14, 3, 15)))
        assertEquals(Address(42, 3, 16, 4, 1), verses.spanWith(Address(42, 4, 1)))
        assertEquals(Address(42, 3, 16, 3, 17), Address(42, 3, 16).spanWith(Address(42, 3, 17)))
    }

    @Test
    fun aChapterEndsWhereItsOwnTranslationEndsIt() {
        // Psalm 3 has 8 verses in the KJV and 9 where its title is a verse.
        check(true, Address(18, 3, 8), Address(18, 4, 1))
        check(false, Address(18, 3, 8), Address(18, 4, 1), Numbering.of("ukr-turk"))
        check(true, Address(18, 3, 9), Address(18, 4, 1), Numbering.of("ukr-turk"))
    }
}
