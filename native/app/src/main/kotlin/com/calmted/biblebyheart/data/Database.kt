package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * Opens a sqlite database file and brings it up to a [Schema]. The schema version is stored in
 * the file's own `user_version` header. Disk work: call it on the [TaskExecutor], never on the
 * main thread.
 */
object Database {
    /**
     * Opens [file], creating it when missing, and runs the migrations it still needs. Each
     * migration runs in its own transaction together with the version it sets, so a failure or
     * a killed process leaves the file at the last version that finished, and the next open
     * continues from there. On a failure the file is closed and the error is thrown.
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
            for ((version, migration) in schema.pendingFrom(db.version)) {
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
}
