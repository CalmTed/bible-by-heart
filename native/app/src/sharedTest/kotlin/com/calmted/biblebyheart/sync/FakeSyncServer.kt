package com.calmted.biblebyheart.sync

/**
 * The sync call as bbh-api answers it, in memory: two numbered logs, a record keeping only its
 * latest change, pages after a number, and the sum compared before anything is taken.
 */
class FakeSyncServer(private val pageSize: Int = 3) {
    private data class Kept(val number: Long, val mark: String, val record: SyncRecord)

    private class Log(var latest: Long = 0, val kept: LinkedHashMap<SyncKey, Kept> = LinkedHashMap()) {
        fun copy() = Log(latest, LinkedHashMap(kept))
    }

    private var logs = SyncLog.entries.associateWith { Log() }

    fun exchange(ask: SyncAsk): SyncAnswer {
        val log = logs.getValue(ask.log)
        if (ask.after > log.latest) return SyncAnswer.StartOver
        if (ask.after < log.latest) return page(ask.log, log, ask.after)
        if (ask.sum != null && ask.sum != sum(ask.log, log)) return SyncAnswer.StartOver
        var number = log.latest
        for (change in ask.changes) {
            val known = log.kept[change.record.key]
            if (known != null && (ask.log == SyncLog.HISTORY || known.mark == change.mark)) continue
            number += 1
            log.kept.remove(change.record.key)
            log.kept[change.record.key] = Kept(number, change.mark, change.record)
        }
        log.latest = number
        return SyncAnswer.Taken(number)
    }

    /** [record] taken from another phone, a newer app's perhaps, whatever this app makes of it. */
    fun sentByAnother(log: SyncLog, record: SyncRecord) {
        val kept = logs.getValue(log)
        kept.latest += 1
        kept.kept.remove(record.key)
        kept.kept[record.key] = Kept(kept.latest, "another-${kept.latest}", record)
    }

    /** The records the account keeps in [log]. */
    fun records(log: SyncLog): Map<SyncKey, SyncRecord> = logs.getValue(log).kept.mapValues { it.value.record }

    /** The server as it is now, to be put back later. */
    fun backup(): () -> Unit {
        val saved = logs.mapValues { it.value.copy() }
        return { logs = saved.mapValues { it.value.copy() } }
    }

    private fun page(name: SyncLog, log: Log, after: Long): SyncAnswer.Newer {
        val newer = log.kept.values.filter { it.number > after }.sortedBy { it.number }
        val page = newer.take(pageSize)
        val left = (newer.size - page.size).toLong()
        return SyncAnswer.Newer(
            upTo = page.last().number,
            left = left,
            changes = page.map { SyncNumbered(it.number, SyncChange(it.mark, it.record)) },
            sum = if (left == 0L) sum(name, log) else null,
        )
    }

    private fun sum(name: SyncLog, log: Log) =
        SyncSum.of(name, log.kept.values.map { SyncSumLine(it.record.part, it.record.id, it.mark) })
}
