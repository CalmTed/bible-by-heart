package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/**
 * The history of finished tests. Entries are only appended: sqlite refuses changing or
 * deleting one. Disk work: run it on the [TaskExecutor], through [Storage].
 */
class HistoryStore internal constructor(private val db: SQLiteDatabase) {
    /** Adds [entry]. An entry with the same id already stored is refused with an exception. */
    fun append(entry: HistoryEntry) {
        val values = ContentValues().apply {
            put("id", entry.id)
            put("created_at", entry.createdAt)
            put("session_id", entry.sessionId)
            put("passage_id", entry.passageId)
            put("level", entry.level.code)
            put("tries", HistoryJson.tries(entry.tries))
            put("question", HistoryJson.question(entry.question))
            put("error_count", entry.errorCount)
            put("error_kinds", HistoryJson.errorKinds(entry.errorKinds))
            put("wrong_addresses", HistoryJson.addresses(entry.wrongAddresses))
            put("wrong_passage_ids", HistoryJson.ids(entry.wrongPassageIds))
            put("wrong_words", HistoryJson.wrongWords(entry.wrongWords))
        }
        db.insertOrThrow("history", null, values)
    }

    /** Every entry, oldest first; entries made in the same millisecond in the order added. */
    fun all(): List<HistoryEntry> =
        db.rawQuery("SELECT * FROM history ORDER BY created_at, rowid", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(read(cursor)) }
        }

    /** When each passage with any history was last trained: the time of its latest entry, by passage id. */
    fun lastTrainedAt(): Map<String, Long> =
        db.rawQuery("SELECT passage_id, MAX(created_at) FROM history GROUP BY passage_id", null).use { cursor ->
            buildMap { while (cursor.moveToNext()) put(cursor.getString(0), cursor.getLong(1)) }
        }

    private fun read(row: Cursor): HistoryEntry {
        val id = row.string("id")
        return HistoryEntry(
            id = id,
            createdAt = row.long("created_at"),
            sessionId = row.string("session_id"),
            passageId = row.string("passage_id"),
            level = stored(TestLevel.of(row.int("level")), "test level of history entry $id"),
            tries = HistoryJson.tries(row.string("tries")),
            question = HistoryJson.question(row.string("question")),
            errorCount = row.int("error_count"),
            errorKinds = HistoryJson.errorKinds(row.string("error_kinds")),
            wrongAddresses = HistoryJson.addresses(row.string("wrong_addresses")),
            wrongPassageIds = HistoryJson.ids(row.string("wrong_passage_ids")),
            wrongWords = HistoryJson.wrongWords(row.string("wrong_words")),
        )
    }
}
