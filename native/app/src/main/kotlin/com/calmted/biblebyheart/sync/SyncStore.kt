package com.calmted.biblebyheart.sync

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.inTransaction
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString

/**
 * What the phone knows of the account's two logs ([SyncCopies]), kept between syncs: per log, the
 * account it belongs to, the number seen and why copies may be missing; per record, its synced
 * copy and mark. A test's copy is kept as its id alone: the history's sum and what is sent need no
 * more; one this app cannot read is kept whole, as it waits for an update of the app. Disk work: run it on the [com.calmted.biblebyheart.data.TaskExecutor], through
 * [com.calmted.biblebyheart.data.Storage].
 */
class SyncStore internal constructor(private val db: SQLiteDatabase) {
    /** What the phone knows of [log] of [account]; nothing yet when it knew another account's. */
    fun read(log: SyncLog, account: String): SyncCopies {
        val row = db.rawQuery("SELECT account, seen_number, start FROM sync_logs WHERE log = ?", arrayOf(log.code)).use { cursor ->
            if (cursor.moveToFirst()) Triple(cursor.getString(0), cursor.getLong(1), cursor.getString(2)) else null
        }
        if (row == null || row.first != account) return SyncCopies(log)
        val start = SyncStart.entries.firstOrNull { it.code == row.third } ?: throw StoredDataException("sync start ${row.third}")
        return SyncCopies(log, row.second, copies(log), start)
    }

    /**
     * Keeps [after], what the phone knows of its log of [account] now; [before] is what [read] gave
     * for it. Only the copies that changed are written; with no copies left, or another account's
     * before, the log's copies are written anew.
     */
    fun write(account: String, before: SyncCopies, after: SyncCopies) = db.inTransaction {
        require(before.log == after.log) { "copies of two logs" }
        val log = after.log
        val anew = !sameAccount(log, account) || after.copies.isEmpty()
        if (anew) deleteCopies(log)
        after.copies.forEach { (key, copy) -> if (anew || before.copies[key] != copy) put(copy) }
        keepLog(account, after)
    }

    /**
     * As [write], when the history's copies [after] are what [read] gave and [added]: a page of tests
     * that came. Only those are written, so each page of a long history is quick.
     */
    fun writeAdded(account: String, after: SyncCopies, added: Collection<SyncCopy>) = db.inTransaction {
        require(after.log == SyncLog.HISTORY) { "only tests are only added" }
        if (!sameAccount(after.log, account)) deleteCopies(after.log)
        added.forEach(::put)
        keepLog(account, after)
    }

    private fun sameAccount(log: SyncLog, account: String): Boolean =
        db.rawQuery("SELECT 1 FROM sync_logs WHERE log = ? AND account = ?", arrayOf(log.code, account)).use { it.moveToFirst() }

    private fun keepLog(account: String, after: SyncCopies) {
        val log = after.log
        val values = ContentValues().apply {
            put("log", log.code)
            put("account", account)
            put("seen_number", after.after)
            put("start", after.start.code)
        }
        db.insertWithOnConflict("sync_logs", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Whether what the phone knows of [before]'s log of [account] is still [before]: the same number,
     * start and count of copies, which a restore changes. Reads no copy, so a long history stays quick.
     */
    fun unmoved(account: String, before: SyncCopies): Boolean {
        val row = db.rawQuery("SELECT seen_number, start FROM sync_logs WHERE log = ? AND account = ?", arrayOf(before.log.code, account)).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) to cursor.getString(1) else null
        }
        if (row == null) return before == SyncCopies(before.log)
        val count = db.rawQuery(
            "SELECT COUNT(*) FROM sync_copies WHERE part IN (${before.log.parts.joinToString(",") { "?" }})",
            before.log.parts.map { it.code }.toTypedArray(),
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
        return row == (before.after to before.start.code) && count == before.copies.size
    }

    /** The accounts the logs belong to: what a restored backup keeps of this phone's. */
    fun accounts(): Map<SyncLog, String> =
        db.rawQuery("SELECT log, account FROM sync_logs", null).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val log = SyncLog.entries.firstOrNull { it.code == cursor.getString(0) } ?: continue
                    put(log, cursor.getString(1))
                }
            }
        }

    /**
     * After a backup was restored: the backup's own sync state is dropped; the phone's [accounts]
     * stay, each log asked from 0, and what the backup holds wins over the account.
     */
    fun restoredOver(accounts: Map<SyncLog, String>) = db.inTransaction {
        forget()
        accounts.forEach { (log, account) ->
            write(account, SyncCopies(log), SyncCopies(log, start = SyncStart.RESTORED_BACKUP))
        }
    }

    /**
     * Forgets every account the logs belonged to, with their copies: the phone's records are its own
     * again, and the next sync joins them with the account signed in, as a phone that never synced.
     */
    fun forget() = db.inTransaction { SyncLog.entries.forEach(::forget) }

    /** As [forget], for [log] alone: the next sync asks for all of it. */
    fun forget(log: SyncLog) = db.inTransaction {
        deleteCopies(log)
        db.delete("sync_logs", "log = ?", arrayOf(log.code))
    }

    private fun copies(log: SyncLog): Map<SyncKey, SyncCopy> {
        val parts = log.parts.associateBy { it.code }
        val marks = log.parts.joinToString(",") { "?" }
        return db.rawQuery("SELECT part, id, mark, record FROM sync_copies WHERE part IN ($marks)", log.parts.map { it.code }.toTypedArray()).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val part = parts.getValue(cursor.getString(0))
                    val id = cursor.getString(1)
                    val record = if (cursor.isNull(3)) SyncRecord(part, JsonObject(mapOf("id" to JsonString(id)))) else SyncRecord(part, json(cursor.getString(3), id))
                    put(SyncKey(part, id), SyncCopy(record, cursor.getString(2)))
                }
            }
        }
    }

    private fun json(text: String, id: String): JsonObject = try {
        Json.decode(text) as? JsonObject ?: throw StoredDataException("sync copy $id is not an object")
    } catch (e: JsonException) {
        throw StoredDataException("sync copy $id: ${e.message}")
    }

    private fun put(copy: SyncCopy) {
        val values = ContentValues().apply {
            put("part", copy.record.part.code)
            put("id", copy.record.id)
            put("mark", copy.mark)
            if (copy.record.part == SyncPart.HISTORY && (copy.record.json.members.size == 1 || SyncForm.readable(copy.record))) {
                putNull("record")
            } else {
                put("record", Json.encode(copy.record.json))
            }
        }
        db.insertWithOnConflict("sync_copies", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun deleteCopies(log: SyncLog) {
        db.delete("sync_copies", "part IN (${log.parts.joinToString(",") { "?" }})", log.parts.map { it.code }.toTypedArray())
    }
}
