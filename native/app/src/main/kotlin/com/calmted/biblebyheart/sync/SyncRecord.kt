package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** Which record: its part and its id. */
data class SyncKey(val part: SyncPart, val id: String)

/**
 * A record as it travels in a log: its part and its JSON, with `id` and, in the records log,
 * `updatedAt` and `gone` among its members. Members this app does not know are kept as they came.
 */
data class SyncRecord(val part: SyncPart, val json: JsonObject) {
    val id: String = (json["id"] as? JsonString)?.value.orEmpty()

    init {
        require(id.isNotEmpty()) { "a $part record has no id" }
    }

    val key: SyncKey get() = SyncKey(part, id)

    val updatedAt: Long get() = (json["updatedAt"] as? JsonInteger)?.value ?: 0

    val gone: Boolean get() = json["gone"] is JsonObject

    /** The record this one was joined into, when it was. */
    val into: String? get() = ((json["gone"] as? JsonObject)?.get("into") as? JsonString)?.value

    /** Equal in everything but `updatedAt`: what a record holds is compared, never its time. */
    fun sameContent(other: SyncRecord): Boolean =
        part == other.part && json.members.minus(UPDATED_AT) == other.json.members.minus(UPDATED_AT)

    fun with(member: String, value: JsonValue?): SyncRecord {
        val members = LinkedHashMap(json.members)
        if (value == null) members.remove(member) else members[member] = value
        return SyncRecord(part, JsonObject(members))
    }

    fun withUpdatedAt(time: Long): SyncRecord = with(UPDATED_AT, JsonInteger(time))

    /** The ids a member holds as a list of strings; null when it holds anything else. */
    fun ids(member: String): List<String>? = (json[member] as? JsonArray)?.items?.map { (it as? JsonString)?.value ?: return null }

    companion object {
        const val UPDATED_AT = "updatedAt"
        const val GONE = "gone"
    }
}

/** A record as the account had it when the phone last synced, with the mark of that change. */
data class SyncCopy(val record: SyncRecord, val mark: String)
