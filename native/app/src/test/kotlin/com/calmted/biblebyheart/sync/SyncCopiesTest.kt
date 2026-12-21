package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.json.JsonString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCopiesTest {
    private val tag = SyncCases.tag("t-1", "Church")
    private val john = SyncCases.john
    private val setting = SyncCases.setting("appearance", JsonString("dark"))

    @Test
    fun onlyWhatDiffersFromItsCopyIsSentTagsFirst() {
        val copies = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m", john)), 1)
        assertEquals(listOf(tag, setting), copies.toSend(listOf(setting, john.withUpdatedAt(999), tag)))
        assertEquals(listOf(tag, john, setting), SyncCopies(SyncLog.RECORDS).toSend(listOf(setting, john, tag)))
    }

    @Test
    fun aTestIsSentOnce() {
        val test = SyncRecord(SyncPart.HISTORY, com.calmted.biblebyheart.json.JsonObject(mapOf("id" to JsonString("h"))))
        val copies = SyncCopies(SyncLog.HISTORY).taken(listOf(SyncChange("", test)), 1)
        assertTrue(copies.toSend(listOf(test)).isEmpty())
    }

    @Test
    fun recordsWaitUntilTheLastPageHasCome() {
        val first = SyncAnswer.Newer(1, 1, listOf(SyncNumbered(1, SyncChange("a", tag))), null)
        assertNull(SyncCopies(SyncLog.RECORDS).joined(listOf(first), emptyList(), 0))
    }

    @Test
    fun aSumThatDiffersStartsOverHavingWrittenNothing() {
        val page = SyncAnswer.Newer(1, 0, listOf(SyncNumbered(1, SyncChange("a", tag))), "0".repeat(64))
        assertNull(SyncCopies(SyncLog.RECORDS).joined(listOf(page), emptyList(), 0))
    }

    @Test
    fun theLastPageJoinedWritesTheNewAndKeepsTheSum() {
        val changes = listOf(SyncNumbered(1, SyncChange("a", tag)), SyncNumbered(2, SyncChange("b", john)))
        val sum = SyncSum.of(SyncLog.RECORDS, listOf(SyncSumLine(SyncPart.TAGS, "t-1", "a"), SyncSumLine(SyncPart.PASSAGES, "p-john", "b")))
        val pages = listOf(SyncAnswer.Newer(1, 1, changes.take(1), null), SyncAnswer.Newer(2, 0, changes.drop(1), sum))
        val joined = SyncCopies(SyncLog.RECORDS).joined(pages, listOf(john), 0)
        assertEquals(listOf(tag), joined?.written)
        assertEquals(2L, joined?.copies?.after)
        assertEquals(sum, joined?.copies?.sum)
        assertEquals(SyncStart.AGAIN, joined?.copies?.start)
    }

    @Test
    fun startingOverForgetsTheNumberAndTheCopiesButNotTheStart() {
        val restored = SyncCopies(SyncLog.RECORDS, start = SyncStart.RESTORED_BACKUP)
        val over = restored.copy(after = 5, copies = mapOf(tag.key to SyncCopy(tag, "a"))).startOver()
        assertEquals(SyncCopies(SyncLog.RECORDS, start = SyncStart.RESTORED_BACKUP), over)
    }
}
