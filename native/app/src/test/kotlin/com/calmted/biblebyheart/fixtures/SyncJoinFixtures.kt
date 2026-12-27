package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.sync.SyncCases
import com.calmted.biblebyheart.sync.SyncForm
import com.calmted.biblebyheart.sync.SyncRecord
import com.calmted.biblebyheart.translations.TranslationText

/**
 * The form records are sent in, the join of a record changed on two sides, and twins becoming
 * one, as both apps must play them.
 */
internal object SyncJoinFixtures {
    fun cases(): List<JsonValue> = formCases() + joinCases() + twinCases()

    private fun formCases(): List<JsonValue> {
        val john = SyncCases.johnPassage
        val forms = listOf(
            SyncCases.john,
            SyncForm.passage(john.copy(deleted = true), null),
            SyncForm.passage(john.copy(deleted = true, joinedInto = "p-other", repeatEveryDays = 7), null),
            SyncForm.passage(john.copy(translationId = TranslationText.ESV, ownText = true), null),
            SyncForm.passage(john.copy(translationId = null, address = Address(19, 23, 1, 23, 6)), null),
            SyncCases.tag("t-1", "Обрані"),
            SyncForm.trainMode(
                TrainMode(
                    "m", 5, name = "Psalms", enabled = false, sessionLength = null, translationId = "kjv",
                    includeTagIds = listOf("a"), excludeTagIds = listOf("b"), testAsLevel = PassageLevel.THREE, order = PassageOrder.LEVEL,
                ),
                null,
            ),
            SyncCases.setting("level-target", JsonString("4")),
            SyncForm.test(
                HistoryEntry(
                    id = "h", createdAt = 9, sessionId = "s", passageId = "p", level = TestLevel.L32,
                    tries = listOf(TestTry(1, 2)), question = TestQuestion(missingWords = listOf(1, 3), showsAddress = true),
                    errorCount = 1, wrongWords = listOf(WrongWord(1, "x")),
                ),
            ),
        )
        return forms.map { obj("kind" to str("form"), "record" to record(it)) }
    }

    private fun joinCases(): List<JsonValue> = SyncCases.joins.map { join ->
        obj(
            "kind" to str("join"),
            "name" to str(join.name),
            "start" to str(join.start.name),
            "base" to (join.base?.let(::record) ?: JsonNull),
            "mine" to record(join.mine),
            "theirs" to record(join.theirs),
            "joined" to record(join.joined),
        )
    }

    private fun twinCases(): List<JsonValue> = SyncCases.twins.map { twins ->
        obj(
            "kind" to str("twins"),
            "name" to str(twins.name),
            "records" to JsonArray(twins.records.map(::record)),
            "synced" to JsonArray(twins.synced.map { strings(listOf(it.part.code, it.id)) }),
            "now" to JsonInteger(twins.now),
            "changed" to JsonArray(twins.changed.map(::record)),
        )
    }

    private fun record(record: SyncRecord): JsonValue = obj("part" to str(record.part.code), "json" to record.json)
}
