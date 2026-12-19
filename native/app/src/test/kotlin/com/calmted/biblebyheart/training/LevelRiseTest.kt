package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.passages.SavedPassageEdit
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LevelRiseTest {
    private val unchosen = LevelRise.of(Settings())
    private val words = LevelRise.of(Settings(levelTarget = LevelTarget.WORDS))

    private fun at(level: PassageLevel) = GeneratorFixtures.passage("john", Address(42, 3, 16), maxLevel = level)

    private fun after(passage: Passage, test: TestLevel, rise: LevelRise) =
        SessionLevels.afterSession(passage, perfectRun("john", TestRules.PERFECT_RUN_TO_LEVEL_UP, test), rise, now = 9L)

    @Test
    fun untilChosenLevelsRiseToTheSecondAndStayThere() {
        assertEquals(PassageLevel.TWO, after(at(PassageLevel.ONE), TestLevel.L10, unchosen).level)
        assertEquals(PassageLevel.TWO, after(at(PassageLevel.TWO), TestLevel.L20, unchosen).level)
    }

    @Test
    fun aLevelEarnedPastTheTargetIsNotOfferedButCanBePickedByHand() {
        val held = after(at(PassageLevel.TWO), TestLevel.L20, unchosen)
        val shown = unchosen.shown(held)
        assertNull(SavedPassageEdit.ready(shown, shown.level))
        assertEquals(PassageLevel.THREE, SavedPassageEdit.leveled(held, PassageLevel.THREE).level)
    }

    @Test
    fun aPassageRaisedByHandPastTheTargetStaysThere() {
        val raised = SavedPassageEdit.leveled(after(at(PassageLevel.TWO), TestLevel.L20, unchosen), PassageLevel.THREE)
        val next = after(raised, TestLevel.L30, unchosen)
        assertEquals(PassageLevel.THREE, next.level)
        assertEquals(PassageLevel.THREE, unchosen.raised(next).level)
    }

    @Test
    fun aHigherTargetRaisesWhatWaitedAndNothingElse() {
        val held = after(at(PassageLevel.TWO), TestLevel.L20, unchosen)
        assertEquals(PassageLevel.THREE, words.raised(held).level)
        val lowered = at(PassageLevel.THREE).copy(level = PassageLevel.ONE)
        assertEquals("picked lower by hand", lowered, words.raised(lowered))
    }

    @Test
    fun withLevelsNotRisingByThemselvesEachOneIsOffered() {
        val byHand = LevelRise.of(Settings(autoLevelUp = false))
        val offered = after(at(PassageLevel.FOUR), TestLevel.L40, byHand)
        assertEquals(PassageLevel.FOUR, offered.level)
        assertEquals(PassageLevel.FIVE, SavedPassageEdit.ready(byHand.shown(offered), offered.level))
    }
}
