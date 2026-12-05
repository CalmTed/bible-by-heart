package com.calmted.biblebyheart.address

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressTest {
    private fun refused(make: () -> Address): Boolean = runCatching(make).exceptionOrNull() is IllegalArgumentException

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
    fun aRangeEndsAfterItStarts() {
        assertTrue(refused { Address(0, 1, 5, 1, 5) })
        assertTrue(refused { Address(0, 1, 5, 1, 4) })
        assertTrue(refused { Address(0, 2, 1, 1, 9) })
    }
}
