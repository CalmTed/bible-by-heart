package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/**
 * The device's log, never synced. Only the newest [KEPT] entries stay: each append drops the
 * older ones in the same transaction, so the table never grows past that. Disk work: run it on
 * the [TaskExecutor], through [Storage].
 */
class LogStore internal constructor(private val db: SQLiteDatabase) {
    /** Adds [entry] and drops the entries older than the newest [KEPT]. */
    fun append(entry: LogEntry) {
        val values = ContentValues().apply {
            put("id", entry.id)
            put("created_at", entry.createdAt)
            put("kind", entry.kind.name)
            put("tag", entry.tag)
            put("message", entry.message)
        }
        db.beginTransaction()
        try {
            db.insertOrThrow("app_log", null, values)
            db.execSQL("DELETE FROM app_log WHERE rowid IN (SELECT rowid FROM app_log ORDER BY rowid DESC LIMIT -1 OFFSET $KEPT)")
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** The kept entries, newest first. */
    fun newest(): List<LogEntry> =
        db.rawQuery("SELECT * FROM app_log ORDER BY rowid DESC", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(read(cursor)) }
        }

    /** Drops every entry. */
    fun clear() {
        db.delete("app_log", null, null)
    }

    private fun read(row: Cursor): LogEntry = LogEntry(
        id = row.string("id"),
        createdAt = row.long("created_at"),
        kind = LogKind.valueOf(row.string("kind")),
        tag = row.string("tag"),
        message = row.string("message"),
    )

    companion object {
        /** How many of the newest entries the log keeps. */
        const val KEPT = 500
    }
}
