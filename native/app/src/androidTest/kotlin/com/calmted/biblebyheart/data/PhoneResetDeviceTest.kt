package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteDatabase
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import java.time.ZoneOffset
import org.junit.Test
import java.io.File
import java.util.concurrent.Executor

/** The developer group's removals: every passage, the whole history, or everything. */
class PhoneResetDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun passage(id: String) = Passage(
        id = id,
        updatedAt = 1L,
        createdAt = 1L,
        translationId = "ukr-turk",
        address = Address(42, 3, 16),
        text = "Бо так полюбив Бог світ",
    )

    private fun test(id: String, passageId: String) = HistoryEntry(
        id, AT, "s-$id", passageId, TestLevel.L10, listOf(TestTry(AT - 1_000, AT)), TestQuestion(), 0,
    )

    private fun storageOver(file: File) = Storage(file, inline) { AT }

    private fun <T> read(storage: Storage, work: (Storage.Parts) -> T): T {
        var result: Result<T>? = null
        storage.run(work) { result = it }
        return result!!.getOrThrow()
    }

    private fun done(start: (onResult: (Result<Unit>) -> Unit) -> Unit): Result<Unit> {
        var result: Result<Unit>? = null
        start { result = it }
        return result!!
    }

    /** A storage holding two passages, a test of each, and developer mode on. */
    private fun filled(name: String): Pair<File, Storage> {
        val file = newFile(name)
        val storage = storageOver(file)
        read(storage) { parts ->
            parts.passages.save(passage("p1"))
            parts.passages.save(passage("p2"))
            parts.history.append(test("t1", "p1"))
            parts.history.append(test("t2", "p2"))
            parts.settings.save(Settings(developerMode = true))
        }
        return file to storage
    }

    @Test
    fun removingPassagesDeletesEveryOneAndKeepsTheirHistory() {
        val (_, storage) = filled("reset-passages")

        assertTrue(done(storage::removePassages).isSuccess)

        assertTrue(read(storage) { it.passages.all() }.isEmpty())
        assertEquals(listOf("p1", "p2"), read(storage) { it.passages.allWithDeleted().map { p -> p.id } })
        assertEquals(listOf("t1", "t2"), read(storage) { it.history.all().map { t -> t.id } })
    }

    @Test
    fun removingHistoryEmptiesItAndWhatIsCountedFromItAndKeepsTheRest() {
        val (file, storage) = filled("reset-history")
        assertFalse(read(storage) { it.history.lastTrained(ZoneOffset.UTC) }.isEmpty())

        assertTrue(done(storage::removeHistory).isSuccess)

        assertTrue(read(storage) { it.history.all() }.isEmpty())
        assertTrue(read(storage) { it.history.lastTrained(ZoneOffset.UTC) }.isEmpty())
        assertEquals(listOf("p1", "p2"), read(storage) { it.passages.all().map { p -> p.id } })
        assertTrue(read(storage) { it.settings.read().developerMode })
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            listOf("history_days", "history_day_sessions", "history_latest").forEach { table ->
                assertEquals(table, listOf(listOf("0")), rows(db, "SELECT count(*) FROM $table"))
            }
        }
        // The history is guarded again: a test kept after the removal cannot be deleted.
        read(storage) { it.history.append(test("t3", "p1")) }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            assertThrows(Exception::class.java) { db.execSQL("DELETE FROM history") }
        }
    }

    @Test
    fun wipingLeavesANewStateThatKeepsOnlyWhenTheOldAppWasMoved() {
        val (_, storage) = filled("reset-all")
        read(storage) { it.device.setOldAppMovedAt(AT - 5) }

        assertTrue(done { storage.wipe(Storage.SETTINGS_TAG, it) }.isSuccess)

        assertTrue(read(storage) { it.passages.allWithDeleted() }.isEmpty())
        assertTrue(read(storage) { it.history.all() }.isEmpty())
        assertFalse(read(storage) { it.settings.read().developerMode })
        assertEquals(AT - 5, read(storage) { it.device.oldAppMovedAt() })
    }

    @Test
    fun wipingAPhoneThatNeverMovedTheOldAppKeepsNothing() {
        val (_, storage) = filled("reset-all-unmoved")

        assertTrue(done { storage.wipe(Storage.SETTINGS_TAG, it) }.isSuccess)

        assertNull(read(storage) { it.device.oldAppMovedAt() })
    }

    private companion object {
        const val AT = 1_700_000_000_000L
    }
}
