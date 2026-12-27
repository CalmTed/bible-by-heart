package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLevelsTest {
    private val freely = LevelRise(automatic = true, target = PassageLevel.FIVE)
    private val byHand = LevelRise(automatic = false, target = PassageLevel.FIVE)
    private val atTwo = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.TWO)
        .copy(levelReachedAt = mapOf(PassageLevel.TWO to 5L))

    @Test
    fun takingAnOfferedLevelTrainsAtItAndOffersItNoMore() {
        val offered = atTwo.copy(level = PassageLevel.ONE, levelUpAvailable = true)
        val taken = SessionLevels.take(offered)
        assertEquals(PassageLevel.TWO, taken.level)
        assertEquals(PassageLevel.TWO, taken.maxLevel)
        assertFalse(taken.levelUpAvailable)
        assertEquals(offered.levelReachedAt, taken.levelReachedAt)
    }

    @Test
    fun takingWhenNoLevelIsOfferedChangesNothing() {
        val below = atTwo.copy(level = PassageLevel.ONE)
        assertEquals(below, SessionLevels.take(below))
        val atTop = atTwo.copy(levelUpAvailable = true)
        assertEquals(atTop, SessionLevels.take(atTop))
    }

    @Test
    fun aFullPerfectRunEarnsTheNextLevelAndTakesItWhenLevelsRiseByThemselves() {
        val history = perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.L20)
        val after = SessionLevels.afterSession(atTwo, history, rise = freely)
        assertEquals(PassageLevel.THREE, after.maxLevel)
        assertEquals(PassageLevel.THREE, after.level)
        assertFalse(after.levelUpAvailable)
        assertEquals("at the time of the test that earned it", history.maxOf { it.createdAt }, after.levelReachedAt[PassageLevel.THREE])
    }

    @Test
    fun withoutAutoLevelUpTheLevelIsOfferedAndTheOldOneKept() {
        val history = perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.L20)
        val after = SessionLevels.afterSession(atTwo, history, rise = byHand)
        assertEquals(PassageLevel.THREE, after.maxLevel)
        assertEquals(PassageLevel.TWO, after.level)
        assertTrue(after.levelUpAvailable)
    }

    @Test
    fun aShortRunOrATestBelowTheTopLevelEarnsNothing() {
        val short = perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP - 1, TestLevel.L20)
        assertEquals(atTwo, SessionLevels.afterSession(atTwo, short, rise = freely))
        val lower = perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.L10)
        assertEquals(atTwo, SessionLevels.afterSession(atTwo, lower, rise = freely))
    }

    @Test
    fun theLastLevelEarnsNothingMore() {
        val top = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.FIVE)
        val history = perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP, TestLevel.L50)
        assertEquals(top, SessionLevels.afterSession(top, history, rise = freely))
    }

    @Test
    fun steppingBackLowersBothLevelsAndForgetsWhenTheHigherOnesWereReached() {
        val atFour = passage("john", Address(42, 3, 16), maxLevel = PassageLevel.FOUR)
            .copy(levelUpAvailable = true, levelReachedAt = mapOf(PassageLevel.TWO to 1L, PassageLevel.THREE to 2L, PassageLevel.FOUR to 3L))
        val back = SessionLevels.stepBack(atFour, PassageLevel.THREE)
        assertEquals(PassageLevel.THREE, back.level)
        assertEquals(PassageLevel.THREE, back.maxLevel)
        assertFalse(back.levelUpAvailable)
        assertEquals(mapOf(PassageLevel.TWO to 1L, PassageLevel.THREE to 2L), back.levelReachedAt)
    }

    @Test
    fun steppingBackFromALevelNotEarnedNeverRaisesThePassage() {
        val back = SessionLevels.stepBack(atTwo, PassageLevel.FOUR)
        assertEquals(PassageLevel.TWO, back.level)
        assertEquals(PassageLevel.TWO, back.maxLevel)
    }
}
