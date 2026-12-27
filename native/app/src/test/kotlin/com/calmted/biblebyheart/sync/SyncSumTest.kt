package com.calmted.biblebyheart.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SyncSumTest {
    private val tag = SyncSumLine(SyncPart.TAGS, "t1", "m1")
    private val passage = SyncSumLine(SyncPart.PASSAGES, "p1", "m2")

    @Test
    fun anEmptyLogSumsAsTheEmptyText() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", SyncSum.of(SyncLog.RECORDS, emptyList()))
    }

    @Test
    fun theOrderOfTheRecordsDoesNotMatter() {
        assertEquals(SyncSum.of(SyncLog.RECORDS, listOf(tag, passage)), SyncSum.of(SyncLog.RECORDS, listOf(passage, tag)))
    }

    @Test
    fun aNewMarkChangesTheSumOfRecordsButNotOfHistory() {
        val remarked = tag.copy(mark = "m9")
        assertNotEquals(SyncSum.of(SyncLog.RECORDS, listOf(tag)), SyncSum.of(SyncLog.RECORDS, listOf(remarked)))
        val test = SyncSumLine(SyncPart.HISTORY, "h1", "a")
        assertEquals(SyncSum.of(SyncLog.HISTORY, listOf(test)), SyncSum.of(SyncLog.HISTORY, listOf(test.copy(mark = "b"))))
    }

    @Test
    fun theSameIdInAnotherPartIsAnotherRecord() {
        val sameId = SyncSumLine(SyncPart.PASSAGES, "t1", "m1")
        assertNotEquals(SyncSum.of(SyncLog.RECORDS, listOf(tag)), SyncSum.of(SyncLog.RECORDS, listOf(sameId)))
    }
}
