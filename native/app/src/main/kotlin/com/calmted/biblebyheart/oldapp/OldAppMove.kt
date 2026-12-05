package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.oldapp.OldAppStorage.OldState
import java.io.File

/**
 * Moves the old app's data into the app's own storage, once per device: reads it with
 * [OldAppStorage], converts it with [OldStateConverter], and stores every record in one
 * transaction. Before that transaction ends, every record is read back and compared with what
 * was written, and the move is remembered as done; any difference, or any failure, undoes all
 * of it, so a later try starts from an empty store. The old file is only ever read.
 *
 * Disk work: run it on the executor, through [Storage].
 */
object OldAppMove {
    sealed interface Outcome {
        /** The move was done, or found nothing to do, on an earlier start. */
        data object AlreadyDone : Outcome

        /** The old app left nothing on this phone; remembered, so it is not looked for again. */
        data object NothingToMove : Outcome

        /** Every record arrived. [row] and [skipped] are as [OldState.Found] gave them. */
        data class Moved(val row: String, val skipped: String?) : Outcome

        /** Nothing was stored and the move is still to do; [reason] says why, for a report. */
        data class Missed(val reason: String) : Outcome
    }

    fun run(parts: Storage.Parts, oldFile: File, now: Long, newId: () -> String = RecordId::random): Outcome {
        try {
            if (parts.device.oldAppMovedAt() != null) return Outcome.AlreadyDone
            return when (val old = OldAppStorage.read(oldFile)) {
                OldState.Absent -> {
                    parts.device.setOldAppMovedAt(now)
                    Outcome.NothingToMove
                }
                is OldState.Unreadable -> Outcome.Missed(old.reason)
                is OldState.Found -> {
                    val data = OldStateConverter.convert(old.state, now, newId)
                    parts.inTransaction {
                        // Checked again inside the transaction: a move that ran meanwhile on
                        // another thread has stored everything already.
                        if (parts.device.oldAppMovedAt() != null) return@inTransaction Outcome.AlreadyDone
                        store(parts, data)
                        parts.device.setOldAppMovedAt(now)
                        Outcome.Moved(old.row, old.skipped)
                    }
                }
            }
        } catch (e: Exception) {
            return missed(e)
        } catch (e: OutOfMemoryError) {
            // A state too large for this phone is reported, not left to crash every start.
            return missed(e)
        }
    }

    private fun missed(e: Throwable) = Outcome.Missed(listOfNotNull(e.javaClass.simpleName, e.message).joinToString(": "))

    /** Writes every record of [data], then checks each one reads back as written. Call it inside a transaction. */
    private fun store(parts: Storage.Parts, data: OldAppData) {
        // The stores stamp each record with their own clock: the move is a new write on this
        // device, so a passage's old edit time gives way to it. What they return is what to compare.
        val translations = data.namedTranslations.map(parts.namedTranslations::save)
        val tags = data.tags.map(parts.tags::save)
        val passages = data.passages.map(parts.passages::save)
        val trainModes = data.trainModes.map(parts.trainModes::save)
        data.history.forEach(parts.history::append)
        parts.settings.save(data.settings)

        val missing = buildList {
            addAll(missing("named translation", translations, parts.namedTranslations.all()) { it.id })
            addAll(missing("tag", tags, parts.tags.all()) { it.id })
            addAll(missing("passage", passages, parts.passages.all()) { it.id })
            addAll(missing("train mode", trainModes, parts.trainModes.all()) { it.id })
            addAll(missing("history entry", data.history, parts.history.all()) { it.id })
            if (parts.settings.read() != data.settings) add("settings")
        }
        if (missing.isNotEmpty()) throw MissingRecordsException(missing)
    }

    /** The records of [written] that are not in [stored] exactly as written, each named by kind and id. */
    private fun <T> missing(kind: String, written: List<T>, stored: List<T>, id: (T) -> String): List<String> {
        val storedById = stored.associateBy(id)
        return written.filter { storedById[id(it)] != it }.map { "$kind ${id(it)}" }
    }

    /** Records that did not read back as written; the whole move is undone. The message names the first few. */
    class MissingRecordsException(missing: List<String>) : IllegalStateException(
        "${missing.size} records did not read back as written: " +
            missing.take(NAMED).joinToString(", ") + if (missing.size > NAMED) ", …" else "",
    )

    private const val NAMED = 10
}
