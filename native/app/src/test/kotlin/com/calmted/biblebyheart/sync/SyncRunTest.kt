package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** One run of a phone over the sync call: its asks, what it keeps and where it stops. */
class SyncRunTest {
    /** A phone of tags alone, its records and copies in memory. */
    private class TagPhone(val tags: MutableMap<SyncKey, SyncRecord>) : SyncPhone {
        var copies = SyncLog.entries.associateWith { SyncCopies(it) }

        override fun read(log: SyncLog) = SyncSide(copies.getValue(log), if (log == SyncLog.RECORDS) tags.values.toList() else emptyList())

        override fun keep(before: SyncCopies, after: SyncCopies) {
            copies = copies + (after.log to after)
        }

        override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? =
            before.joined(pages, read(before.log).records, now)?.also { joined ->
                joined.written.forEach { tags[it.key] = it }
                copies = copies + (before.log to joined.copies)
            }
    }

    private fun tags(count: Int, nameLength: Int) = (0 until count)
        .map { SyncCases.tag("t$it", "$it-" + "x".repeat(nameLength)) }
        .associateByTo(LinkedHashMap()) { it.key }

    @Test
    fun aLargeLogIsSentInAsksWithinTheServersLimits() {
        val server = FakeSyncServer()
        val asks = mutableListOf<SyncAsk>()
        val phone = TagPhone(tags(count = 450, nameLength = 1500))
        val outcome = SyncRun(phone, { ask -> asks += ask; AccountResult.Done(server.exchange(ask)) }).run()

        assertEquals(AccountResult.Done(false), outcome)
        assertEquals(450, server.records(SyncLog.RECORDS).size)
        val sending = asks.filter { it.changes.isNotEmpty() }
        assertTrue("${sending.size} asks", sending.size >= 3)
        sending.forEach { ask ->
            assertTrue(ask.changes.size <= 200)
            assertTrue(Json.encode(SyncWire.ask(ask)).toByteArray().size <= 256 * 1024)
        }
    }

    @Test
    fun theHistorysPagesSayHowManyOfItsChangesAreStillToCome() {
        val phone = TagPhone(LinkedHashMap())
        val pages = ArrayDeque(listOf(4L, 2L, 0L))
        val heard = mutableListOf<Long>()
        val outcome = SyncRun(phone, { ask ->
            AccountResult.Done(
                if (ask.log == SyncLog.RECORDS || pages.isEmpty()) {
                    SyncAnswer.Taken(ask.after)
                } else {
                    val left = pages.removeFirst()
                    SyncAnswer.Newer(10 - left, left, emptyList(), if (left == 0L) SyncCopies(SyncLog.HISTORY).sum else null)
                },
            )
        }, onHistoryLeft = { heard += it }).run()

        assertEquals(AccountResult.Done(false), outcome)
        assertEquals(listOf(4L, 2L, 0L), heard)
    }

    /** A phone that gets the account's tests, writing each join on its own. */
    private class HistoryPhone : SyncPhone {
        val tests = LinkedHashMap<SyncKey, SyncRecord>()
        var copies = SyncLog.entries.associateWith { SyncCopies(it) }
        val pagesPerJoin = mutableListOf<Int>()

        override fun read(log: SyncLog) = SyncSide(copies.getValue(log), if (log == SyncLog.HISTORY) tests.values.toList() else emptyList())

        override fun keep(before: SyncCopies, after: SyncCopies) {
            copies = copies + (after.log to after)
        }

        override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? {
            if (before.log == SyncLog.HISTORY) pagesPerJoin += pages.size
            return before.joined(pages, read(before.log).records, now)?.also { joined ->
                joined.written.forEach { tests[it.key] = it }
                copies = copies + (before.log to joined.copies)
            }
        }
    }

    @Test
    fun theHistoryIsWrittenPageByPageAndWhatCameStaysWhenTheNetworkGoes() {
        val server = FakeSyncServer(pageSize = 2)
        val first = TestPhone(count = 9)
        SyncRun(first, { AccountResult.Done(server.exchange(it)) }).run()
        val second = HistoryPhone()
        var asks = 0
        var told = 0
        val cut = SyncRun(second, { ask ->
            if (ask.log == SyncLog.HISTORY && ++asks > 3) AccountResult.Unavailable("offline") else AccountResult.Done(server.exchange(ask))
        }, onWritten = { told++ }).run()

        assertTrue("$cut", cut is AccountResult.Unavailable)
        assertEquals(6, second.tests.size)
        assertEquals(1, told)
        assertEquals(6L, second.copies.getValue(SyncLog.HISTORY).after)
        assertEquals(AccountResult.Done(true), SyncRun(second, { AccountResult.Done(server.exchange(it)) }).run())
        assertEquals(server.records(SyncLog.HISTORY).keys, second.tests.keys)
        assertEquals(listOf(1), second.pagesPerJoin.distinct())
    }

    @Test
    fun aRefusalStopsTheRunAndNothingOfItIsKept() {
        val phone = TagPhone(tags(count = 3, nameLength = 5))
        val outcome = SyncRun(phone, { AccountResult.Refused(503, "sync is off") }).run()

        assertEquals(AccountResult.Refused(503, "sync is off"), outcome)
        assertEquals(SyncLog.entries.associateWith { SyncCopies(it) }, phone.copies)
    }

    @Test
    fun aSecondPhoneGetsWhatTheFirstSentAndSaysItWroteIt() {
        val server = FakeSyncServer(pageSize = 2)
        val first = TagPhone(tags(count = 5, nameLength = 5))
        SyncRun(first, { AccountResult.Done(server.exchange(it)) }).run()
        val second = TagPhone(LinkedHashMap())

        assertEquals(AccountResult.Done(true), SyncRun(second, { AccountResult.Done(server.exchange(it)) }).run())
        assertEquals(first.tags, second.tags)
        assertEquals(AccountResult.Done(false), SyncRun(second, { AccountResult.Done(server.exchange(it)) }).run())
    }

    @Test
    fun aServerThatKeepsAskingToStartOverEndsTheRun() {
        val phone = TagPhone(tags(count = 1, nameLength = 5))
        val outcome = SyncRun(phone, { AccountResult.Done(SyncAnswer.StartOver) }).run()

        assertTrue("$outcome", outcome is AccountResult.Unavailable)
    }

    /** A phone of tests alone, counting how often it is read. */
    private class TestPhone(count: Int) : SyncPhone {
        val tests = (0 until count).map { SyncRecord(SyncPart.HISTORY, JsonObject(mapOf("id" to JsonString("t$it")))) }
        var copies = SyncLog.entries.associateWith { SyncCopies(it) }
        var historyReads = 0

        override fun read(log: SyncLog): SyncSide {
            if (log == SyncLog.HISTORY) historyReads++
            return SyncSide(copies.getValue(log), if (log == SyncLog.HISTORY) tests else emptyList())
        }

        override fun keep(before: SyncCopies, after: SyncCopies) {
            copies = copies + (after.log to after)
        }

        override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? = null
    }

    @Test
    fun aLongHistoryIsReadOnceAndSentInAsksOfTwoHundred() {
        val server = FakeSyncServer()
        val phone = TestPhone(count = 1000)
        val outcome = SyncRun(phone, { AccountResult.Done(server.exchange(it)) }).run()

        assertEquals(AccountResult.Done(false), outcome)
        assertEquals(1000, server.records(SyncLog.HISTORY).size)
        assertEquals(1, phone.historyReads)
    }
}
