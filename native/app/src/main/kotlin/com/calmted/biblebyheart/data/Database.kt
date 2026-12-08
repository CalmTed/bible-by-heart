package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.IOException

/**
 * Opens a sqlite database file and brings it up to a [Schema]. The schema version is stored in
 * the file's own `user_version` header. Disk work: call it on the [TaskExecutor], never on the
 * main thread.
 */
object Database {
    /** Added to the database's name for the copy kept before a migration. */
    private const val SNAPSHOT_SUFFIX = ".before-migration"

    /**
     * Opens [file], creating it when missing, and runs the migrations it still needs. Each
     * migration runs in its own transaction together with the version it sets, so a failure or
     * a killed process leaves the file at the last version that finished, and the next open
     * continues from there. Before the first migration of an existing database, a copy of the
     * file at its last version is kept beside it; if the copy cannot be kept, no migration runs.
     * On a failure the file is closed and the error is thrown.
     */
    fun open(file: File, schema: Schema): SQLiteDatabase {
        // sqlite creates the file but not its folder, which a fresh install does not have yet.
        file.parentFile?.mkdirs()
        // Without localized collators sqlite adds no `android_metadata` table of its own, so
        // every table in the file is one a migration made.
        val db = SQLiteDatabase.openDatabase(
            file.path,
            null,
            SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
        )
        try {
            val pending = schema.pendingFrom(db.version)
            if (pending.isNotEmpty() && db.version > 0) keepSnapshot(db, file)
            for ((version, migration) in pending) {
                db.beginTransaction()
                try {
                    migration.statements.forEach(db::execSQL)
                    db.version = version
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        } catch (e: Throwable) {
            db.close()
            throw e
        }
        return db
    }

    /** The copy kept beside [file] before a migration; it is replaced by the next one. */
    internal fun snapshotFile(file: File): File = File(file.parentFile, file.name + SNAPSHOT_SUFFIX)

    private fun keepSnapshot(db: SQLiteDatabase, file: File) = keepCopy(db, snapshotFile(file))

    /**
     * Keeps a consistent copy of [db] at [target], replacing the copy there. The copy is written
     * to a temporary file beside [target] and renamed over it, so [target] is either the previous
     * copy or the new one, never half written.
     */
    fun keepCopy(db: SQLiteDatabase, target: File) {
        val temp = File(target.path + ".tmp")
        if (temp.isFile) temp.delete()
        try {
            writeCopy(db, temp)
            if (!temp.renameTo(target)) throw IOException("the copy could not be kept")
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    /**
     * Deletes the journal and the write-ahead files sqlite keeps beside [file]. A journal left
     * behind would be applied to a different database put in place of [file], so it goes with it.
     */
    fun deleteSidecars(file: File) {
        listOf("-journal", "-wal", "-shm").forEach { File(file.path + it).delete() }
    }

    /**
     * Writes a consistent copy of [db] to [target], a new file, at the database's current
     * version. Sqlite makes the copy in one read, so writes made meanwhile are not half in it.
     */
    fun writeCopy(db: SQLiteDatabase, target: File) {
        db.execSQL("VACUUM INTO ?", arrayOf<Any>(target.path))
    }
}
