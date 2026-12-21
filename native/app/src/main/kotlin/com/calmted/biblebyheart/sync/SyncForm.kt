package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.HistoryJson
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.SettingsStore
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.data.asArray
import com.calmted.biblebyheart.data.asBoolean
import com.calmted.biblebyheart.data.asInt
import com.calmted.biblebyheart.data.asLong
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.asStringOrNull
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.data.stored
import com.calmted.biblebyheart.data.toJson
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonNull
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.translations.TranslationText

/**
 * The form a record is sent in, and back. What stays on the phone is left out: whether a passage's
 * card is open, every ESV text (typed by hand too), and the settings in [PHONE_SETTINGS]. A deleted
 * passage keeps its address and loses its text. A member this app does not know, which a newer app
 * added, is taken over from the synced copy, so it is passed on.
 */
object SyncForm {
    /** Settings that belong to one phone and are never sent. */
    val PHONE_SETTINGS = setOf(
        Settings.Key.REMINDERS,
        Settings.Key.HAPTICS,
        Settings.Key.PASSAGE_LIST_ORDER,
        Settings.Key.PASSAGE_LIST_FILTER,
        Settings.Key.DEVELOPER_MODE,
    )

    fun tag(tag: Tag, copy: SyncRecord?): SyncRecord =
        record(SyncPart.TAGS, tag.id, tag.updatedAt, gone(tag.deleted, tag.joinedInto, tag.updatedAt, copy), copy, listOf("name" to JsonString(tag.name)))

    fun tag(record: SyncRecord): Tag = read(record) { json ->
        Tag(record.id, record.updatedAt, record.gone, record.into, json.required("name").asString())
    }

    fun passage(passage: Passage, copy: SyncRecord?): SyncRecord {
        val words = linkedMapOf(
            "translationId" to passage.translationId.toJson(),
            "address" to address(passage.address),
        )
        val kept = !passage.deleted || passage.joinedInto != null
        if (kept && passage.translationId != TranslationText.ESV) words["text"] = JsonString(passage.text)
        val levels = linkedMapOf<String, JsonValue>(
            "level" to JsonInteger(passage.level.number.toLong()),
            "maxLevel" to JsonInteger(passage.maxLevel.number.toLong()),
            "levelUpAvailable" to JsonBoolean(passage.levelUpAvailable),
            "reachedAt" to JsonObject(
                passage.levelReachedAt.entries.sortedBy { it.key.number }.associate { (level, at) -> "${level.number}" to JsonInteger(at) },
            ),
        )
        val repeat = linkedMapOf(
            "everyDays" to (passage.repeatEveryDays?.let { JsonInteger(it.toLong()) } ?: JsonNull),
            "reminderOn" to JsonBoolean(passage.repeatReminderOn),
        )
        return record(
            SyncPart.PASSAGES, passage.id, passage.updatedAt, gone(passage.deleted, passage.joinedInto, passage.updatedAt, copy), copy,
            listOf(
                "createdAt" to JsonInteger(passage.createdAt),
                "words" to JsonObject(words),
                "tagIds" to JsonArray(passage.tagIds.map(::JsonString)),
                "levels" to JsonObject(levels),
                "repeat" to JsonObject(repeat),
            ),
        )
    }

    /**
     * [record] as the phone keeps it; [mine] is the phone's own copy of it, whose open card and
     * ESV text typed by hand stay while its address stays.
     */
    fun passage(record: SyncRecord, mine: Passage?): Passage = read(record) { json ->
        val words = json.required("words").asObject()
        val translationId = words.required("translationId").asStringOrNull()
        val address = address(words.required("address"))
        val levels = json.required("levels").asObject()
        val repeat = json.required("repeat").asObject()
        val ownText = mine != null && mine.ownText && translationId == TranslationText.ESV && mine.address == address
        Passage(
            id = record.id,
            updatedAt = record.updatedAt,
            deleted = record.gone,
            joinedInto = record.into,
            createdAt = json.required("createdAt").asLong(),
            translationId = translationId,
            address = address,
            text = when {
                ownText && mine != null -> mine.text
                translationId == TranslationText.ESV -> ""
                else -> words["text"]?.asString().orEmpty()
            },
            tagIds = json.required("tagIds").asArray().map { it.asString() },
            level = level(levels.required("level")),
            maxLevel = level(levels.required("maxLevel")),
            levelUpAvailable = levels.required("levelUpAvailable").asBoolean(),
            levelReachedAt = levels.required("reachedAt").asObject().members.mapNotNull { (number, at) ->
                PassageLevel.of(number.toIntOrNull() ?: 0)?.let { it to at.asLong() }
            }.toMap(),
            repeatEveryDays = repeat.required("everyDays").let { if (it == JsonNull) null else it.asInt() },
            repeatReminderOn = repeat.required("reminderOn").asBoolean(),
            collapsed = mine?.collapsed ?: false,
            ownText = ownText,
        )
    }

