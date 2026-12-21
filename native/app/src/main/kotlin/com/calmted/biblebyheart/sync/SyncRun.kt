package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.account.AccountResult
import com.calmted.biblebyheart.json.Json
import java.util.UUID

/**
 * One sync of the phone with its account: the records log, then the history, each until nothing is
 * left to send. The phone's disk is touched only through [phone], whose every call is short, so the
 * calls of [exchange] never wait inside the storage's lock. Blocking: run it on a worker. As the
 * history's pages come, [onHistoryLeft] hears how many of its changes are still to come, on the worker.
 */
class SyncRun(
    private val phone: SyncPhone,
    private val exchange: (SyncAsk) -> AccountResult<SyncAnswer>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newMark: () -> String = { UUID.randomUUID().toString() },
    private val changesPerAsk: Int = CHANGES_PER_ASK,
    private val onHistoryLeft: (Long) -> Unit = {},
) {
    /** Done with whether any record was written on the phone; else why it stopped, with nothing half written. */
    fun run(): AccountResult<Boolean> {
        var wrote = false
        for (log in SyncLog.entries) {
            when (val outcome = runLog(log)) {
                is AccountResult.Done -> wrote = wrote || outcome.value
                is AccountResult.Refused -> return outcome
                is AccountResult.Unavailable -> return outcome
            }
        }
        return AccountResult.Done(wrote)
    }

    private fun runLog(log: SyncLog): AccountResult<Boolean> {
        var startOvers = 0
        var side = phone.read(log)
        var wrote = side.wrote
        var pending = side.copies.toSend(side.records)
        repeat(MAX_ASKS) {
            val changes = batch(pending).map { SyncChange(newMark(), it) }
            val known = side.copies
            when (val answer = exchange(known.ask(changes))) {
                is AccountResult.Refused -> return answer
                is AccountResult.Unavailable -> return answer
                is AccountResult.Done -> when (val result = answer.value) {
                    is SyncAnswer.Taken -> {
                        val after = known.taken(changes, result.upTo)
                        phone.keep(known, after)
                        if (log == SyncLog.HISTORY) {
                            // Tests are only ever added: what was sent leaves the front, and a test
                            // added meanwhile goes with the next run, so years of them are read once.
                            side = SyncSide(after, side.records)
                            pending = pending.drop(changes.size)
                        } else {
                            side = phone.read(log)
                            wrote = wrote || side.wrote
                            pending = side.copies.toSend(side.records)
                        }
                        if (pending.isEmpty()) return AccountResult.Done(wrote)
                    }
                    SyncAnswer.StartOver -> {
                        if (++startOvers > MAX_START_OVERS) return AccountResult.Unavailable("the ${log.code} log kept starting over")
                        phone.keep(known, known.startOver())
                        side = phone.read(log)
                        wrote = wrote || side.wrote
                        pending = side.copies.toSend(side.records)
                    }
                    is SyncAnswer.Newer -> {
                        val pages = when (val rest = pages(log, known, result)) {
                            is AccountResult.Done -> rest.value
                            is AccountResult.Refused -> return rest
                            is AccountResult.Unavailable -> return rest
                        }
                        val joined = phone.join(known, pages, clock())
                        if (joined == null) {
                            if (++startOvers > MAX_START_OVERS) return AccountResult.Unavailable("the ${log.code} log's sum kept differing")
                            phone.keep(known, known.startOver())
                        } else {
                            wrote = wrote || joined.written.isNotEmpty()
                        }
                        side = phone.read(log)
                        wrote = wrote || side.wrote
                        pending = side.copies.toSend(side.records)
                    }
                }
            }
        }
        return AccountResult.Unavailable("the ${log.code} log never settled")
    }

    /** Every page of newer changes of [log], from [first] on. */
    private fun pages(log: SyncLog, known: SyncCopies, first: SyncAnswer.Newer): AccountResult<List<SyncAnswer.Newer>> {
        val pages = mutableListOf(first)
        while (pages.last().left > 0) {
            if (log == SyncLog.HISTORY) onHistoryLeft(pages.last().left)
            when (val next = exchange(known.askPage(pages.last().upTo))) {
                is AccountResult.Refused -> return next
                is AccountResult.Unavailable -> return next
                is AccountResult.Done -> pages += next.value as? SyncAnswer.Newer
                    ?: return AccountResult.Unavailable("a page of newer changes did not come")
            }
        }
        return AccountResult.Done(pages)
    }

    /** As many of [records], from the first, as one ask may carry. */
    private fun batch(records: List<SyncRecord>): List<SyncRecord> {
        var bytes = 0
        val batch = ArrayList<SyncRecord>()
        for (record in records) {
            val size = Json.encode(record.json).toByteArray(Charsets.UTF_8).size + CHANGE_BYTES
            if (batch.size == changesPerAsk || (batch.isNotEmpty() && bytes + size > ASK_BYTES)) break
            batch += record
            bytes += size
        }
        return batch
    }

    companion object {
        /** The server's own limits on one ask, with room for what wraps the changes. */
        const val CHANGES_PER_ASK = 200
        const val ASK_BYTES = 240 * 1024

        /** What a change adds around its record: its part and mark. */
        private const val CHANGE_BYTES = 80

        /** Far above what a log of the largest account needs. */
        private const val MAX_ASKS = 2000
        private const val MAX_START_OVERS = 3
    }
}
