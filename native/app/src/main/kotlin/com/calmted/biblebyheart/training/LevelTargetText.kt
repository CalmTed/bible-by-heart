package com.calmted.biblebyheart.training

import android.content.res.Resources
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.LevelTarget

/** How a target levels rise to by themselves is said. */
object LevelTargetText {
    /** [target] as a choice: what it asks and its level, "Word by word · up to level 4". */
    fun choice(resources: Resources, target: LevelTarget): String =
        resources.getString(R.string.level_target_choice, resources.getString(name(target)), target.level.number)

    private fun name(target: LevelTarget): Int = when (target) {
        LevelTarget.ADDRESS -> R.string.level_target_address
        LevelTarget.WORDS -> R.string.level_target_words
        LevelTarget.WHOLE -> R.string.level_target_whole
    }
}
