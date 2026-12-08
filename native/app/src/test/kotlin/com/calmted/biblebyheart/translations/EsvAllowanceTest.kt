package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.translations.EsvAllowance.Plan
import org.junit.Assert.assertEquals
import org.junit.Test

class EsvAllowanceTest {
    private val matthew1to13 = Address(39, 1, 1, 13, 58)
    private val john3 = Address(42, 3, 1, 3, 36)
    private val luke2to11 = Address(41, 2, 1, 2, 11)

    /** 453 + 36 + 11: exactly the 500 verses the device may keep. */
    private val full = listOf(matthew1to13, john3, luke2to11)

    @Test
    fun theFullListHoldsExactlyTheLimit() {
        assertEquals(EsvAllowance.MAX_VERSES, full.sumOf { it.verseCount(Numbering.KJV) })
    }

    @Test
    fun textWithinTheLimitIsKept() {
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(emptyList(), emptyList(), Address(42, 3, 16)))
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(listOf(matthew1to13, john3), emptyList(), luke2to11))
    }

    @Test
    fun typedVersesCountTowardTheLimitLikeFetchedText() {
        // Matthew 1:1-13 and John 3 are 489 verses: a typed verse of Luke 2:1-11 is the last 11 that fit.
        val typedAndFetched = listOf(matthew1to13, john3)
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(typedAndFetched, emptyList(), luke2to11))
        assertEquals(Plan.Skip, EsvAllowance.plan(typedAndFetched + luke2to11, emptyList(), Address(41, 2, 1, 2, 12)))
    }

    @Test
    fun textPastFiveHundredVersesIsNotKept() {
        assertEquals(Plan.Skip, EsvAllowance.plan(listOf(matthew1to13, john3), emptyList(), Address(41, 2, 1, 2, 12)))
        assertEquals(Plan.Skip, EsvAllowance.plan(full, emptyList(), Address(44, 8, 28)))
    }

    @Test
    fun aVerseSharedByTwoKeptAddressesCountsOnce() {
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(full, emptyList(), Address(42, 3, 16, 3, 17)))
    }

    @Test
    fun fetchingAKeptAddressAgainReplacesItsText() {
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(full, emptyList(), luke2to11))
    }

    @Test
    fun textPastHalfOfItsBookIsNotKept() {
        // Jude has 25 verses: twelve may be kept
        assertEquals(Plan.Keep(emptyList()), EsvAllowance.plan(emptyList(), emptyList(), Address(64, 1, 1, 1, 12)))
        assertEquals(Plan.Skip, EsvAllowance.plan(emptyList(), emptyList(), Address(64, 1, 1, 1, 13)))
        assertEquals(Plan.Skip, EsvAllowance.plan(listOf(Address(64, 1, 1, 1, 6)), emptyList(), Address(64, 1, 7, 1, 13)))
    }

    @Test
    fun aPassageLargerThanTheLimitIsNeverKept() {
        assertEquals(Plan.Skip, EsvAllowance.plan(emptyList(), emptyList(), Address(39, 1, 1, 28, 20)))
    }

    @Test
    fun roomIsMadeByDroppingOnlyAsManyDroppableAddressesAsNeeded() {
        assertEquals(
            Plan.Keep(listOf(luke2to11)),
            EsvAllowance.plan(full, listOf(luke2to11, john3), Address(44, 8, 28)),
        )
    }

    @Test
    fun anEarlierDropMadeNeedlessByALaterOneIsKept() {
        assertEquals(
            Plan.Keep(listOf(john3)),
            EsvAllowance.plan(full, listOf(luke2to11, john3), Address(44, 8, 1, 8, 30)),
        )
    }

    @Test
    fun anAddressWhoseDroppingDoesNotHelpStays() {
        val jude1to12 = Address(64, 1, 1, 1, 12)
        assertEquals(
            Plan.Keep(listOf(jude1to12)),
            EsvAllowance.plan(listOf(john3, jude1to12), listOf(john3, jude1to12), Address(64, 1, 13)),
        )
    }

    @Test
    fun nothingIsDroppedWhenDroppingCannotMakeEnoughRoom() {
        assertEquals(Plan.Skip, EsvAllowance.plan(full, listOf(luke2to11), Address(44, 8, 1, 8, 39)))
    }

    @Test
    fun anAddressThatIsNotKeptIsNeverDropped() {
        assertEquals(Plan.Skip, EsvAllowance.plan(full, listOf(Address(44, 8, 28)), Address(44, 8, 29)))
    }
}
