package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.oldapp.OldAppCopy
import com.calmted.biblebyheart.training.FinishSummary
import java.time.LocalDate
import java.time.ZoneId

/** How many passages, and their verses, a group of passages holds. */
data class PassageCount(val passages: Int, val verses: Int) {
    companion object {
        fun of(passages: List<Passage>): PassageCount =
            PassageCount(passages.size, passages.sumOf { it.address.verseCount(Numbering.of(it.translationId)) })
    }
}

/**
 * The days trained, for the stats screen's days card: the days [inARow] as home counts them, the
 * [best] run ever, how many days were [trained] in all, and the verses of the [recent] days, the
 * oldest first and today last, for the heatmap.
 */
data class StatsDays(val inARow: Int, val best: Int, val trained: Int, val recent: List<DayTotal>)

/**
 * What the stats screen shows: the [totals] of all training, the [days] trained, and the passages
 * kept (archived ones too) set to train at each level, every level listed.
 */
data class StatsSummary(
    val totals: AppTotals,
    val days: StatsDays,
    val byLevel: Map<PassageLevel, PassageCount>,
    val records: StatsRecords,
    /** The weakest passages worth repeating soon, at most [StatsRepeat.SHOWN]. */
    val repeat: List<RepeatPassage>,
    /** The day the summary is of, in the phone's time zone. */
    val today: LocalDate,
) {
    companion object {
        /** How many weeks of days the heatmap may show, the current one included. */
        const val HEATMAP_WEEKS = 53

        /**
         * Reads the summary as of [now] in [zone], passage addresses named as [interfaceLanguage]
         * says for own text. Disk work: run it through [Storage].
         */
        fun load(parts: Storage.Parts, interfaceLanguage: BookNameLanguage, now: Long, zone: ZoneId): StatsSummary {
            val history = parts.history.days(zone, heatmapStart(dateOf(now, zone)))
            val passages = parts.passages.allWithDeleted()
            val latest = parts.history.latestSessions(passages.filter { !it.deleted }.map { it.id })
            val copiedAt = parts.device.oldAppCopiedAt()
            val movedAt = parts.device.oldAppMovedAt()
            val kept = if (copiedAt != null && movedAt != null) OldAppCopy.keptSpan(copiedAt, movedAt) else null
            return of(history, latest, passages, kept, now, zone, FinishSummary.textOf(parts), FinishSummary.nameOf(interfaceLanguage))
        }

        /** The first day the heatmap of [today] shows. */
        private fun heatmapStart(today: LocalDate): LocalDate = today.minusDays(HEATMAP_WEEKS * 7L - 1)

        /**
         * The summary of [history] and [passages], deleted ones too, as of [now] in [zone]; [history]
         * holds the tests of the heatmap's days, [latest] each passage's tests of its last session
         * (see [StatsRepeat.of]). [kept] is time that counts as trained as home counts it (see
         * [TrainedDays.of]). A deleted passage's tests still count their verses on their day; the
         * passage itself is in no level. [textOf] gives a passage's text for the words that
         * slipped, [nameOf] its address as shown.
         */
        fun of(
            history: HistoryDays,
            latest: Map<String, List<HistoryEntry>>,
            passages: List<Passage>,
            kept: LongRange?,
            now: Long,
            zone: ZoneId,
            textOf: (Passage) -> String,
            nameOf: (Passage) -> String,
        ): StatsSummary {
            val today = dateOf(now, zone)
            val trainedDays = TrainedDays.of(history, zone, kept)
            val recent = generateSequence(heatmapStart(today)) { it.plusDays(1) }.takeWhile { !it.isAfter(today) }.toList()
            val keptPassages = passages.filter { !it.deleted }
            val byLevel = PassageLevel.entries.associateWith { level -> PassageCount.of(keptPassages.filter { it.level == level }) }
            val bestStreak = trainedDays.bestRun()
            return StatsSummary(
                AppTotals.of(history, passages, now, zone),
                StatsDays(
                    trainedDays.streak(today).days,
                    bestStreak?.days ?: 0,
                    trainedDays.count,
                    WeekTotals.days(history, passages, WeeklyMetric.VERSES, recent),
                ),
                byLevel,
                StatsRecords.of(history, passages, bestStreak, byLevel.getValue(PassageLevel.FIVE).verses, now, zone, nameOf),
                StatsRepeat.of(latest, passages, textOf, nameOf),
                today,
            )
        }
    }
}