    fun trainMode(mode: TrainMode, copy: SyncRecord?): SyncRecord = record(
        SyncPart.TRAIN_MODES, mode.id, mode.updatedAt, gone(mode.deleted, mode.joinedInto, mode.updatedAt, copy), copy,
        listOf(
            "name" to JsonString(mode.name),
            "builtIn" to JsonBoolean(mode.builtIn),
            "enabled" to JsonBoolean(mode.enabled),
            "sessionLength" to (mode.sessionLength?.let { JsonInteger(it.toLong()) } ?: JsonNull),
            "translationId" to mode.translationId.toJson(),
            "includeTagIds" to JsonArray(mode.includeTagIds.map(::JsonString)),
            "excludeTagIds" to JsonArray(mode.excludeTagIds.map(::JsonString)),
            "testAsLevel" to (mode.testAsLevel?.let { JsonInteger(it.number.toLong()) } ?: JsonNull),
            "order" to JsonString(mode.order.code),
        ),
    )

    fun trainMode(record: SyncRecord): TrainMode = read(record) { json ->
        TrainMode(
            id = record.id,
            updatedAt = record.updatedAt,
            deleted = record.gone,
            joinedInto = record.into,
            name = json.required("name").asString(),
            builtIn = json.required("builtIn").asBoolean(),
            enabled = json.required("enabled").asBoolean(),
            sessionLength = json.required("sessionLength").let { if (it == JsonNull) null else it.asInt() },
            translationId = json.required("translationId").asStringOrNull(),
            includeTagIds = json.required("includeTagIds").asArray().map { it.asString() },
            excludeTagIds = json.required("excludeTagIds").asArray().map { it.asString() },
            testAsLevel = json.required("testAsLevel").let { if (it == JsonNull) null else level(it) },
            order = stored(PassageOrder.of(json.required("order").asString()), "order ${json["order"]}"),
        )
    }

    /** One setting as it is stored, its [value] the stored JSON; null for one that stays on the phone. */
    fun setting(code: String, value: JsonValue, updatedAt: Long, copy: SyncRecord?): SyncRecord? {
        val key = Settings.Key.of(code)
        if (key != null && key in PHONE_SETTINGS) return null
        return record(SyncPart.SETTINGS, code, updatedAt, JsonNull, copy, listOf("value" to value))
    }

    /** A setting's value as it is stored; null for one that stays on the phone or was deleted. */
    fun settingValue(record: SyncRecord): JsonValue? {
        val key = Settings.Key.of(record.id)
        if (record.gone || (key != null && key in PHONE_SETTINGS)) return null
        return record.json["value"]
    }

    fun test(entry: HistoryEntry): SyncRecord {
        val members = linkedMapOf(
            "id" to JsonString(entry.id),
            "createdAt" to JsonInteger(entry.createdAt),
            "passageId" to JsonString(entry.passageId),
            "sessionId" to JsonString(entry.sessionId),
            "level" to JsonInteger(entry.level.code.toLong()),
            "tries" to Json.decode(HistoryJson.tries(entry.tries)),
            "question" to Json.decode(HistoryJson.question(entry.question)),
            "errorCount" to JsonInteger(entry.errorCount.toLong()),
            "errorKinds" to Json.decode(HistoryJson.errorKinds(entry.errorKinds)),
            "wrongAddresses" to Json.decode(HistoryJson.addresses(entry.wrongAddresses)),
            "wrongPassageIds" to Json.decode(HistoryJson.ids(entry.wrongPassageIds)),
            "wrongWords" to Json.decode(HistoryJson.wrongWords(entry.wrongWords)),
        )
        return SyncRecord(SyncPart.HISTORY, JsonObject(members))
    }

