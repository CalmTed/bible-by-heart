package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.api.ApiFormatException
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/** The sync call's JSON both ways, as the bbh-shared contract package describes it. */
object SyncWire {
    fun ask(ask: SyncAsk): JsonObject {
        val members = linkedMapOf<String, JsonValue>(
            "log" to JsonString(ask.log.code),
            "after" to JsonInteger(ask.after),
        )
        ask.sum?.let { members["sum"] = JsonString(it) }
        members["changes"] = JsonArray(ask.changes.map(::change))
        return JsonObject(members)
    }

    /** The answer in [body]; [ApiFormatException] for any other shape, and for a change of another log than [log]. */
    fun answer(body: String, log: SyncLog): SyncAnswer {
        val json = Json.decode(body) as? JsonObject ?: throw ApiFormatException("the sync answer is not an object")
        return when (val result = json.text("result")) {
            "taken" -> SyncAnswer.Taken(json.number("upTo"))
            "newer" -> SyncAnswer.Newer(
                upTo = json.number("upTo"),
                left = json.number("left"),
                changes = (json["changes"] as? JsonArray ?: throw ApiFormatException("changes is not a list")).items.map { numbered(it, log) },
                sum = json["sum"]?.let { (it as? JsonString)?.value ?: throw ApiFormatException("sum is not a string") },
            )
            "start-over" -> SyncAnswer.StartOver
            else -> throw ApiFormatException("unknown sync result $result")
        }
    }

    private fun change(change: SyncChange): JsonObject = JsonObject(
        linkedMapOf(
            "part" to JsonString(change.record.part.code),
            "mark" to JsonString(change.mark),
            "record" to change.record.json,
        ),
    )

    private fun numbered(value: JsonValue, log: SyncLog): SyncNumbered {
        val json = value as? JsonObject ?: throw ApiFormatException("a change is not an object")
        val code = json.text("part")
        val part = log.parts.firstOrNull { it.code == code } ?: throw ApiFormatException("part $code is not of the ${log.code} log")
        val record = json["record"] as? JsonObject ?: throw ApiFormatException("a record is not an object")
        if ((record["id"] as? JsonString)?.value.isNullOrEmpty()) throw ApiFormatException("a record has no id")
        return SyncNumbered(json.number("number"), SyncChange(json.text("mark"), SyncRecord(part, record)))
    }

    private fun JsonObject.text(member: String): String =
        (this[member] as? JsonString)?.value ?: throw ApiFormatException("$member is not a string")

    private fun JsonObject.number(member: String): Long {
        val number = (this[member] as? JsonInteger)?.value ?: throw ApiFormatException("$member is not a whole number")
        if (number < 0) throw ApiFormatException("$member is negative")
        return number
    }
}
