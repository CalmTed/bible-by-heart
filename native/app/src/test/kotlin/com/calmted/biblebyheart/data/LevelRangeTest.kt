package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.data.PassageLevel.FIVE
import com.calmted.biblebyheart.data.PassageLevel.FOUR
import com.calmted.biblebyheart.data.PassageLevel.ONE
import com.calmted.biblebyheart.data.PassageLevel.THREE
import com.calmted.biblebyheart.data.PassageLevel.TWO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelRangeTest {
    @Test
    fun aRangeHoldsBothEndsAndWhatLiesBetween() {
        val range = LevelRange(TWO, FOUR)
        assertEquals(listOf(TWO, THREE, FOUR), PassageLevel.entries.filter { it in range })
        assertTrue(PassageLevel.entries.all { it in LevelRange() })
        assertFalse(ONE in LevelRange(TWO, TWO))
    }

    @Test
    fun aRangeNeverRunsBackwards() {
        assertThrows(IllegalArgumentException::class.java) { LevelRange(THREE, TWO) }
    }

    @Test
    fun aTapOutsideStretchesTheNearerEnd() {
        assertEquals(LevelRange(ONE, FOUR), LevelRange(THREE, FOUR).tapped(ONE))
        assertEquals(LevelRange(TWO, FIVE), LevelRange(TWO, THREE).tapped(FIVE))
    }

    @Test
    fun aTapInsidePullsTheNearerEndInTheUpperOneOnATie() {
        assertEquals(LevelRange(TWO, FIVE), LevelRange().tapped(TWO))
        assertEquals(LevelRange(ONE, FOUR), LevelRange().tapped(FOUR))
        assertEquals(LevelRange(ONE, THREE), LevelRange().tapped(THREE))
        assertEquals(LevelRange(TWO, THREE), LevelRange(TWO, FOUR).tapped(THREE))
    }

    @Test
    fun aTapOnAnEndLeavesTheRangeAsItIs() {
        assertEquals(LevelRange(TWO, THREE), LevelRange(TWO, THREE).tapped(TWO))
        assertEquals(LevelRange(TWO, THREE), LevelRange(TWO, THREE).tapped(THREE))
        assertEquals(LevelRange(FOUR, FOUR), LevelRange(FOUR, FOUR).tapped(FOUR))
    }

    @Test
    fun hiddenLevelsBecomeTheRangeAroundTheShownOnes() {
        assertEquals(LevelRange(), LevelRange.around(emptySet()))
        assertEquals(LevelRange(TWO, FIVE), LevelRange.around(setOf(ONE)))
        assertEquals(LevelRange(ONE, FIVE), LevelRange.around(setOf(THREE)))
        assertEquals(LevelRange(TWO, FOUR), LevelRange.around(setOf(ONE, FIVE)))
        assertEquals(LevelRange(), LevelRange.around(PassageLevel.entries.toSet()))
    }
}
