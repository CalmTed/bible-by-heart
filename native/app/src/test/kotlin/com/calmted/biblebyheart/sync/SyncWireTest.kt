package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.api.ApiFormatException
import com.calmted.biblebyheart.fixtures.SyncWireFixtures
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SyncWireTest {
    @Test
    fun anAskIsSentInBbhSharedsShape() {
        assertEquals(
            """{"log":"records","after":0,"sum":"e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",""" +
                """"changes":[{"part":"tags","mark":"m1","record":{"id":"t1","updatedAt":5,"gone":null,"name":"Hope"}}]}""",
            Json.encode(SyncWire.ask(SyncWireFixtures.asks[0])),
        )
    }

    @Test
    fun anAskForAPageHasNoSum() {
        assertEquals("""{"log":"history","after":412,"changes":[]}""", Json.encode(SyncWire.ask(SyncWireFixtures.asks[1])))
    }

    @Test
    fun eachAnswerReadsAsItsKind() {
        val (records, taken) = SyncWireFixtures.answers[0]
        assertEquals(SyncAnswer.Taken(415), SyncWire.answer(taken, records))
        assertEquals(SyncAnswer.StartOver, SyncWire.answer(SyncWireFixtures.answers[3].second, SyncLog.HISTORY))
        val last = SyncWire.answer(SyncWireFixtures.answers[2].second, SyncLog.HISTORY)
        assertEquals(SyncAnswer.Newer(9, 0, emptyList(), "a".repeat(64)), last)
    }

    @Test
    fun aPageKeepsWhatANewerAppAddedToARecord() {
        val page = SyncWire.answer(SyncWireFixtures.answers[1].second, SyncLog.RECORDS) as SyncAnswer.Newer
        assertEquals(2L, page.left)
        assertEquals(null, page.sum)
        val change = page.changes.single()
        assertEquals(3L, change.number)
        assertEquals("m1", change.change.mark)
        assertEquals(SyncKey(SyncPart.TAGS, "t1"), change.change.record.key)
        assertEquals(JsonArray(listOf(com.calmted.biblebyheart.json.JsonInteger(1))), change.change.record.json["fromANewerApp"])
    }

    @Test
    fun anAnswerOfAnotherShapeIsRefusedNeverGuessedAt() {
        SyncWireFixtures.answers.drop(4).forEach { (log, body) ->
            assertThrows(body, ApiFormatException::class.java) { SyncWire.answer(body, log) }
        }
    }

    @Test
    fun anAskTheServerTookComesBackAsTheSameRecords() {
        val ask = SyncWireFixtures.asks[2]
        val sent = (SyncWire.ask(ask)["changes"] as JsonArray).items.single() as JsonObject
        val echoed = """{"result":"newer","upTo":8,"left":0,"changes":[${Json.encode(JsonObject(mapOf("number" to com.calmted.biblebyheart.json.JsonInteger(8)) + sent.members))}],"sum":"${"b".repeat(64)}"}"""
        val back = (SyncWire.answer(echoed, SyncLog.HISTORY) as SyncAnswer.Newer).changes.single().change
        assertEquals(ask.changes.single(), back)
    }
}
