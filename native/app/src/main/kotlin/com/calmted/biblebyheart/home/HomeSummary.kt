package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.oldapp.OldAppCopy
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.stats.TrainedDays
import com.calmted.biblebyheart.stats.WeekTotals
import com.calmted.biblebyheart.training.TrainModePassages
import java.time.Instant
import java.time.ZoneId

/**
 * What home shows besides its ways on: whether there are passages to train, the days trained in
 * a row, this [week] (null when it could not be read), and the train modes Train offers to
 * choose from, which are listed only when there is more than one turned on; [activeTrainModeId]
 * is the one chosen last.
 */
data class HomeSummary(
    val hasPassages: Boolean,
    val streak: Streak,
    val trainModes: List<HomeTrainMode> = emptyList(),
    val activeTrainModeId: String? = null,
    val week: HomeWeek? = null,
) {
    /** Train asks which train mode to start with. */
    val choosesTrainMode: Boolean get() = trainModes.size > 1

    companion object {
        /** Reads the summary as of [now] in [zone]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, now: Long, zone: ZoneId): HomeSummary {
            val modes = parts.trainModes.all().filter { it.enabled }
            val settings = parts.settings.read()
            // The passages are read whole only when there are modes to count them for.
            val listed = if (modes.size > 1) HomeTrainMode.listOf(modes, parts.passages.all(), settings.developerMode) else emptyList()
            val history = parts.history.all()
            val week = week(parts, history, settings.weeklyMetric, now, zone)
            return of(
                history, !parts.passages.isEmpty(),
                parts.device.oldAppCopiedAt(), parts.device.oldAppMovedAt(), now, zone,
            ).copy(trainModes = listed, activeTrainModeId = settings.activeTrainModeId, week = week)
        }

        /**
         * This week as of [now] in [zone], in [metric]. Verses are counted from the passages,
         * deleted ones too, as their tests still count; when a stored passage cannot be read, the
         * week is left out rather than home.
         */
        private fun week(parts: Storage.Parts, history: List<HistoryEntry>, metric: WeeklyMetric, now: Long, zone: ZoneId): HomeWeek? {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val passages = try {
                if (metric == WeeklyMetric.VERSES) parts.passages.allWithDeleted() else emptyList()
            } catch (_: StoredDataException) {
                return null
            }
            return HomeWeek(WeekTotals.of(history, passages, metric, today, zone), metric, today)
        }

        /** Stores the train mode [id] as the one a session starts with. Disk work: run it through [Storage]. */
        fun chooseTrainMode(parts: Storage.Parts, id: String) {
            parts.inTransaction { parts.settings.save(parts.settings.read().copy(activeTrainModeId = id)) }
        }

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

/** A train mode as Train lists it: its name and how many passages a session of it takes. */
data class HomeTrainMode(val id: String, val name: String, val passages: Int) {
    companion object {
        /** The turned-on ones of [modes], in their order, each with what it takes of [passages]. */
        fun listOf(modes: List<TrainMode>, passages: List<Passage>, developerMode: Boolean): List<HomeTrainMode> =
            modes.filter { it.enabled }.map { HomeTrainMode(it.id, it.name, TrainModePassages.count(it, passages, developerMode)) }
    }
}
