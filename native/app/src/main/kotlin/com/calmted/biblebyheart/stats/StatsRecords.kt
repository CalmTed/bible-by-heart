package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import java.time.LocalDate
import java.time.ZoneId

/** A passage that rose to [level] on [day] (at the moment [at]); its [name] as shown. */
data class LevelUp(val name: String, val level: PassageLevel, val day: LocalDate, val at: Long)

/** The one day a record was set on, and the [value] it reached there: milliseconds or a count. */
data class DayRecord(val day: LocalDate, val value: Long)

/**
 * The records of all training, for the stats screen: the best run of days in a row ([bestStreak],
 * null with no training); the day with the most training time ([longestTraining]) and the day with
 * the most passages risen a level ([mostLevelUps]), both null until a day has some; the next verse
 * total to reach ([nextVerses], null once past the last step); and the [recentLevelUps], newest
 * first. Error counts are never part of them.
 */
data class StatsRecords(
    val bestStreak: Run?,
    val longestTraining: DayRecord?,
    val mostLevelUps: DayRecord?,
    val nextVerses: Int?,
    val recentLevelUps: List<LevelUp>,
) {
    companion object {
        /** How many level-ups the list shows. */
        const val RECENT_LEVEL_UPS = 3

        /**
         * The records as of [now] in [zone], of [history] and [passages], deleted ones too; [bestStreak]
         * is the best run of trained days, [versesMastered] the verses of the passages at the top level.
         * [nameOf] gives a passage's address as shown. A level-up of a deleted passage is left out.
         */
        fun of(
            history: List<HistoryEntry>,
            passages: List<Passage>,
            bestStreak: Run?,
            versesMastered: Int,
            now: Long,
            zone: ZoneId,
            nameOf: (Passage) -> String,
        ): StatsRecords {
            val timeByDay = history.groupBy { it.day(zone) }.mapValues { (_, tests) -> tests.sumOf { it.timeMs() } }
            val levelUpsByDay = Milestone.levelUpsByDay(passages, now, zone)
            return StatsRecords(
                bestStreak = bestStreak,
                longestTraining = mostOf(timeByDay),
                mostLevelUps = mostOf(levelUpsByDay),
                nextVerses = Milestone.VERSE_STEPS.firstOrNull { it > versesMastered },
                recentLevelUps = recentLevelUps(passages, now, zone, nameOf),
            )
        }

        /** The day with the largest amount above zero; on a tie the later day. */
        internal fun mostOf(byDay: Map<LocalDate, Long>): DayRecord? = byDay
            .filterValues { it > 0 }
            .maxWithOrNull(compareBy<Map.Entry<LocalDate, Long>>({ it.value }, { it.key }))
            ?.let { DayRecord(it.key, it.value) }

        /** The latest level-ups of the passages not deleted, each level above the first, up to [now]. */
        private fun recentLevelUps(passages: List<Passage>, now: Long, zone: ZoneId, nameOf: (Passage) -> String): List<LevelUp> = passages
            .filter { !it.deleted }
            .flatMap { passage ->
                passage.levelReachedAt
                    .filter { (level, at) -> level != PassageLevel.ONE && at <= now }
                    .map { (level, at) -> Triple(passage, level, at) }
            }
            .sortedByDescending { it.third }
            .take(RECENT_LEVEL_UPS)
            .map { (passage, level, at) -> LevelUp(nameOf(passage), level, dateOf(at, zone), at) }
    }
}
