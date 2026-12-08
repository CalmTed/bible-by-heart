package com.calmted.biblebyheart.settings

import android.content.Context
import com.calmted.biblebyheart.R
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TrainMode

/** What the train mode editor stores, and the rules its choices follow. */
object TrainModeEdit {
    /** The longest name a mode keeps. */
    const val NAME_MAX = 20

    private const val MIN_LENGTH = 5
    private const val MAX_LENGTH = 19

    /** The session lengths offered: null for every passage, else a number of tests. */
    val LENGTHS: List<Int?> = listOf<Int?>(null) + (MIN_LENGTH..MAX_LENGTH).toList()

    /** A mode that ships with the app can be changed but not deleted. */
    fun canDelete(mode: TrainMode): Boolean = !mode.builtIn

    /** A session length as the editor shows it. */
    fun lengthLabel(context: Context, length: Int?): String =
        length?.toString() ?: context.getString(R.string.settings_train_mode_length_all)

    /** Reads the mode [id] as stored, null when there is none. Disk work: run it through [Storage]. */
    fun load(parts: Storage.Parts, id: String): TrainMode? = parts.trainModes.get(id)

    /** Stores [mode] with its change. Disk work: run it through [Storage]. */
    fun save(parts: Storage.Parts, mode: TrainMode): TrainMode = parts.trainModes.save(mode)

    /** Deletes [mode] unless it ships with the app; returns whether it was deleted. Disk work: run it through [Storage]. */
    fun delete(parts: Storage.Parts, mode: TrainMode): Boolean = canDelete(mode) && parts.trainModes.delete(mode.id)
}
