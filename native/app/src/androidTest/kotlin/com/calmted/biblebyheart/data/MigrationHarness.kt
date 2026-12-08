package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.DeviceTestRunner
import java.io.File

/**
 * Helpers for device tests of a [Schema]: a scratch database file, a database built to an
 * older version, a migration step run over seeded records, and the records read back as plain
 * values to compare.
 */
object MigrationHarness {
    /** A database file that does not exist yet, in the app's cache, with no leftovers. */
    fun newFile(name: String): File {
        val file = File(DeviceTestRunner.appContext.cacheDir, "test-$name.db")
        // Also removes the journal files sqlite keeps next to the database.
        SQLiteDatabase.deleteDatabase(file)
        SQLiteDatabase.deleteDatabase(Database.snapshotFile(file))
        SQLiteDatabase.deleteDatabase(Storage.beforeRestoreFile(file))
        return file
    }

    /** Opens [file] built only up to [version] of [schema], as an older app left it. */
    fun openAt(file: File, schema: Schema, version: Int): SQLiteDatabase =
        Database.open(file, schema.upTo(version))

    /**
     * Builds [file] at [from], lets [seed] write the records an app at that version would
     * have, closes it, and opens it again at the next version, the way an app update does.
     */
    fun migrateOneStep(file: File, schema: Schema, from: Int, seed: (SQLiteDatabase) -> Unit): SQLiteDatabase {
        openAt(file, schema, from).use(seed)
        return openAt(file, schema, from + 1)
    }

    /** Every row of [sql] as its columns' text, in order, so whole results compare with equals. */
    fun rows(db: SQLiteDatabase, sql: String): List<List<String?>> =
        db.rawQuery(sql, null).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add((0 until cursor.columnCount).map { cursor.getString(it) })
                }
            }
        }

    /** The names of the tables in the file, sorted. */
    fun tables(db: SQLiteDatabase): List<String> =
        rows(db, "SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").map { it.single().orEmpty() }
}
