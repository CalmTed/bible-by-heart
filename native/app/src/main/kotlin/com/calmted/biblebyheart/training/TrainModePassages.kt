package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.TrainMode
import kotlin.random.Random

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

    /**
     * The passages of [passages] a session of [mode] trains, as many as it [count]s, in an order
     * left to chance: the first ones in the mode's order. Oldest trained puts the passages [due]
     * first, then the ones trained longest ago, by [lastTrainedAt] at [now]; never trained counts
     * as longest ago.
     */
    fun pick(
        mode: TrainMode,
        passages: List<Passage>,
        lastTrainedAt: Map<String, Long>,
        now: Long,
        developerMode: Boolean,
        random: Random,
    ): List<Passage> {
        val taken = passages.filter { takes(mode, it, developerMode) }
        val ordered = when (mode.order) {
            PassageOrder.ADDRESS -> taken.sortedBy { it.address }
            PassageOrder.RECENTLY_CREATED -> taken.sortedByDescending { it.createdAt }
            PassageOrder.LEVEL -> taken.sortedByDescending { it.level }
            PassageOrder.MAX_LEVEL -> taken.sortedByDescending { it.maxLevel }
            PassageOrder.OLDEST_TRAINED -> taken.sortedWith(
                compareBy<Passage> { !due(it, lastTrainedAt[it.id], now) }.thenBy { lastTrainedAt[it.id] ?: 0L },
            )
        }
        return ordered.take(count(mode, passages, developerMode)).shuffled(random)
    }

    /**
     * Whether [passage], last trained at [lastTrainedAt] (null for never), is due at [now]: it
     * repeats every so many days with its reminder on, and that day has begun.
     */
    fun due(passage: Passage, lastTrainedAt: Long?, now: Long): Boolean {
        val days = passage.repeatEveryDays ?: return false
        if (!passage.repeatReminderOn) return false
        val dueDay = ((lastTrainedAt ?: 0L) + days * DAY_MS) / DAY_MS
        return now > dueDay * DAY_MS
    }

    private const val DAY_MS = 24 * 60 * 60 * 1000L
}
