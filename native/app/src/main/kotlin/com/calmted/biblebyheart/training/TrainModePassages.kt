package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TrainMode

/** Which passages a train mode takes into a session, and how many. */
object TrainModePassages {
    /** A session never takes more passages than this when its mode sets no length. */
    const val MOST = 100

    /**
     * Whether [mode] takes [passage]: in the mode's translation (any, when it names none), with
     * every tag it includes and none it leaves out, and, when it tests at a set level, earned up
     * to that level. In [developerMode] every passage can be tested at any level.
     */
    fun takes(mode: TrainMode, passage: Passage, developerMode: Boolean): Boolean =
        (mode.translationId == null || passage.translationId == mode.translationId) &&
            passage.tagIds.containsAll(mode.includeTagIds) &&
            mode.excludeTagIds.none { it in passage.tagIds } &&
            (mode.testAsLevel == null || developerMode || passage.maxLevel >= mode.testAsLevel)

    /**
     * How many of [passages] a session of [mode] takes: those it [takes], at most its session
     * length, or at most [MOST] and never more than there are passages when it sets none.
     * A disabled mode takes none.
     */
    fun count(mode: TrainMode, passages: List<Passage>, developerMode: Boolean): Int {
        if (!mode.enabled) return 0
        val taken = passages.count { takes(mode, it, developerMode) }
        return minOf(taken, mode.sessionLength ?: minOf(passages.size, MOST))
    }
}
