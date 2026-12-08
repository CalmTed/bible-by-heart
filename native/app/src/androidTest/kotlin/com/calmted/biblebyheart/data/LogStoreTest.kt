package com.calmted.biblebyheart.data

import android.database.sqlite.SQLiteConstraintException
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The device log on the phone's own sqlite: entries come back newest first, and only the newest are kept. */
class LogStoreTest {
    private fun entry(n: Int, kind: LogKind = LogKind.EVENT) = LogEntry(
        id = "e$n",
        createdAt = n.toLong(),
        kind = kind,
        tag = "training",
        message = "step $n",
    )

    @Test
    fun entriesReadBackNewestFirstWithTheirKind() {
        Database.open(newFile("log-read"), AppSchema.schema).use { db ->
            val log = Storage.Parts(db) { 0L }.log
            log.append(entry(1))
            log.append(entry(2, LogKind.ERROR))
            assertEquals(
                listOf(entry(2, LogKind.ERROR), entry(1)),
                log.newest(),
            )
        }
    }

    @Test
    fun onlyTheNewestKeptEntriesStayWhenMoreAreAppended() {
        Database.open(newFile("log-trim"), AppSchema.schema).use { db ->
            val log = Storage.Parts(db) { 0L }.log
            val total = LogStore.KEPT + 3
            for (n in 1..total) log.append(entry(n))
            val kept = log.newest()
            assertEquals(LogStore.KEPT, kept.size)
            assertEquals(entry(total), kept.first())
            assertEquals(entry(4), kept.last())
            assertEquals(
                listOf(listOf(LogStore.KEPT.toString())),
                rows(db, "SELECT COUNT(*) FROM app_log"),
            )
        }
    }

    @Test
    fun clearDropsEveryEntry() {
        Database.open(newFile("log-clear"), AppSchema.schema).use { db ->
            val log = Storage.Parts(db) { 0L }.log
            log.append(entry(1))
            log.append(entry(2, LogKind.ERROR))
            log.clear()
            assertEquals(emptyList<LogEntry>(), log.newest())
        }
    }

    @Test
    fun anUnknownKindIsRefusedByTheTable() {
        Database.open(newFile("log-kind"), AppSchema.schema).use { db ->
            assertThrows(SQLiteConstraintException::class.java) {
                db.execSQL("INSERT INTO app_log VALUES ('x', 1, 'WARNING', 'tag', 'message')")
            }
        }
    }
}
