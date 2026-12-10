package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.PassageLevel

/** Which levels a passage can be tested at: those it has earned, or every level a session asks at in developer mode, in every build. */
object OpenLevels {
    /** The highest level a passage that earned [earned] can be tested at. */
    fun highest(earned: PassageLevel, developerMode: Boolean): PassageLevel =
        if (developerMode) TrainingPlan.HIGHEST_ASKED else minOf(earned, TrainingPlan.HIGHEST_ASKED)
}
