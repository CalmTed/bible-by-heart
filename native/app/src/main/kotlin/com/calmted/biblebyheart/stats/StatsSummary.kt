package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import java.time.ZoneId

/** How many passages, and their verses, a group of passages holds. */
data class PassageCount(val passages: Int, val verses: Int) {
    companion object {
        fun of(passages: List<Passage>): PassageCount =
            PassageCount(passages.size, passages.sumOf { it.address.verseCount(Numbering.of(it.translationId)) })
    }
}

/**
 * What the stats screen shows: the [totals] of all training, the passages kept ([all], archived
 * ones too), and for each level that has been trained at, the passages set to train at it now.
 */
data class StatsSummary(
    val totals: AppTotals,
    val all: PassageCount,
    val atLevel: Map<PassageLevel, PassageCount>,
) {
    companion object {
        /** Reads the summary as of [now] in [zone]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, now: Long, zone: ZoneId): StatsSummary {
            val passages = parts.passages.all()
            return of(AppTotals.of(parts.history.all(), passages, now, zone), passages)
        }

        /** The summary of [totals] and the kept [passages]. */
        fun of(totals: AppTotals, passages: List<Passage>): StatsSummary = StatsSummary(
            totals,
            PassageCount.of(passages),
            PassageLevel.entries
                .filter { (totals.byLevel[it]?.tests ?: 0) > 0 }
                .associateWith { level -> PassageCount.of(passages.filter { it.level == level }) },
        )
    }
}
