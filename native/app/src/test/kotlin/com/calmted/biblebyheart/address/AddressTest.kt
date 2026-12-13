package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressTest {
    private fun refused(make: () -> Address): Boolean = runCatching(make).exceptionOrNull() is IllegalArgumentException

    @Test
    fun anAddressComesBackFromItsNumbersAndNumbersThatMakeNoneGiveNull() {
        listOf(Address(42, 3, 16), Address(42, 3, 16, 4, 2)).forEach { assertEquals(it, Address.ofNumbers(it.numbers())) }
        assertEquals(null, Address.ofNumbers(intArrayOf(42, 3, 16, -1)))
        assertEquals(null, Address.ofNumbers(intArrayOf(42, 3, 16, 3, -1)))
        assertEquals(null, Address.ofNumbers(intArrayOf(70, 3, 16, -1, -1)))
        assertEquals(null, Address.ofNumbers(null))
    }

    @Test
    fun singleVersesAndRangesAreAccepted() {
        assertEquals(null, Address(42, 3, 16).endVerse)
        assertEquals(17, Address(42, 3, 16, 3, 17).endVerse)
        assertEquals(1, Address(18, 22, 31, 23, 1).endVerse)
        assertEquals(65, Address(65, 1, 1).book)
    }

    @Test
    fun aBookOutsideTheSixtySixIsRefused() {
        assertTrue(refused { Address(-1, 1, 1) })
        assertTrue(refused { Address(66, 1, 1) })
    }

    @Test
    fun chaptersAndVersesCountFromOne() {
        assertTrue(refused { Address(0, 0, 1) })
        assertTrue(refused { Address(0, 1, 0) })
    }

    @Test
    fun anEndHasBothAChapterAndAVerse() {
        assertTrue(refused { Address(0, 1, 1, endChapter = 1) })
        assertTrue(refused { Address(0, 1, 1, endVerse = 3) })
    }

    @Test
    fun addressesNamingTheSameVersesAreEqual() {
        assertEquals(Address(42, 3, 16), Address(42, 3, 16))
        assertEquals(Address(42, 3, 16, 4, 2), Address(42, 3, 16, 4, 2))
        assertNotEquals(Address(42, 3, 16), Address(42, 3, 16, 3, 17))
        assertNotEquals(Address(42, 3, 16, 3, 18), Address(42, 3, 16, 3, 17))
        assertNotEquals(Address(41, 3, 16), Address(42, 3, 16))
    }

    @Test
    fun distanceWeighsBooksOverChaptersOverVerses() {
        assertEquals(0, Address(42, 3, 16).distanceTo(Address(42, 3, 16, 3, 18)))
        assertEquals(2, Address(42, 3, 16).distanceTo(Address(42, 3, 14)))
        assertEquals(12, Address(42, 3, 16).distanceTo(Address(42, 4, 18)))
        assertEquals(113, Address(42, 4, 18).distanceTo(Address(43, 3, 15)))
        assertEquals(Address(1, 2, 3).distanceTo(Address(4, 5, 6)), Address(4, 5, 6).distanceTo(Address(1, 2, 3)))
    }

    @Test
    fun addressesSortInBibleOrder() {
        val sorted = listOf(
            Address(0, 1, 1),
            Address(0, 1, 1, 1, 5),
            Address(0, 1, 2),
            Address(0, 2, 1),
            Address(18, 9, 1),
            Address(18, 150, 6),
            Address(19, 1, 1),
            Address(65, 22, 21),
        )
        assertEquals(sorted, sorted.reversed().sorted())
        assertEquals(sorted, sorted.shuffled(java.util.Random(7)).sorted())
    }

    @Test
    fun aSingleVerseCountsOne() {
        assertEquals(1, Address(42, 3, 16).verseCount(Numbering.KJV))
    }

    @Test
    fun aRangeInOneChapterCountsItsVerses() {
        assertEquals(5, Address(0, 1, 1, 1, 5).verseCount(Numbering.KJV))
        assertEquals(2, Address(42, 3, 16, 3, 17).verseCount(Numbering.KJV))
    }

    @Test
    fun aRangeAcrossChaptersCountsToTheEndOfEachChapter() {
        // John 3 has 36 verses: 35, 36, then 4:1, 4:2
        assertEquals(4, Address(42, 3, 35, 4, 2).verseCount(Numbering.KJV))
        // Psalm 118 has 29 verses and Psalm 119 all 176
        assertEquals(29 + 176 + 1, Address(18, 118, 1, 120, 1).verseCount(Numbering.KJV))
    }

    @Test
    fun aRangeAcrossChaptersIsCountedInItsTranslationsNumbering() {
        // Daniel 3 runs to 30 verses in the KJV and to 100 in the Синодальний
        assertEquals(31, Address(26, 3, 1, 4, 1).verseCount(Numbering.KJV))
        assertEquals(101, Address(26, 3, 1, 4, 1).verseCount(Numbering.of("rus-syn")))
    }

    @Test
    fun aRangeListsEveryVerseItSpansAcrossChapters() {
        assertEquals(listOf(3 to 16), Address(42, 3, 16).verses(Numbering.KJV))
        assertEquals(listOf(3 to 35, 3 to 36, 4 to 1, 4 to 2), Address(42, 3, 35, 4, 2).verses(Numbering.KJV))
        assertEquals(31, Address(26, 3, 1, 4, 1).verses(Numbering.KJV).size)
        assertEquals(101, Address(26, 3, 1, 4, 1).verses(Numbering.of("rus-syn")).size)
    }

    @Test
    fun aRangeEndsAfterItStarts() {
        assertTrue(refused { Address(0, 1, 5, 1, 5) })
        assertTrue(refused { Address(0, 1, 5, 1, 4) })
        assertTrue(refused { Address(0, 2, 1, 1, 9) })
    }

    @Test
    fun aSingleVerseFormatsAsBookChapterAndVerse() {
        assertEquals("John 3:16", Address(42, 3, 16).format(BookNameLanguage.ENGLISH))
        assertEquals("Івана 3:16", Address(42, 3, 16).format(BookNameLanguage.UKRAINIAN))
        assertEquals("Иоанна 3:16", Address(42, 3, 16).format(BookNameLanguage.RUSSIAN))
    }

    @Test
    fun aRangeWithinOneChapterNamesOnlyTheLastVerse() {
        assertEquals("Psalm 23:1-6", Address(18, 23, 1, 23, 6).format(BookNameLanguage.ENGLISH))
    }

    @Test
    fun aRangeAcrossChaptersNamesTheLastChapterAndVerse() {
        assertEquals("Psalm 22:31-23:1", Address(18, 22, 31, 23, 1).format(BookNameLanguage.ENGLISH))
        assertEquals("3 Царств 8:1-9:3", Address(10, 8, 1, 9, 3).format(BookNameLanguage.RUSSIAN))
    }
}
