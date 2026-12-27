package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.openAt
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.sync.SyncChange
import com.calmted.biblebyheart.sync.SyncChoice
import com.calmted.biblebyheart.sync.SyncCopies
import com.calmted.biblebyheart.sync.SyncLog
import com.calmted.biblebyheart.sync.SyncPart
import com.calmted.biblebyheart.sync.SyncRecord
import com.calmted.biblebyheart.sync.SyncStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executor

/** Restoring a backup file over the state, on the phone's own sqlite. */
class StorageRestoreDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun passage(id: String, text: String) = Passage(
        id = id,
        updatedAt = 1L,
        createdAt = 1L,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = text,
    )

    /** A storage over [file] whose work runs at once, on this thread. */
    private fun storageOver(file: File) = Storage(file, inline) { 1L }

    private fun <T> read(storage: Storage, work: (Storage.Parts) -> T): T {
        var result: Result<T>? = null
        storage.run(work) { result = it }
        return result!!.getOrThrow()
    }

    private fun restore(storage: Storage, source: File): Result<Unit> {
        var result: Result<Unit>? = null
        storage.restore(source) { result = it }
        return result!!
    }

    private fun texts(storage: Storage): List<Pair<String, String>> =
        read(storage) { parts -> parts.passages.all().map { it.id to it.text } }

    @Test
    fun aRecordWrittenHereIsToldAndWhatASyncOrTheDeviceWritesIsNot() {
        val storage = storageOver(newFile("local-writes"))
        var told = 0
        storage.onLocalWrite = { told++ }
        read(storage) { it.device.setCopyNoteSeenAt(1L) }
        read(storage) { it.passages.all() }
        storage.runHere { it.passages.putSynced(passage("p0", "Псалом 1")) }
        assertEquals(0, told)

        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }
        read(storage) { it.passages.delete("p1") }
        read(storage) { parts -> parts.settings.save(parts.settings.read().copy(haptics = false)) }
        read(storage) { parts -> parts.settings.save(parts.settings.read()) }
        assertEquals(3, told)
    }

    @Test
    fun aBackupAtTheCurrentVersionReplacesTheStateAndKeepsTheStateBefore() {
        val live = newFile("restore-current-live")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        val backup = newFile("restore-current-backup")
        Database.open(backup, AppSchema.schema).use { db ->
            Storage.Parts(db) { 1L }.passages.save(passage("p2", "Псалом 24"))
        }

        assertTrue(restore(storage, backup).isSuccess)

        assertEquals(listOf("p2" to "Псалом 24"), texts(storage))
        SQLiteDatabase.openDatabase(Storage.beforeRestoreFile(live).path, null, SQLiteDatabase.OPEN_READONLY).use { kept ->
            assertEquals(listOf(listOf("p1")), rows(kept, "SELECT id FROM passages"))
        }
    }

    @Test
    fun aBackupNeverBringsASignInNorWhatWasSyncedThePhoneKeepsItsOwnAndStartsOver() {
        val tag = SyncRecord(SyncPart.TAGS, JsonObject(mapOf("id" to JsonString("t1"), "updatedAt" to JsonInteger(1))))
        val synced = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m1", tag)), upTo = 9)
        fun signIn(parts: Storage.Parts, session: String, account: String, choice: SyncChoice, at: Long) {
            parts.device.setAccountSession(session)
            parts.sync.write(account, SyncCopies(SyncLog.RECORDS), synced)
            parts.device.setSyncChoice(choice)
            parts.device.setSyncedAt(at)
        }
        val storage = storageOver(newFile("restore-sync-live"))
        read(storage) { signIn(it, "sealed-phone", "phone-account", SyncChoice.ON, 5L) }
        val backup = newFile("restore-sync-backup")
        Database.open(backup, AppSchema.schema).use { db ->
            signIn(Storage.Parts(db) { 1L }, "sealed-backup", "backup-account", SyncChoice.NOT_NOW, 7L)
        }

        assertTrue(restore(storage, backup).isSuccess)

        read(storage) { parts ->
            assertEquals("sealed-phone", parts.device.accountSession())
            assertEquals(SyncChoice.ON, parts.device.syncChoice())
            assertEquals(5L, parts.device.syncedAt())
            assertEquals(SyncCopies(SyncLog.RECORDS, start = SyncStart.RESTORED_BACKUP), parts.sync.read(SyncLog.RECORDS, "phone-account"))
            assertEquals(mapOf(SyncLog.RECORDS to "phone-account"), parts.sync.accounts())
        }
    }

    @Test
    fun aBackupRestoredOnAPhoneSignedOutStaysSignedOut() {
        val storage = storageOver(newFile("restore-signed-out-live"))
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }
        val backup = newFile("restore-signed-out-backup")
        Database.open(backup, AppSchema.schema).use { db ->
            Storage.Parts(db) { 1L }.device.run {
                setAccountSession("sealed-backup")
                setSyncChoice(SyncChoice.ON)
            }
        }

        assertTrue(restore(storage, backup).isSuccess)

        read(storage) { parts ->
            assertEquals(null, parts.device.accountSession())
            assertEquals(null, parts.device.syncChoice())
            assertEquals(emptyMap<SyncLog, String>(), parts.sync.accounts())
        }
    }

    @Test
    fun aBackupFromAnOlderVersionIsMigratedThroughTheLaterMigrations() {
        val live = newFile("restore-older-live")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        // The oldest version of the schema: only the passages table and its first columns.
        val backup = newFile("restore-older-backup")
        openAt(backup, AppSchema.schema, 1).use { db ->
            db.execSQL(
                "INSERT INTO passages (id, updated_at, created_at, translation_id, book, start_chapter, " +
                    "start_verse, text, level, max_level, level_up_available, repeat_reminder_on, collapsed) " +
                    "VALUES ('p2', 1, 1, 'ukr-turk', 42, 3, 16, 'Бо так полюбив Бог світ', 1, 1, 0, 0, 0)",
            )
        }

        assertTrue(restore(storage, backup).isSuccess)

        assertEquals(listOf("p2" to "Бо так полюбив Бог світ"), texts(storage))
        SQLiteDatabase.openDatabase(live.path, null, SQLiteDatabase.OPEN_READONLY).use { migrated ->
            assertEquals(AppSchema.schema.version, migrated.version)
            assertEquals(listOf(listOf("app_log")), rows(migrated, "SELECT name FROM sqlite_master WHERE name = 'app_log'"))
        }
    }

    @Test
    fun aBackupFromANewerVersionIsRefusedAndTheStateStaysAsItWas() {
        val live = newFile("restore-newer-live")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        val backup = newFile("restore-newer-backup")
        val newer = Schema(AppSchema.schema.migrations + Migration("CREATE TABLE future_part (id TEXT PRIMARY KEY NOT NULL)"))
        Database.open(backup, newer).close()

        val error = restore(storage, backup).exceptionOrNull()
        assertTrue("refused as newer, got $error", error is NewerDatabaseException)
        assertEquals(listOf("p1" to "Псалом 23"), texts(storage))
        assertFalse(Storage.beforeRestoreFile(live).exists())
    }

    @Test
    fun aBackupReplacesALiveDatabaseThatCannotBeOpened() {
        val live = newFile("restore-damaged-live")
        live.writeText("This is not a database. ".repeat(40))
        val storage = storageOver(live)

        val backup = newFile("restore-damaged-backup")
        Database.open(backup, AppSchema.schema).use { db ->
            Storage.Parts(db) { 1L }.passages.save(passage("p2", "Псалом 24"))
        }

        assertTrue(restore(storage, backup).isSuccess)
        assertEquals(listOf("p2" to "Псалом 24"), texts(storage))
    }

    @Test
    fun aFileThatIsNotADatabaseIsRefusedAndTheStateStaysAsItWas() {
        val live = newFile("restore-garbage-live")
        val storage = storageOver(live)
        read(storage) { it.passages.save(passage("p1", "Псалом 23")) }

        val backup = newFile("restore-garbage-backup")
        backup.writeText("This is not a database. ".repeat(40))

        assertTrue(restore(storage, backup).isFailure)
        assertEquals(listOf("p1" to "Псалом 23"), texts(storage))

        backup.writeBytes(ByteArray(0))
        assertTrue(restore(storage, backup).isFailure)
        assertEquals(listOf("p1" to "Псалом 23"), texts(storage))
    }
}
