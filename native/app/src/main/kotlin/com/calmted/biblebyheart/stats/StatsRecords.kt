package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import java.time.LocalDate
import java.time.ZoneId

/** A passage that rose to [level] on [day] (at the moment [at]); its [name] as shown. */
data class LevelUp(val name: String, val level: PassageLevel, val day: LocalDate, val at: Long)

/**
 * The milestones of all training, for the stats screen: the way to the next one of each kind
 * ([milestones], see [Milestone.progress]) and the [recentLevelUps], newest first. Error counts are
 * never part of them.
 */
data class StatsRecords(
    val milestones: List<Milestone.Progress>,
    val recentLevelUps: List<LevelUp>,
) {
    companion object {
        /** How many level-ups the list shows. */
        const val RECENT_LEVEL_UPS = 3

        /**
         * The records as of [now] in [zone], of [history] and [passages], deleted ones too;
         * [streak] is the days in a row as of [now]. [nameOf] gives a passage's address as shown.
         * A level-up of a deleted passage is left out.
         */
        fun of(
            history: HistoryDays,
            passages: List<Passage>,
            streak: Streak,
            now: Long,
            zone: ZoneId,
            nameOf: (Passage) -> String,
        ): StatsRecords = StatsRecords(
            milestones = Milestone.progress(history, passages, streak, now, zone),
            recentLevelUps = recentLevelUps(history, passages, now, zone, nameOf),
        )

        /** The latest level-ups of the passages not deleted, each level above the first, up to [now]. */
        private fun recentLevelUps(
            history: HistoryDays,
            passages: List<Passage>,
            now: Long,
            zone: ZoneId,
            nameOf: (Passage) -> String,
        ): List<LevelUp> = passages
            .filter { !it.deleted }
            .flatMap { passage ->
                passage.levelReachedAt
                    .filter { (level, at) -> level != PassageLevel.ONE && at <= now }
                    .map { (level, at) -> Triple(passage, level, at) }
            }
            .sortedByDescending { it.third }
            .take(RECENT_LEVEL_UPS)
            .map { (passage, level, at) -> LevelUp(nameOf(passage), level, history.dayOf(at, zone), at) }
    }
}
