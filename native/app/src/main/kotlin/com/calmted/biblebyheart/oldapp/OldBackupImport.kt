package com.calmted.biblebyheart.oldapp

import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import java.io.File

/**
 * Restores a backup file the old app exported (`.bbhbackup`, or a `.json` copy of one) over the
 * whole state. The file is either the envelope the old app wrote (`app`, `exportedAt`,
 * `stateVersion`, and the state under `state`), or a bare state; any version the old app wrote
 * is converted forward by [OldStateConverter].
 *
 * The converted records go into a new database beside the live one, which replaces the live one
 * only when every record reads back as written (see [OldAppMove.store]). On any failure the state
 * stays as it was. The move of the old app's own data is marked done in the new database, so the
 * old app's file is never moved over the restored state.
 */
object OldBackupImport {
    /** The state in the text of a backup file: the envelope's `state`, or the text itself when it is a bare state. */
    internal fun stateOf(content: String): JsonObject {
        val parsed = Json.decode(content) as? JsonObject ?: throw OldStateException("the backup is not an object")
        return parsed["state"] as? JsonObject ?: parsed
    }

    /**
     * Replaces the whole state with the old state in [content], converted at [now]. The work runs
     * on the storage's executor; [onResult] gets the outcome on the main thread.
     */
    fun restore(storage: Storage, content: String, now: Long, onResult: (Result<Unit>) -> Unit): TaskExecutor.Task =
        storage.replaceState(OLD_BACKUP_TAG, { staging -> writeConverted(staging, content, now) }, onResult)

    private fun writeConverted(staging: File, content: String, now: Long) {
        val data = OldStateConverter.convert(stateOf(content), now)
        Database.open(staging, AppSchema.schema).use { db ->
            val parts = Storage.Parts(db) { now }
            parts.inTransaction {
                OldAppMove.store(parts, data)
                parts.device.setOldAppMovedAt(now)
            }
        }
    }

    /** The log tag of a restore of a backup the old app exported. */
    private const val OLD_BACKUP_TAG = "oldbackup"
}
