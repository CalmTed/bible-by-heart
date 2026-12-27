package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString

/**
 * The phone's stored records as a [SyncRun] reads and writes them, for the account [account]. Each
 * call is one piece of work under the storage's lock, on the worker the run is on.
 */
class SyncStoredPhone(private val storage: Storage, private val account: String) : SyncPhone {
    override fun read(log: SyncLog): SyncSide = storage.runHere { parts ->
        parts.inTransaction {
            val copies = parts.sync.read(log, account)
            val waited = waited(parts, copies)
            write(parts, waited)
            SyncSide(copies, records(parts, copies), waited.isNotEmpty())
        }
    }

    override fun keep(before: SyncCopies, after: SyncCopies) {
        storage.runHere { parts ->
            parts.inTransaction {
                checkUnmoved(parts, before)
                parts.sync.write(account, before, after)
            }
        }
    }

    override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? {
        if (before.log == SyncLog.HISTORY) return joinTests(before, pages, now)
        return storage.runHere { parts ->
            parts.inTransaction {
                checkUnmoved(parts, before)
                val joined = before.joined(pages, records(parts, before), now) ?: return@inTransaction null
                write(parts, joined.written)
                parts.sync.write(account, before, joined.copies)
                joined.copy(written = joined.written.filter(SyncForm::readable))
            }
        }
    }

    /**
     * A page of the history: joined, the sum of every test checked after the last one, before the
     * storage is held, as it needs none of the phone's tests; then only the page's tests the phone
     * has not got are written, with the page's copies alone.
     */
    private fun joinTests(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? {
        val joined = before.joined(pages, emptyList(), now) ?: return null
        return storage.runHere { parts ->
            parts.inTransaction {
                checkUnmoved(parts, before)
                val stored = parts.history.storedOf(joined.written.map { it.id })
                val written = joined.written.filter { it.id !in stored }
                write(parts, written)
                parts.sync.writeAdded(account, joined.copies, pages.flatMap { page -> page.changes.map { SyncCopy(it.change.record, it.change.mark) } })
                SyncCopies.Joined(joined.copies, written.filter(SyncForm::readable))
            }
        }
    }

    /**
     * Only one run syncs at a time; a restore between its pieces of work is the one thing that moves
     * the copies, and then what the restore wrote stays.
     */
    private fun checkUnmoved(parts: Storage.Parts, before: SyncCopies) =
        check(parts.sync.unmoved(account, before)) { "the ${before.log.code} copies changed during a sync" }

    /**
     * The copies that waited for this app to read them (see [SyncForm.readable]) and that it reads
     * now: a copy with no record of the phone's, or newer than the phone's record, which [write]
     * set just older than the copy when it could not write it. Every change made on the phone is
     * later than the record it changes, so a record changed since is not among them.
     */
    private fun waited(parts: Storage.Parts, copies: SyncCopies): List<SyncRecord> {
        if (copies.log == SyncLog.HISTORY) {
            val waiting = copies.copies.values.map { it.record }.filter { it.json.members.size > 1 }
            if (waiting.isEmpty()) return emptyList()
            val stored = parts.history.ids().toHashSet()
            return waiting.filter { it.id !in stored && SyncForm.readable(it) }
        }
        val mine = records(parts, copies).associateBy { it.key }
        return copies.copies.values.map { it.record }.filter { copy ->
            val own = mine[copy.key]
            (own == null || (own.updatedAt < copy.updatedAt && !own.sameContent(copy))) && SyncForm.readable(copy)
        }
    }

    /**
     * Writes [records] on the phone. One this app cannot read waits as its copy: the phone's own
     * record stays, set just older than it, so the phone never sends it over the copy and an update
     * of the app writes the copy (see [waited]).
     */
    private fun write(parts: Storage.Parts, records: List<SyncRecord>) {
        val passages: Map<String, Passage> by lazy { parts.passages.allWithDeleted().associateBy { it.id } }
        records.forEach { record ->
            if (!SyncForm.readable(record)) return@forEach olderThan(parts, record)
            when (record.part) {
                SyncPart.TAGS -> parts.tags.putSynced(SyncForm.tag(record))
                SyncPart.PASSAGES -> parts.passages.putSynced(SyncForm.passage(record, passages[record.id]))
                SyncPart.TRAIN_MODES -> parts.trainModes.putSynced(SyncForm.trainMode(record))
                SyncPart.SETTINGS -> SyncForm.settingValue(record)?.let { parts.settings.putSynced(record.id, Json.encode(it), record.updatedAt) }
                SyncPart.HISTORY -> parts.history.append(SyncForm.test(record))
            }
        }
    }

    /** The phone's own record of [record]'s key, when it has one, set just older than [record]. */
    private fun olderThan(parts: Storage.Parts, record: SyncRecord) {
        val at = record.updatedAt - 1
        when (record.part) {
            SyncPart.TAGS -> parts.tags.allWithDeleted().find { it.id == record.id && it.updatedAt > at }?.let { parts.tags.putSynced(it.copy(updatedAt = at)) }
            SyncPart.PASSAGES -> parts.passages.allWithDeleted().find { it.id == record.id && it.updatedAt > at }?.let { parts.passages.putSynced(it.copy(updatedAt = at)) }
            SyncPart.TRAIN_MODES -> parts.trainModes.allWithDeleted().find { it.id == record.id && it.updatedAt > at }?.let { parts.trainModes.putSynced(it.copy(updatedAt = at)) }
            SyncPart.SETTINGS -> parts.settings.rows()[record.id]?.takeIf { it.updatedAt > at }?.let { parts.settings.putSynced(record.id, it.value, at) }
            SyncPart.HISTORY -> Unit
        }
    }

    companion object {
        /** The phone's records of the log of [copies]; a test the account has already as its id alone. */
        internal fun records(parts: Storage.Parts, copies: SyncCopies): Collection<SyncRecord> {
            fun kept(part: SyncPart, id: String) = copies.copies[SyncKey(part, id)]?.record
            if (copies.log == SyncLog.HISTORY) {
                val known = copies.copies.keys.mapTo(HashSet()) { it.id }
                val sent = parts.history.ids().filter { it in known }.map { id -> SyncRecord(SyncPart.HISTORY, JsonObject(mapOf("id" to JsonString(id)))) }
                return parts.history.except(known).map(SyncForm::test) + sent
            }
            return parts.tags.allWithDeleted().map { SyncForm.tag(it, kept(SyncPart.TAGS, it.id)) } +
                parts.passages.allWithDeleted().map { SyncForm.passage(it, kept(SyncPart.PASSAGES, it.id)) } +
                parts.trainModes.allWithDeleted().map { SyncForm.trainMode(it, kept(SyncPart.TRAIN_MODES, it.id)) } +
                parts.settings.rows().mapNotNull { (code, row) ->
                    SyncForm.setting(code, Json.decode(row.value), row.updatedAt, kept(SyncPart.SETTINGS, code))
                }
        }
    }
}
