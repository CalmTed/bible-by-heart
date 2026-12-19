package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelSheetTest {
    private fun asked(reached: PassageLevel) = AskedTest(
        PlannedTest("john", TestLevel.L10, TestQuestion()), "text", listOf("A"), 0,
        LevelStanding(GeneratorFixtures.passage("john", Address(42, 3, 16), maxLevel = reached), perfectRun = 0),
        WholeText.of("text", null),
    )

    @Test
    fun onlyLevelsEarnedAndAskedCanBePicked() {
        assertEquals(PassageLevel.ONE, LevelSheet.pickable(asked(PassageLevel.ONE), developerMode = false))
        assertEquals(PassageLevel.TWO, LevelSheet.pickable(asked(PassageLevel.TWO), developerMode = false))
        assertEquals(TrainingPlan.HIGHEST_ASKED, LevelSheet.pickable(asked(PassageLevel.FIVE), developerMode = false))
    }

    @Test
    fun developerModePicksEveryLevelASessionAsksAt() {
        assertEquals(TrainingPlan.HIGHEST_ASKED, LevelSheet.pickable(asked(PassageLevel.ONE), developerMode = true))
    }
}
