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
            SyncSide(copies, records(parts, copies))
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

    override fun join(before: SyncCopies, pages: List<SyncAnswer.Newer>, now: Long): SyncCopies.Joined? = storage.runHere { parts ->
        parts.inTransaction {
            checkUnmoved(parts, before)
            val joined = before.joined(pages, records(parts, before), now) ?: return@inTransaction null
            write(parts, joined.written)
            parts.sync.write(account, before, joined.copies)
            joined
        }
    }

    /**
     * Only one run syncs at a time; a restore between its pieces of work is the one thing that moves
     * the copies, and then what the restore wrote stays.
     */
    private fun checkUnmoved(parts: Storage.Parts, before: SyncCopies) =
        check(parts.sync.read(before.log, account) == before) { "the ${before.log.code} copies changed during a sync" }

    /** The phone's records of the log of [copies]; a test the account has already as its id alone. */
    private fun records(parts: Storage.Parts, copies: SyncCopies): Collection<SyncRecord> {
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

    private fun write(parts: Storage.Parts, records: List<SyncRecord>) {
        val passages: Map<String, Passage> by lazy { parts.passages.allWithDeleted().associateBy { it.id } }
        records.forEach { record ->
            when (record.part) {
                SyncPart.TAGS -> parts.tags.putSynced(SyncForm.tag(record))
                SyncPart.PASSAGES -> parts.passages.putSynced(SyncForm.passage(record, passages[record.id]))
                SyncPart.TRAIN_MODES -> parts.trainModes.putSynced(SyncForm.trainMode(record))
                SyncPart.SETTINGS -> SyncForm.settingValue(record)?.let { parts.settings.putSynced(record.id, Json.encode(it), record.updatedAt) }
                SyncPart.HISTORY -> parts.history.append(SyncForm.test(record))
            }
        }
    }
}