    fun test(record: SyncRecord): HistoryEntry = read(record) { json ->
        fun text(member: String) = Json.encode(json.required(member))
        HistoryEntry(
            id = record.id,
            createdAt = json.required("createdAt").asLong(),
            sessionId = json.required("sessionId").asString(),
            passageId = json.required("passageId").asString(),
            level = stored(TestLevel.of(json.required("level").asInt()), "test level ${json["level"]}"),
            tries = HistoryJson.tries(text("tries")),
            question = HistoryJson.question(text("question")),
            errorCount = json.required("errorCount").asInt(),
            errorKinds = HistoryJson.errorKinds(text("errorKinds")),
            wrongAddresses = HistoryJson.addresses(text("wrongAddresses")),
            wrongPassageIds = HistoryJson.ids(text("wrongPassageIds")),
            wrongWords = HistoryJson.wrongWords(text("wrongWords")),
        )
    }

    /**
     * Whether this app can keep [record] as it is. A value only a newer app knows (an appearance, an
     * order, a level) it cannot: such a record waits as its synced copy, neither written on the phone
     * nor sent over by the phone's older one, until an update of the app reads it.
     */
    fun readable(record: SyncRecord): Boolean = try {
        when (record.part) {
            SyncPart.TAGS -> tag(record).let { true }
            SyncPart.PASSAGES -> passage(record, null).let { true }
            SyncPart.TRAIN_MODES -> trainMode(record).let { true }
            SyncPart.SETTINGS -> settingValue(record)?.let { SettingsStore.readable(record.id, it) } ?: true
            SyncPart.HISTORY -> test(record).let { true }
        }
    } catch (e: IllegalStateException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }

    /**
     * [record] as it may be sent: a deleted passage without its text. One joined into its twin keeps
     * it, as the twin holds the same text, so it can come back whole when a loop of joins is undone.
     */
    fun tidy(record: SyncRecord): SyncRecord {
        if (record.part != SyncPart.PASSAGES || !record.gone || record.into != null) return record
        val words = record.json["words"] as? JsonObject ?: return record
        if (words["text"] == null) return record
        return record.with("words", JsonObject(words.members - "text"))
    }

    /** The members of a record in their order, after the members a newer app added to its copy. */
    private fun record(
        part: SyncPart,
        id: String,
        updatedAt: Long,
        gone: JsonValue,
        copy: SyncRecord?,
        fields: List<Pair<String, JsonValue>>,
    ): SyncRecord {
        val members = linkedMapOf<String, JsonValue>(
            "id" to JsonString(id),
            SyncRecord.UPDATED_AT to JsonInteger(updatedAt),
            SyncRecord.GONE to gone,
        )
        members.putAll(fields)
        copy?.json?.members?.forEach { (name, value) -> if (name !in members) members[name] = value }
        return SyncRecord(part, JsonObject(members))
    }

    /** A deletion, with the record it was joined into; the copy's when it says the same. */
    private fun gone(deleted: Boolean, into: String?, updatedAt: Long, copy: SyncRecord?): JsonValue {
        if (!deleted) return JsonNull
        if (copy != null && copy.gone && copy.into == into) return copy.json[SyncRecord.GONE] ?: JsonNull
        val gone = linkedMapOf<String, JsonValue>("at" to JsonInteger(updatedAt))
        into?.let { gone["into"] = JsonString(it) }
        return JsonObject(gone)
    }

    /**
     * A passage's address as the contract writes it, the old app's names, with both ends null for
     * a single verse; the phone stores it in shorter names.
     */
    fun address(address: Address): JsonObject = JsonObject(
        linkedMapOf(
            "bookIndex" to JsonInteger(address.book.toLong()),
            "startChapterNum" to JsonInteger(address.startChapter.toLong()),
            "startVerseNum" to JsonInteger(address.startVerse.toLong()),
            "endChapterNum" to (address.endChapter?.let { JsonInteger(it.toLong()) } ?: JsonNull),
            "endVerseNum" to (address.endVerse?.let { JsonInteger(it.toLong()) } ?: JsonNull),
        ),
    )

    private fun address(value: JsonValue): Address {
        val members = value.asObject()
        fun end(name: String): Int? = members[name]?.takeIf { it != JsonNull }?.asInt()
        return Address(
            book = members.required("bookIndex").asInt(),
            startChapter = members.required("startChapterNum").asInt(),
            startVerse = members.required("startVerseNum").asInt(),
            endChapter = end("endChapterNum"),
            endVerse = end("endVerseNum"),
        )
    }

    private fun level(value: JsonValue): PassageLevel = stored(PassageLevel.of(value.asInt()), "level $value")

    private fun <T> read(record: SyncRecord, read: (JsonObject) -> T): T = try {
        read(record.json)
    } catch (e: IllegalArgumentException) {
        throw StoredDataException("${record.part.code} ${record.id}: ${e.message}")
    }
}
