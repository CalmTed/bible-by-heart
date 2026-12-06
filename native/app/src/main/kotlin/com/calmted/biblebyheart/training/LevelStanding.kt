package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.passages.SavedPassageEdit

/**
 * Where a [passage] stands in its levels as the session starts: the levels it has earned, and its
 * [perfectRun], the latest tests in a row passed with no error at its highest level.
 */
data class LevelStanding(val passage: Passage, val perfectRun: Int) {
    /** The highest level the history has earned. */
    val reached: PassageLevel
        get() = passage.maxLevel

    /** The level earned and not yet taken, while a test is asked at [chosen] below it; null when there is none. */
    fun ready(chosen: PassageLevel): PassageLevel? = SavedPassageEdit.ready(passage, chosen)

    /**
     * How many more perfect tests in a row at [chosen] earn the next level; null when [chosen] is
     * not the highest level earned, or that is the last level.
     */
    fun runsLeft(chosen: PassageLevel): Int? {
        if (chosen != reached || reached == PassageLevel.entries.last()) return null
        return (TestRules.PERFECT_RUN_TO_LEVEL_UP - perfectRun).coerceAtLeast(1)
    }

    companion object {
        /** The standing of [passage] as [history] has it. */
        fun of(passage: Passage, history: List<HistoryEntry>) = LevelStanding(passage, PerfectRun.of(history, passage))
    }
}
