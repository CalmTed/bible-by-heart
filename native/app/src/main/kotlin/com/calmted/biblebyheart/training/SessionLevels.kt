package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel

/** How training moves a passage's levels: down when the person steps back, up when a run earns it. */
object SessionLevels {
    /**
     * [passage] stepped back to [level], or to its highest level earned when that is lower: asked
     * there from now on, and the levels above it to be earned again.
     */
    fun stepBack(passage: Passage, level: PassageLevel): Passage {
        val back = minOf(level, passage.maxLevel)
        return passage.copy(
            level = back,
            maxLevel = back,
            levelUpAvailable = false,
            levelReachedAt = passage.levelReachedAt.filterKeys { it <= back },
        )
    }

    /** [passage] trained at the level it has earned and not yet taken; the same passage when none is offered. */
    fun take(passage: Passage): Passage {
        if (!passage.levelUpAvailable || passage.level >= passage.maxLevel) return passage
        return passage.copy(level = passage.maxLevel, levelUpAvailable = false)
    }

    /**
     * [passage] after a session, with [history] holding its tests: the next level earned, at the time
     * of its latest test, once its perfect run reaches [TestRules.PERFECT_RUN_TO_LEVEL_UP], and taken at once when
     * [rise] takes it, else left for the person to take. The same passage when nothing is earned.
     */
    fun afterSession(passage: Passage, history: List<HistoryEntry>, rise: LevelRise): Passage {
        val top = passage.maxLevel
        if (top == PassageLevel.entries.last() || PerfectRun.of(history, passage) < TestRules.PERFECT_RUN_TO_LEVEL_UP) return passage
        val earned = PassageLevel.entries[top.ordinal + 1]
        val taken = rise.takes(earned)
        val earnedAt = history.filter { it.passageId == passage.id }.maxOf { it.createdAt }
        return passage.copy(
            maxLevel = earned,
            level = if (taken) earned else passage.level,
            levelUpAvailable = !taken,
            levelReachedAt = passage.levelReachedAt + (earned to earnedAt),
        )
    }
}
