package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.PassageLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenLevelsTest {
    @Test
    fun withoutDeveloperModeOnlyTheEarnedLevelsAreOpen() {
        PassageLevel.entries.forEach { earned ->
            assertEquals(minOf(earned, TrainingPlan.HIGHEST_ASKED), OpenLevels.highest(earned, developerMode = false))
        }
    }

    @Test
    fun developerModeOpensEveryLevelASessionAsksAtWhateverWasEarned() {
        PassageLevel.entries.forEach { earned ->
            assertEquals(TrainingPlan.HIGHEST_ASKED, OpenLevels.highest(earned, developerMode = true))
        }
    }
}
