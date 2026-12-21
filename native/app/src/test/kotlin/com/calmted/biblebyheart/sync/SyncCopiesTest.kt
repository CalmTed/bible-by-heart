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
    fun theHistorysPagesGoInOneByOneAndTheLastChecksTheSumOfThemAll() {
        fun test(id: String) = SyncRecord(SyncPart.HISTORY, com.calmted.biblebyheart.json.JsonObject(mapOf("id" to JsonString(id))))
        val first = SyncAnswer.Newer(1, 1, listOf(SyncNumbered(1, SyncChange("a", test("h1")))), null)
        val firstJoined = SyncCopies(SyncLog.HISTORY).joined(listOf(first), listOf(test("mine")), 0)
        assertEquals(listOf(test("h1")), firstJoined?.written)
        assertEquals(1L, firstJoined?.copies?.after)
        assertEquals(SyncStart.FIRST_SYNC, firstJoined?.copies?.start)

        val copies = firstJoined?.copies ?: return
        val sum = SyncSum.of(SyncLog.HISTORY, listOf(SyncSumLine(SyncPart.HISTORY, "h1", "a"), SyncSumLine(SyncPart.HISTORY, "h2", "b")))
        val last = SyncAnswer.Newer(2, 0, listOf(SyncNumbered(2, SyncChange("b", test("h2")))), sum)
        assertNull(copies.joined(listOf(last.copy(sum = "0".repeat(64))), emptyList(), 0))
        val lastJoined = copies.joined(listOf(last), listOf(test("h2")), 0)
        assertEquals(emptyList<SyncRecord>(), lastJoined?.written)
        assertEquals(sum, lastJoined?.copies?.sum)
        assertEquals(SyncStart.AGAIN, lastJoined?.copies?.start)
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

    @Test
    fun aRecordWhoseCopyOnlyANewerAppReadsIsNeverSentOverIt() {
        val newer = SyncCases.mode("m", updatedAt = 200).with("order", JsonString("by-mood"))
        val copies = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("m", newer)), 1)
        assertEquals(listOf(tag), copies.toSend(listOf(SyncCases.mode("m", updatedAt = 300), tag)))
    }

    @Test
    fun aRecordThatWaitedForItsCopyNeverWinsItsOldMembersBack() {
        val waiting = SyncCases.mode("m", updatedAt = 200).with("name", JsonString("Ours")).with("order", JsonString("by-mood"))
        val copies = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("a", waiting)), 1)
        val mine = SyncCases.mode("m", updatedAt = 199)
        val theirs = waiting.with("order", JsonString("oldest-trained")).with("enabled", com.calmted.biblebyheart.json.JsonBoolean(false)).withUpdatedAt(300)
        val page = SyncAnswer.Newer(2, 0, listOf(SyncNumbered(2, SyncChange("b", theirs))), null)
        val sum = SyncCopies(SyncLog.RECORDS).taken(listOf(SyncChange("b", theirs)), 2).sum
        val joined = copies.joined(listOf(page.copy(sum = sum)), listOf(mine), 400)

        assertEquals(listOf(theirs), joined?.written)
    }
}
