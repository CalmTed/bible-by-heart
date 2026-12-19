package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WeeklyMetric
import com.calmted.biblebyheart.oldapp.OldAppCopy
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.stats.Milestone
import com.calmted.biblebyheart.stats.Streak
import com.calmted.biblebyheart.stats.TrainedDays
import com.calmted.biblebyheart.stats.WeekTotals
import com.calmted.biblebyheart.training.TrainModePassages
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What home shows besides its ways on: whether there are passages to train, the days trained in
 * a row, this [week] (null when it could not be read), and the train modes Train offers to
 * choose from, which are listed only when there is more than one turned on; [activeTrainModeId]
 * is the one chosen last. [milestone] is what was reached today, celebrated in place of the week's
 * summary line; null for none or when it could not be read. [haptics] when the person lets the app
 * vibrate.
 */
data class HomeSummary(
    val hasPassages: Boolean,
    val streak: Streak,
    val trainModes: List<HomeTrainMode> = emptyList(),
    val activeTrainModeId: String? = null,
    val week: HomeWeek? = null,
    val milestone: Milestone? = null,
    val haptics: Boolean = true,
) {
    /** Train asks which train mode to start with. */
    val choosesTrainMode: Boolean get() = trainModes.size > 1

    companion object {
        /** Reads the summary as of [now] in [zone]. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, now: Long, zone: ZoneId): HomeSummary {
            val modes = parts.trainModes.all().filter { it.enabled }
            val settings = parts.settings.read()
            // The passages are read whole only when there are modes to count them for.
            val listed = if (modes.size > 1) HomeTrainMode.listOf(modes, TrainModePassages.unarchived(parts), settings.developerMode) else emptyList()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val history = parts.history.days(zone, testsFrom = WeekTotals.monday(today))
            // Deleted passages count too, as their tests still do; when a stored passage cannot be
            // read, what needs them is left out rather than home.
            val passages = try {
                parts.passages.allWithDeleted()
            } catch (_: StoredDataException) {
                null
            }
            val summary = of(
                history, !parts.passages.isEmpty(),
                parts.device.oldAppCopiedAt(), parts.device.oldAppMovedAt(), now, zone,
            )
            return summary.copy(
                trainModes = listed,
                activeTrainModeId = settings.activeTrainModeId,
                week = week(history, passages, settings.weeklyMetric, today),
                milestone = passages?.let { Milestone.of(history, it, summary.streak, now, zone) },
                haptics = settings.haptics,
            )
        }

        /**
         * The week of [today] in [metric]. Verses are counted from [passages]; null when they are
         * needed and could not be read.
         */
        private fun week(history: HistoryDays, passages: List<Passage>?, metric: WeeklyMetric, today: LocalDate): HomeWeek? {
            val counted = if (metric == WeeklyMetric.VERSES) passages ?: return null else emptyList()
            return HomeWeek(WeekTotals.of(history, counted, metric, today), metric, today)
        }

        /** Stores the train mode [id] as the one a session starts with. Disk work: run it through [Storage]. */
        fun chooseTrainMode(parts: Storage.Parts, id: String) {
            parts.inTransaction { parts.settings.save(parts.settings.read().copy(activeTrainModeId = id)) }
        }

        /**
         * The summary of [history], the days trained in [zone], as of [now]. When only the old app's daily copy was
         * moved, made at [copiedAt] and moved at [movedAt], the time between them counts as
         * trained, so the person keeps the days in a row they had.
         */
        fun of(
            history: HistoryDays,
            hasPassages: Boolean,
            copiedAt: Long?,
            movedAt: Long?,
            now: Long,
            zone: ZoneId,
        ): HomeSummary {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            return HomeSummary(hasPassages, streak(history, copiedAt, movedAt, today, zone))
        }

        /** The days of [history] in a row as of [today], the old app's time kept as [of] says. */
        fun streak(history: HistoryDays, copiedAt: Long?, movedAt: Long?, today: LocalDate, zone: ZoneId): Streak {
            val kept = if (copiedAt != null && movedAt != null) OldAppCopy.keptSpan(copiedAt, movedAt) else null
            return TrainedDays.of(history, zone, kept).streak(today)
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
