package com.calmted.biblebyheart.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/**
 * The records of one part (passages, tags or train modes) in their table. Disk work: run it on
 * the [TaskExecutor], through [Storage].
 *
 * A deleted record stays as a tombstone, so the deletion reaches the other devices; reading
 * skips tombstones. Every write sets the record's `updatedAt` to the store's clock, and always
 * past the time it had: a phone clock set back never makes a newer change look older in a sync.
 */
class PartStore<T : Any> internal constructor(
    private val db: SQLiteDatabase,
    private val clock: () -> Long,
    private val table: String,
    private val rows: PartRows<T>,
    private val writes: LocalWrites = LocalWrites(),
) {
    /** Every record that is not deleted, in the order they were first saved. */
    fun all(): List<T> = query("SELECT * FROM $table WHERE deleted = 0 ORDER BY rowid")

    /**
     * Every record, tombstones too, in the order they were first saved: for counting what a
     * deleted record still stands for, such as the verses of its passage's tests.
     */
    fun allWithDeleted(): List<T> = query("SELECT * FROM $table ORDER BY rowid")

    /** Whether there is no record that is not deleted; reads no record. */
    fun isEmpty(): Boolean =
        db.rawQuery("SELECT 1 FROM $table WHERE deleted = 0 LIMIT 1", null).use { !it.moveToFirst() }

    /** The record with [id]; null when there is none or it is deleted. */
    fun get(id: String): T? = query("SELECT * FROM $table WHERE id = ? AND deleted = 0", id).firstOrNull()

    /**
     * Stores [record] as a live record, new or replacing the one with its id, and returns it as
     * stored, with its new `updatedAt`. A tombstone with that id comes back to life.
     */
    fun save(record: T): T = db.inTransaction {
        val id = rows.id(record)
        val saved = rows.live(record, nextUpdatedAt(id))
        val values = rows.write(saved)
        if (db.update(table, values, "id = ?", arrayOf(id)) == 0) db.insertOrThrow(table, null, values)
        writes.add()
        saved
    }

    /**
     * Stores [record] as it came from the account, with its own `updatedAt`, deletion and the record
     * it was joined into, new or replacing the one with its id.
     */
    fun putSynced(record: T) = db.inTransaction {
        val values = rows.write(record)
        if (db.update(table, values, "id = ?", arrayOf(rows.id(record))) == 0) db.insertOrThrow(table, null, values)
    }

    /** Marks the record with [id] deleted. False when there is no live record with that id. */
    fun delete(id: String): Boolean = db.inTransaction {
        // Only the flag is read, so a record whose other columns are unreadable can still be deleted.
        val live = db.rawQuery("SELECT deleted FROM $table WHERE id = ?", arrayOf(id)).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) == 0
        }
        if (!live) return@inTransaction false
        val values = ContentValues().apply {
            put("deleted", 1)
            put("updated_at", nextUpdatedAt(id))
        }
        writes.add()
        db.update(table, values, "id = ?", arrayOf(id)) == 1
    }

    private fun nextUpdatedAt(id: String): Long {
        val now = clock()
        val stored = db.rawQuery("SELECT updated_at FROM $table WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
        return if (stored != null && stored >= now) stored + 1 else now
    }

    private fun query(sql: String, vararg args: String): List<T> =
        db.rawQuery(sql, args).use { cursor ->
            buildList { while (cursor.moveToNext()) add(rows.read(cursor)) }
        }
}

/** How a part's record is written to and read from its row. */
internal class PartRows<T>(
    val id: (T) -> String,
    /** [T] as a live record with its `updatedAt` set. */
    val live: (T, updatedAt: Long) -> T,
    /** Every column of the row. */
    val write: (T) -> ContentValues,
    val read: (Cursor) -> T,
)
