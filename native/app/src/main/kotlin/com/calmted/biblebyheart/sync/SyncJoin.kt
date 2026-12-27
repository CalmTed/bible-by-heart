package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** Why a phone may have no synced copy of a record the account has. */
enum class SyncStart(val code: String) {
    /** The phone syncs with this account for the first time. */
    FIRST_SYNC("first-sync"),

    /** A backup was restored on the phone: what it holds wins. */
    RESTORED_BACKUP("restored-backup"),

    /** Anything else: the phone started over, or the record is new on both. */
    AGAIN("again"),
}

/**
 * The one rule that joins a record changed on the phone with the account's: what only one side
 * changed since the synced copy stays, and where both changed one member, the later change wins,
 * member by member, never the whole record. A passage's tags are a set: a tag either side put on
 * or took off stays so. Deleted on both sides, the deletion that says where the record went stays.
 * With no synced copy: the account's settings at the first sync, the phone's own after a restored
 * backup, else the later record. "Later" is by the phones' own clocks; on the same time the
 * account's wins.
 */
object SyncJoin {
    fun join(base: SyncRecord?, mine: SyncRecord, theirs: SyncRecord, start: SyncStart): SyncRecord {
        val later = if (mine.updatedAt > theirs.updatedAt) mine else theirs
        val joined = when {
            base != null -> byMember(base, mine, theirs, later)
            start == SyncStart.RESTORED_BACKUP -> mine
            start == SyncStart.FIRST_SYNC && mine.part == SyncPart.SETTINGS -> theirs
            else -> later
        }
        val tidy = SyncForm.tidy(joined)
        return when {
            tidy.sameContent(theirs) -> theirs
            else -> tidy.withUpdatedAt(maxOf(mine.updatedAt, theirs.updatedAt))
        }
    }

    private fun byMember(base: SyncRecord, mine: SyncRecord, theirs: SyncRecord, later: SyncRecord): SyncRecord {
        val names = LinkedHashSet<String>().apply {
            addAll(mine.json.members.keys)
            addAll(theirs.json.members.keys)
            addAll(base.json.members.keys)
            remove(SyncRecord.UPDATED_AT)
        }
        return names.fold(mine) { joined, name ->
            joined.with(name, member(name, base, mine, theirs, later))
        }
    }

    private fun member(name: String, base: SyncRecord, mine: SyncRecord, theirs: SyncRecord, later: SyncRecord): JsonValue? {
        val m = mine.json[name]
        val t = theirs.json[name]
        val b = base.json[name]
        if (mine.part == SyncPart.PASSAGES && name == TAG_IDS) {
            idSet(base.ids(name), mine.ids(name), theirs.ids(name))?.let { return it }
        }
        if (name == SyncRecord.GONE && m is JsonObject && t is JsonObject && m != t) {
            val mineInto = mine.into != null
            if (mineInto != (theirs.into != null)) return if (mineInto) m else t
        }
        return when {
            m == t -> m
            m == b -> t
            t == b -> m
            else -> later.json[name]
        }
    }

    /** Mine without what the account took off, then what it put on. */
    private fun idSet(base: List<String>?, mine: List<String>?, theirs: List<String>?): JsonValue? {
        if (base == null || mine == null || theirs == null) return null
        val kept = mine.filter { it in theirs || it !in base }
        val added = theirs.filter { it !in mine && it !in base }
        val joined = (kept + added).distinct()
        val ordered = when (joined.toSet()) {
            theirs.toSet() -> theirs
            mine.toSet() -> mine
            else -> joined
        }
        return JsonArray(ordered.map(::JsonString))
    }

    private const val TAG_IDS = "tagIds"
}
