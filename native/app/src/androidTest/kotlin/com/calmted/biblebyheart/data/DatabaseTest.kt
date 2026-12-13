package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.data.MigrationHarness.migrateOneStep
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.openAt
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.data.MigrationHarness.tables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class DatabaseTest {
    private val schema = Schema(
        listOf(
            Migration("CREATE TABLE passages (id TEXT PRIMARY KEY, address TEXT NOT NULL)"),
            Migration("CREATE TABLE tags (id TEXT PRIMARY KEY, name TEXT NOT NULL)"),
            Migration(
                "ALTER TABLE passages ADD COLUMN level INTEGER NOT NULL DEFAULT 10",
                "CREATE INDEX passages_level ON passages (level)",
            ),
        ),
    )

    @Test
    fun freshFileRunsEveryMigrationAndRecordsTheVersion() {
        Database.open(newFile("fresh"), schema).use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf("passages", "tags"), tables(db))
            assertEquals(
                listOf(listOf("passages_level")),
                rows(db, "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'passages_level'"),
            )
        }
    }

    @Test
    fun reopeningRunsNothingAndKeepsTheRecords() {
        val file = newFile("reopen")
        Database.open(file, schema).use { it.execSQL("INSERT INTO tags VALUES ('t1', 'Psalms')") }
        Database.open(file, schema).use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf(listOf("t1", "Psalms")), rows(db, "SELECT id, name FROM tags"))
        }
    }

    @Test
    fun upgradeKeepsTheRecordsAndRunsOnlyTheLaterMigrations() {
        val file = newFile("upgrade")
        openAt(file, schema, 1).use { db ->
            assertEquals(1, db.version)
            assertEquals(listOf("passages"), tables(db))
            db.execSQL("INSERT INTO passages VALUES ('p1', 'John 3:16')")
        }
        Database.open(file, schema).use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf(listOf("p1", "John 3:16", "10")), rows(db, "SELECT id, address, level FROM passages"))
        }
    }

    @Test
    fun oneStepFromTheHarnessSeesTheSeededRecords() {
        migrateOneStep(newFile("step"), schema, from = 2) { db ->
            db.execSQL("INSERT INTO passages VALUES ('p1', 'Psalm 23:1')")
        }.use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf(listOf("p1", "10")), rows(db, "SELECT id, level FROM passages"))
        }
    }

    @Test
    fun failedMigrationLeavesTheLastFinishedVersionWhole() {
        val file = newFile("failed")
        val broken = Schema(
            schema.migrations.take(1) + Migration(
                "CREATE TABLE tags (id TEXT PRIMARY KEY)",
                "INSERT INTO no_such_table VALUES (1)",
            ),
        )
        openAt(file, broken, 1).use { it.execSQL("INSERT INTO passages VALUES ('p1', 'John 1:1')") }

        val error = runCatching { Database.open(file, broken) }.exceptionOrNull()
        assertTrue("the failure is thrown, got $error", error != null)

        openAt(file, broken, 1).use { db ->
            assertEquals(1, db.version)
            assertEquals(listOf("passages"), tables(db))
            assertEquals(listOf(listOf("p1")), rows(db, "SELECT id FROM passages"))
        }
        Database.open(file, schema).use { db -> assertEquals(3, db.version) }
    }

    @Test
    fun upgradeKeepsACopyOfTheOlderVersionBeforeMigrating() {
        val file = newFile("snapshot")
        openAt(file, schema, 1).use { it.execSQL("INSERT INTO passages VALUES ('p1', 'John 3:16')") }
        Database.open(file, schema).use { db -> assertEquals(3, db.version) }

        SQLiteDatabase.openDatabase(Database.snapshotFile(file).path, null, SQLiteDatabase.OPEN_READONLY).use { copy ->
            assertEquals(1, copy.version)
            assertEquals(listOf(listOf("p1", "John 3:16")), rows(copy, "SELECT id, address FROM passages"))
        }
    }

    @Test
    fun freshInstallAndPlainReopenKeepNoCopy() {
        val file = newFile("no-copy")
        Database.open(file, schema).use { it.execSQL("INSERT INTO tags VALUES ('t1', 'Peace')") }
        Database.open(file, schema).close()
        assertFalse(Database.snapshotFile(file).exists())
    }

    @Test
    fun aCopyThatCannotBeKeptStopsTheMigration() {
        val file = newFile("blocked-copy")
        openAt(file, schema, 1).use { it.execSQL("INSERT INTO passages VALUES ('p1', 'John 1:1')") }
        // A folder where the copy goes: the copy cannot replace it, so no migration may run.
        val blocked = Database.snapshotFile(file).apply {
            mkdirs()
            File(this, "held").writeText("kept")
        }
        try {
            val error = runCatching { Database.open(file, schema) }.exceptionOrNull()
            assertTrue("the failure is thrown, got $error", error is IOException)
        } finally {
            blocked.deleteRecursively()
        }
        openAt(file, schema, 1).use { db ->
            assertEquals(1, db.version)
            assertEquals(listOf("passages"), tables(db))
            assertEquals(listOf(listOf("p1")), rows(db, "SELECT id FROM passages"))
        }
    }

    @Test
    fun newerDatabaseIsRefusedAndLeftUntouched() {
        val file = newFile("newer")
        Database.open(file, schema).use { it.execSQL("INSERT INTO tags VALUES ('t1', 'Hope')") }

        val error = runCatching { openAt(file, schema, 2) }.exceptionOrNull()
        assertTrue("refused as newer, got $error", error is NewerDatabaseException)

        Database.open(file, schema).use { db ->
            assertEquals(3, db.version)
            assertEquals(listOf(listOf("t1", "Hope")), rows(db, "SELECT id, name FROM tags"))
        }
    }

    @Test
    fun missingFolderIsCreated() {
        val folder = File(newFile("folder").parentFile, "test-new-folder")
        folder.deleteRecursively()
        Database.open(File(folder, "app.db"), schema).use { db -> assertEquals(3, db.version) }
        folder.deleteRecursively()
    }

    @Test
    fun theFileHoldsOnlyTablesTheMigrationsMade() {
        Database.open(newFile("own-tables"), Schema(emptyList())).use { db ->
            assertEquals(0, db.version)
            assertEquals(emptyList<String>(), tables(db))
        }
    }
}
