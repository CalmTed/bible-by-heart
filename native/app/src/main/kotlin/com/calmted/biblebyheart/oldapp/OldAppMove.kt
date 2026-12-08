package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.data.LogEntry
import com.calmted.biblebyheart.data.LogKind
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.oldapp.OldAppStorage.OldState
import com.calmted.biblebyheart.translations.PassageTextCache
import com.calmted.biblebyheart.translations.TranslationText
import java.io.File

/**
 * Moves the old app's data into the app's own storage, once per device: reads it with
 * [OldAppStorage], converts it with [OldStateConverter], and stores every record in one
 * transaction. Before that transaction ends, every record is read back and compared with what
 * was written, and the move is remembered as done; any difference, or any failure, undoes all
 * of it, so a later try starts from an empty store. The old file is only ever read.
 *
 * When only the old app's daily copy could be read, the time of that copy is remembered with
 * the move, so the day streak can be kept over the hours the copy lacks (see [OldAppCopy]).
 *
 * ESV passages arrive without text of their own; their old text goes to the [PassageTextCache]
 * as far as the ESV limit allows, and the rest is fetched when it is needed.
 *
 * Disk work: run it on the executor, through [Storage].
 */
object OldAppMove {
    sealed interface Outcome {
        /** The move was done, or found nothing to do, on an earlier start. */
        data object AlreadyDone : Outcome

        /** The old app left nothing on this phone; remembered, so it is not looked for again. */
        data object NothingToMove : Outcome

        /**
         * Every record arrived. [row] and [skipped] are as [OldState.Found] gave them. For the
         * daily copy, [copiedAt] is when the copy was last changed, or null if it never was.
         */
        data class Moved(val row: String, val skipped: String?, val copiedAt: Long? = null) : Outcome {
            /** Only the old app's daily copy could be read, so what was done after it is not here. */
            val fromCopy: Boolean get() = row == OldAppStorage.BACKUP_ROW
        }

        /** Nothing was stored and the move is still to do; [reason] says why, for a report. */
        data class Missed(val reason: String) : Outcome
    }

    fun run(parts: Storage.Parts, oldFile: File, now: Long, newId: () -> String = RecordId::random): Outcome =
        try {
            moveFile(parts, oldFile, now, newId)
        } catch (e: Exception) {
            keep(parts, now, LogKind.ERROR, e::class.java.simpleName)
            missed(e)
        } catch (e: OutOfMemoryError) {
            // A state too large for this phone is reported, not left to crash every start.
            keep(parts, now, LogKind.ERROR, e::class.java.simpleName)
            missed(e)
        }

    private fun moveFile(parts: Storage.Parts, oldFile: File, now: Long, newId: () -> String): Outcome {
        if (parts.device.oldAppMovedAt() != null) return Outcome.AlreadyDone
        return when (val old = OldAppStorage.read(oldFile)) {
            OldState.Absent -> {
                parts.device.setOldAppMovedAt(now)
                Outcome.NothingToMove
            }
            is OldState.Unreadable -> {
                keep(parts, now, LogKind.ERROR, UNREADABLE)
                Outcome.Missed(old.reason)
            }
            is OldState.Found -> {
                val data = OldStateConverter.convert(old.state, now, newId)
                val copiedAt = if (old.row == OldAppStorage.BACKUP_ROW) copiedAt(old.state, data) else null
                val outcome = parts.inTransaction {
                    // Checked again inside the transaction: a move that ran meanwhile on
                    // another thread has stored everything already.
                    if (parts.device.oldAppMovedAt() != null) return@inTransaction Outcome.AlreadyDone
                    store(parts, data)
                    parts.device.setOldAppMovedAt(now)
                    if (copiedAt != null) parts.device.setOldAppCopiedAt(copiedAt)
                    Outcome.Moved(old.row, old.skipped, copiedAt)
                }
                if (outcome is Outcome.Moved) {
                    keep(parts, now, LogKind.EVENT, if (outcome.fromCopy) MOVED_FROM_COPY else MOVED)
                }
                outcome
            }
        }
    }

    /**
     * Keeps a line of the move in the device log, under the old app's tag. Written after the
     * move's transaction, so a move that is undone leaves only its error. A failure to keep it
     * is dropped: the move's outcome does not depend on the log.
     */
    private fun keep(parts: Storage.Parts, now: Long, kind: LogKind, message: String) {
        runCatching {
            parts.log.append(
                LogEntry(id = RecordId.random(), createdAt = now, kind = kind, tag = Storage.OLD_APP_TAG, message = message),
            )
        }
    }

    /**
     * When the copy was last changed: the old state's own record of its last change, or its
     * newest finished test if that is later; null when it holds neither.
     */
    private fun copiedAt(state: JsonObject, data: OldAppData): Long? {
        val lastChange = (state["lastChange"] as? JsonInteger)?.value ?: 0L
        val newestTest = data.history.flatMap { it.tries }.maxOfOrNull { it.finishedAt } ?: 0L
        return maxOf(lastChange, newestTest).takeIf { it > 0 }
    }

    private fun missed(e: Throwable) = Outcome.Missed(listOfNotNull(e.javaClass.simpleName, e.message).joinToString(": "))

    /** Writes every record of [data], then checks each one reads back as written. Call it inside a transaction. */
    internal fun store(parts: Storage.Parts, data: OldAppData) {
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
        keepEsvTexts(parts, data)
    }

    /** Hands the ESV passages' old text to the text cache, which keeps it within the ESV limit. */
    private fun keepEsvTexts(parts: Storage.Parts, data: OldAppData) {
        val cache = PassageTextCache(parts)
        data.passages.forEach { passage ->
            data.esvTexts[passage.id]?.let { cache.keep(TranslationText.ESV, passage.address, it) }
        }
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
    private const val UNREADABLE = "unreadable old state"
    private const val MOVED = "old app data moved"
    private const val MOVED_FROM_COPY = "old app daily copy moved"
}
