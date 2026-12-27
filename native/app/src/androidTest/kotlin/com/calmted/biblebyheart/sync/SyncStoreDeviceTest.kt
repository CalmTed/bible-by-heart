package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.AppSchema
import com.calmted.biblebyheart.data.Database
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.MigrationHarness.rows
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** The synced copies kept between syncs, on the phone's own sqlite. */
class SyncStoreDeviceTest {
    private fun record(part: SyncPart, json: String) = SyncRecord(part, Json.decode(json) as JsonObject)

    private val tag = record(SyncPart.TAGS, """{"id":"t1","updatedAt":5,"gone":null,"name":"Hope","fromANewerApp":true}""")
    private val setting = record(SyncPart.SETTINGS, """{"id":"level-target","updatedAt":6,"gone":null,"value":"words"}""")
    private val test = SyncForm.test(
        HistoryEntry(
            id = "old-5-10", createdAt = 5, sessionId = "s", passageId = "p1", level = TestLevel.L10, tries = listOf(TestTry(4, 5)),
            question = TestQuestion(), errorCount = 0,
        ),
    )

    private fun store(name: String) = Database.open(newFile(name), AppSchema.schema).let { it to SyncStore(it) }

    @Test
    fun whatThePhoneKnowsOfEachLogIsReadBackAsItWasWritten() {
        val (db, store) = store("sync-store-both")
        db.use {
            val records = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m1", tag), SyncChange("m2", setting)), upTo = 12)
            store.write("a1", SyncCopies(SyncLog.RECORDS), records)
            val history = SyncCopies(SyncLog.HISTORY).taken(listOf(SyncChange("m3", test)), upTo = 4)
            store.write("a1", SyncCopies(SyncLog.HISTORY), history)

            assertEquals(records, store.read(SyncLog.RECORDS, "a1"))
            val readHistory = store.read(SyncLog.HISTORY, "a1")
            assertEquals(4L, readHistory.after)
            assertEquals(SyncStart.AGAIN, readHistory.start)
            // A test's copy is its id alone; its sum is the same.
            assertEquals(setOf(test.key), readHistory.copies.keys)
            assertEquals(history.sum, readHistory.sum)
            assertEquals(listOf(listOf("history", "old-5-10", "m3", null)), rows(db, "SELECT * FROM sync_copies WHERE part = 'history'"))
        }
    }

    @Test
    fun onlyTheCopiesThatChangedAreWrittenAndTheOthersStay() {
        val (db, store) = store("sync-store-changed")
        db.use {
            val first = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m1", tag), SyncChange("m2", setting)), upTo = 2)
            store.write("a1", SyncCopies(SyncLog.RECORDS), first)
            val read = store.read(SyncLog.RECORDS, "a1")
            val renamed = tag.with("name", com.calmted.biblebyheart.json.JsonString("Faith"))
            val second = read.taken(listOf(SyncChange("m4", renamed)), upTo = 3)
            // A stale copy the store must not touch: it was not changed between read and write.
            db.execSQL("UPDATE sync_copies SET mark = 'kept' WHERE id = 'level-target'")
            store.write("a1", read, second)
            assertEquals(
                listOf(listOf("level-target", "kept"), listOf("t1", "m4")),
                rows(db, "SELECT id, mark FROM sync_copies ORDER BY id"),
            )
            assertEquals(3L, store.read(SyncLog.RECORDS, "a1").after)
        }
    }

    @Test
    fun anotherAccountsCopiesAreNeverTakenForThisOnes() {
        val (db, store) = store("sync-store-account")
        db.use {
            store.write("a1", SyncCopies(SyncLog.RECORDS), SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m1", tag)), upTo = 2))
            assertEquals(SyncCopies(SyncLog.RECORDS), store.read(SyncLog.RECORDS, "a2"))
            val theirs = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m2", setting)), upTo = 1)
            store.write("a2", store.read(SyncLog.RECORDS, "a2"), theirs)
            assertEquals(theirs, store.read(SyncLog.RECORDS, "a2"))
            assertEquals(SyncCopies(SyncLog.RECORDS), store.read(SyncLog.RECORDS, "a1"))
        }
    }

    @Test
    fun startingOverForgetsTheNumberAndTheCopiesOfThatLogAlone() {
        val (db, store) = store("sync-store-over")
        db.use {
            val records = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m1", tag)), upTo = 2)
            store.write("a1", SyncCopies(SyncLog.RECORDS), records)
            val history = SyncCopies(SyncLog.HISTORY).taken(listOf(SyncChange("m3", test)), upTo = 4)
            store.write("a1", SyncCopies(SyncLog.HISTORY), history)
            store.write("a1", records, records.startOver())
            assertEquals(SyncCopies(SyncLog.RECORDS, start = SyncStart.AGAIN), store.read(SyncLog.RECORDS, "a1"))
            assertEquals(setOf(test.key), store.read(SyncLog.HISTORY, "a1").copies.keys)
        }
    }
}
