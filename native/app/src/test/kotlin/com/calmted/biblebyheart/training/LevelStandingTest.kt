package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LevelStandingTest {
    private fun standing(maxLevel: PassageLevel, perfectRun: Int = 0, levelUpAvailable: Boolean = false) =
        LevelStanding(passage("j", Address(42, 3, 16), maxLevel = maxLevel).copy(levelUpAvailable = levelUpAvailable), perfectRun)

    @Test
    fun countsThePerfectTestsLeftAtTheHighestLevel() {
        assertEquals(TestRules.PERFECT_RUN_TO_LEVEL_UP, standing(PassageLevel.ONE).runsLeft(PassageLevel.ONE))
        assertEquals(TestRules.PERFECT_RUN_TO_LEVEL_UP - 3, standing(PassageLevel.TWO, perfectRun = 3).runsLeft(PassageLevel.TWO))
    }

    @Test
    fun alwaysLeavesAtLeastOneTestWhileTheLevelIsNotRaised() {
        assertEquals(1, standing(PassageLevel.ONE, perfectRun = TestRules.PERFECT_RUN_TO_LEVEL_UP + 2).runsLeft(PassageLevel.ONE))
    }

    @Test
    fun countsNothingBelowTheHighestLevelOrAtTheLast() {
        assertNull(standing(PassageLevel.THREE).runsLeft(PassageLevel.TWO))
        assertNull(standing(PassageLevel.FIVE).runsLeft(PassageLevel.FIVE))
    }

    @Test
    fun offersTheEarnedLevelOnlyBelowItAndOnlyWhileNotTaken() {
        assertEquals(PassageLevel.THREE, standing(PassageLevel.THREE, levelUpAvailable = true).ready(PassageLevel.TWO))
        assertNull(standing(PassageLevel.THREE, levelUpAvailable = true).ready(PassageLevel.THREE))
        assertNull(standing(PassageLevel.THREE).ready(PassageLevel.TWO))
    }

    @Test
    fun readsThePerfectRunFromTheHistory() {
        val john = passage("j", Address(42, 3, 16))
        val history = listOf(GeneratorFixtures.entry("j", 1), GeneratorFixtures.entry("j", 2, errorCount = 1), GeneratorFixtures.entry("j", 3))
        assertEquals(LevelStanding(john, perfectRun = 1), LevelStanding.of(john, history))
    }
}
