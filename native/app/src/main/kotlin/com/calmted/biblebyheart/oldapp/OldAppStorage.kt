package com.calmted.biblebyheart.oldapp

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import java.io.File

/**
 * Reads the state the React Native app left on the phone: the sqlite file `RKStorage`
 * (`context.getDatabasePath(FILE_NAME)`), table `catalystLocalStorage`, where each value is
 * JSON text of `{"rawData": <value>}`. The `data` row holds the state; the `backup` row, the
 * state as it was up to a day earlier, is read only when `data` is missing or cannot be read.
 *
 * The file is opened read-only and is never changed or deleted, so the old data stays as a
 * fallback whatever happens here. Disk work: call it on the executor, never on the main thread.
 */
object OldAppStorage {
    const val FILE_NAME = "RKStorage"

    /** Characters read per query. Each piece passes through a 2 MB `CursorWindow`, and a character is at most 4 bytes in UTF-8. */
    private const val PIECE_LENGTH = 256 * 1024

    /** What the phone holds of the old app. */
    sealed interface OldState {
        /** The old app never stored a state here: nothing to bring over. */
        data object Absent : OldState

        /** The state, taken from the row named [row]; [skipped] says why the rows before it could not be read, or is null. */
        data class Found(val state: JsonObject, val row: String, val skipped: String? = null) : OldState

        /** The old app stored something, but no row could be read as a state; [reason] says why, for a report. */
        data class Unreadable(val reason: String) : OldState
    }

    fun read(file: File, pieceLength: Int = PIECE_LENGTH): OldState {
        if (!file.exists()) return OldState.Absent
        val reasons = mutableListOf<String>()
        try {
            open(file).use { db ->
                if (!hasTable(db)) return OldState.Absent
                for (row in listOf(DATA_ROW, BACKUP_ROW)) {
                    try {
                        val text = readValue(db, row, pieceLength) ?: continue
                        return OldState.Found(stateOf(text), row, reasons.joinToString("; ").ifEmpty { null })
                    } catch (e: Exception) {
                        reasons += "$row: ${describe(e)}"
                    } catch (e: OutOfMemoryError) {
                        // A state too large for this phone is reported, not left to crash every start.
                        reasons += "$row: ${describe(e)}"
                    }
                }
            }
        } catch (e: Exception) {
            reasons += "file: ${describe(e)}"
        }
        return if (reasons.isEmpty()) OldState.Absent else OldState.Unreadable(reasons.joinToString("; "))
    }

    private fun describe(e: Throwable): String = listOfNotNull(e.javaClass.simpleName, e.message).joinToString(": ")

    /**
     * Read-only, and with an error handler that does nothing: the platform's default handler
     * deletes a database file it finds damaged, and this file is the user's only copy.
     */
    private fun open(file: File): SQLiteDatabase = SQLiteDatabase.openDatabase(
        file.path,
        null,
        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        DatabaseErrorHandler { },
    )

    private fun hasTable(db: SQLiteDatabase): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(TABLE)).use { it.moveToFirst() }

    /**
     * The row's value, or null when there is no such row. Read in pieces of [pieceLength]
     * characters; sqlite counts characters as whole code points, so no piece splits one.
     */
    private fun readValue(db: SQLiteDatabase, key: String, pieceLength: Int): String? {
        val length = db.rawQuery("SELECT length(value) FROM $TABLE WHERE key = ?", arrayOf(key)).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0)) return null
            cursor.getLong(0)
        }
        val text = StringBuilder()
        var start = 1L
        while (start <= length) {
            db.rawQuery(
                "SELECT substr(value, ?, ?) FROM $TABLE WHERE key = ?",
                arrayOf(start.toString(), pieceLength.toString(), key),
            ).use { cursor ->
                if (!cursor.moveToFirst()) throw IllegalStateException("the row changed while it was read")
                text.append(cursor.getString(0) ?: throw IllegalStateException("the row changed while it was read"))
            }
            start += pieceLength
        }
        return text.toString()
    }

    private fun stateOf(text: String): JsonObject {
        val envelope = Json.decode(text) as? JsonObject ?: throw IllegalStateException("the value is not an object")
        return envelope["rawData"] as? JsonObject ?: throw IllegalStateException("no state object in the value")
    }

    private const val TABLE = "catalystLocalStorage"
    private const val DATA_ROW = "data"

    /** The row of the rolling daily copy: the state as it was up to a day earlier. */
    const val BACKUP_ROW = "backup"
}
