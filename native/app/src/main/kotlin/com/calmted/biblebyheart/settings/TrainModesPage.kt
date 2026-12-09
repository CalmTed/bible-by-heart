package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.training.TrainModePassages

/**
 * What the train modes page shows: each stored mode with how many passages a session of it takes,
 * and the mode a session starts with, as the chosen one [activeId] when it is enabled.
 */
data class TrainModesPage(val modes: List<Line>, val activeId: String?) {
    /** One mode as the page lists it. */
    data class Line(val id: String, val name: String, val enabled: Boolean, val passages: Int)

    /**
     * The id of the mode a session starts with: the chosen one when it is enabled, else the first
     * enabled one, as training picks it; null when no mode is enabled.
     */
    val startingId: String?
        get() = modes.firstOrNull { it.enabled && it.id == activeId }?.id ?: modes.firstOrNull { it.enabled }?.id

    /** Whether one more mode can be added. */
    val canAdd: Boolean get() = modes.size < MAX_MODES

    companion object {
        /** The most modes a person keeps. */
        const val MAX_MODES = 5

        /** The page of [modes], counting their passages in [passages]. */
        fun of(modes: List<TrainMode>, passages: List<Passage>, developerMode: Boolean, activeId: String?): TrainModesPage =
            TrainModesPage(
                modes.map { Line(it.id, it.name, it.enabled, TrainModePassages.count(it, passages, developerMode)) },
                activeId,
            )

        /** Reads the page. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts): TrainModesPage {
            val settings = parts.settings.read()
            return of(parts.trainModes.all(), TrainModePassages.unarchived(parts), settings.developerMode, settings.activeTrainModeId)
        }

        /**
         * A new enabled mode named [name], made at [now] with the id [newId] gives; null when the list
         * already holds [MAX_MODES] modes. Pure, so the limit is tested without a database.
         */
        fun newMode(modes: List<TrainMode>, name: String, now: Long, newId: () -> String = RecordId::random): TrainMode? {
            if (modes.size >= MAX_MODES) return null
            return TrainMode(id = newId(), updatedAt = now, name = name)
        }

        /** Adds a mode named [name] unless the page is full; returns whether it was added. Disk work: run it through [Storage]. */
        fun add(parts: Storage.Parts, name: String, now: Long, newId: () -> String = RecordId::random): Boolean =
            parts.inTransaction {
                val mode = newMode(parts.trainModes.all(), name, now, newId) ?: return@inTransaction false
                parts.trainModes.save(mode)
                true
            }
    }
}
