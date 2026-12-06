package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.oldapp.OldAppCopy
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.stats.TrainedDays
import java.time.Instant
import java.time.ZoneId

/** What home shows besides its ways on: whether there are passages to train, and the days trained in a row. */
data class HomeSummary(val hasPassages: Boolean, val streak: Streak) {
    companion object {
        /** Reads the summary as of [now] in [zone]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, now: Long, zone: ZoneId): HomeSummary = of(
            parts.history.all(), !parts.passages.isEmpty(),
            parts.device.oldAppCopiedAt(), parts.device.oldAppMovedAt(), now, zone,
        )

        /**
         * The summary of [history] as of [now] in [zone]. When only the old app's daily copy was
         * moved, made at [copiedAt] and moved at [movedAt], the time between them counts as
         * trained, so the person keeps the days in a row they had.
         */
        fun of(
            history: List<HistoryEntry>,
            hasPassages: Boolean,
            copiedAt: Long?,
            movedAt: Long?,
            now: Long,
            zone: ZoneId,
        ): HomeSummary {
            val kept = if (copiedAt != null && movedAt != null) OldAppCopy.keptSpan(copiedAt, movedAt) else null
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            return HomeSummary(hasPassages, TrainedDays.of(history, zone, kept).streak(today))
        }
    }
}
