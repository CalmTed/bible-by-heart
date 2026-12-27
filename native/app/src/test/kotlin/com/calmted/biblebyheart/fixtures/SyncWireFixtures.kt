package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.api.ApiFormatException
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.sync.SyncAnswer
import com.calmted.biblebyheart.sync.SyncAsk
import com.calmted.biblebyheart.sync.SyncChange
import com.calmted.biblebyheart.sync.SyncLog
import com.calmted.biblebyheart.sync.SyncPart
import com.calmted.biblebyheart.sync.SyncRecord
import com.calmted.biblebyheart.sync.SyncWire

/** The sync call's JSON both ways, as bbh-shared describes it: what an ask sends, and how each answer reads. */
internal object SyncWireFixtures {
    val tag = SyncRecord(SyncPart.TAGS, Json.decode("""{"id":"t1","updatedAt":5,"gone":null,"name":"Hope"}""") as JsonObject)
    val test = SyncRecord(SyncPart.HISTORY, Json.decode("""{"id":"old-5-10","createdAt":5,"passageId":"p1","level":10}""") as JsonObject)

    val asks = listOf(
        SyncAsk(SyncLog.RECORDS, 0, "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", listOf(SyncChange("m1", tag))),
        SyncAsk(SyncLog.HISTORY, 412, null, emptyList()),
        SyncAsk(SyncLog.HISTORY, 7, "0".repeat(64), listOf(SyncChange("m2", test))),
    )

    /** Answers as bbh-api sends them, with the log they answer; the last ones are refused as not the API's. */
    val answers = listOf(
        SyncLog.RECORDS to """{"result":"taken","upTo":415}""",
        SyncLog.RECORDS to """{"result":"newer","upTo":3,"left":2,"changes":[{"number":3,"part":"tags","mark":"m1","record":{"id":"t1","updatedAt":5,"gone":null,"name":"Hope","fromANewerApp":[1]}}]}""",
        SyncLog.HISTORY to """{"result":"newer","upTo":9,"left":0,"changes":[],"sum":"${"a".repeat(64)}"}""",
        SyncLog.HISTORY to """{"result":"start-over"}""",
        SyncLog.HISTORY to """{"result":"newer","upTo":3,"left":0,"changes":[{"number":3,"part":"tags","mark":"m1","record":{"id":"t1"}}]}""",
        SyncLog.RECORDS to """{"result":"newer","upTo":3,"left":0,"changes":[{"number":3,"part":"tags","mark":"m1","record":{"name":"no id"}}]}""",
        SyncLog.RECORDS to """{"result":"taken","upTo":-1}""",
        SyncLog.RECORDS to """{"result":"taken","upTo":1.5}""",
        SyncLog.RECORDS to """{"result":"later"}""",
        SyncLog.RECORDS to """[]""",
    )

    fun cases(): List<JsonValue> = asks.map { ask ->
        obj("ask" to Json.decode(Json.encode(SyncWire.ask(ask))))
    } + answers.map { (log, body) ->
        obj("log" to str(log.code), "body" to str(body), "answer" to read(body, log))
    }

    /** An answer as plain JSON to compare, or null for one refused. */
    fun read(body: String, log: SyncLog): JsonValue = try {
        when (val answer = SyncWire.answer(body, log)) {
            is SyncAnswer.Taken -> obj("result" to str("taken"), "upTo" to JsonInteger(answer.upTo))
            is SyncAnswer.Newer -> obj(
                "result" to str("newer"),
                "upTo" to JsonInteger(answer.upTo),
                "left" to JsonInteger(answer.left),
                "sum" to (answer.sum?.let(::str) ?: JsonNull),
                "changes" to JsonArray(
                    answer.changes.map {
                        obj("number" to JsonInteger(it.number), "part" to str(it.change.record.part.code), "mark" to str(it.change.mark), "record" to it.change.record.json)
                    },
                ),
            )
            SyncAnswer.StartOver -> obj("result" to str("start-over"))
        }
    } catch (e: ApiFormatException) {
        JsonNull
    }
}
