package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Storage

/**
 * How far levels rise by themselves: up to [target] when [automatic], else not at all, each level
 * earned being offered instead. A level earned past the target waits: the passage stays where it
 * is, nothing offers the level, and the person can still pick it by hand, which is never undone.
 */
data class LevelRise(val automatic: Boolean, val target: PassageLevel) {
    /** Whether a passage that earned [level] moves to it by itself. */
    fun takes(level: PassageLevel): Boolean = automatic && level <= target

    /** Whether the level [passage] earned and did not take waits past the target. */
    private fun waits(passage: Passage): Boolean = automatic && passage.levelUpAvailable && passage.maxLevel > target

    /** [passage] as a screen shows it: a level that waits past the target is not offered. Never stored. */
    fun shown(passage: Passage): Passage = if (waits(passage)) passage.copy(levelUpAvailable = false) else passage

    /** [passage] at the level it earned and did not take, when it rises to it by itself; else the same passage. */
    fun raised(passage: Passage): Passage = if (takes(passage.maxLevel)) SessionLevels.take(passage) else passage

    companion object {
        fun of(settings: Settings) = LevelRise(settings.autoLevelUp, (settings.levelTarget ?: LevelTarget.UNCHOSEN).level)

        /** Raises every passage whose level waited and no longer does. Disk work: run it through [Storage]. */
        fun raiseWaiting(parts: Storage.Parts, rise: LevelRise) {
            for (passage in parts.passages.all()) {
                val raised = rise.raised(passage)
                if (raised != passage) parts.passages.save(raised)
            }
        }
    }
}
