package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue

/**
 * The lists of a [HistoryEntry] as the JSON text each is stored in. The member names are stored
 * and synced, so they never change. Empty and absent parts of a question are left out, so most
 * questions stay a few bytes.
 */
internal object HistoryJson {
    fun tries(tries: List<TestTry>): String = encodeList(tries) {
        JsonObject(mapOf("startedAt" to JsonInteger(it.startedAt), "finishedAt" to JsonInteger(it.finishedAt)))
    }

    fun tries(text: String): List<TestTry> = decodeList(text) {
        val member = it.asObject()
        TestTry(member.required("startedAt").asLong(), member.required("finishedAt").asLong())
    }

    fun question(question: TestQuestion): String {
        val members = linkedMapOf<String, JsonValue>()
        if (question.addressOptions.isNotEmpty()) {
            members["addressOptions"] = JsonArray(question.addressOptions.map(::address))
        }
        if (question.passageOptionIds.isNotEmpty()) {
            members["passageOptionIds"] = JsonArray(question.passageOptionIds.map(::JsonString))
        }
        if (question.missingWords.isNotEmpty()) {
            members["missingWords"] = JsonArray(question.missingWords.map { JsonInteger(it.toLong()) })
        }
        question.showsAddress?.let { members["showsAddress"] = JsonBoolean(it) }
        question.sentences?.let {
            members["sentences"] = JsonArray(listOf(JsonInteger(it.first.toLong()), JsonInteger(it.last.toLong())))
        }
        return Json.encode(JsonObject(members))
    }

    fun question(text: String): TestQuestion {
        val members = decode(text).asObject()
        return TestQuestion(
            addressOptions = members["addressOptions"]?.asArray()?.map(::address).orEmpty(),
            passageOptionIds = members["passageOptionIds"]?.asArray()?.map { it.asString() }.orEmpty(),
            missingWords = members["missingWords"]?.asArray()?.map { it.asInt() }.orEmpty(),
            showsAddress = members["showsAddress"]?.asBoolean(),
            sentences = members["sentences"]?.asArray()?.let { range ->
                if (range.size != 2) throw StoredDataException("sentences are a first and a last: $range")
                range[0].asInt()..range[1].asInt()
            },
        )
    }

    fun errorKinds(kinds: List<TestErrorKind>): String = encodeList(kinds) { JsonString(it.code) }

    fun errorKinds(text: String): List<TestErrorKind> = decodeList(text) {
        stored(TestErrorKind.of(it.asString()), "error kind $it")
    }

    fun addresses(addresses: List<Address>): String = encodeList(addresses, ::address)

    fun addresses(text: String): List<Address> = decodeList(text, ::address)

    fun ids(ids: List<String>): String = encodeList(ids, ::JsonString)

    fun ids(text: String): List<String> = decodeList(text) { it.asString() }

    fun wrongWords(words: List<WrongWord>): String = encodeList(words) {
        JsonObject(mapOf("index" to JsonInteger(it.index.toLong()), "given" to JsonString(it.given)))
    }

    fun wrongWords(text: String): List<WrongWord> = decodeList(text) {
        val member = it.asObject()
        WrongWord(member.required("index").asInt(), member.required("given").asString())
    }

    private fun address(address: Address): JsonValue {
        val members = linkedMapOf<String, JsonValue>(
            "book" to JsonInteger(address.book.toLong()),
            "startChapter" to JsonInteger(address.startChapter.toLong()),
            "startVerse" to JsonInteger(address.startVerse.toLong()),
        )
        address.endChapter?.let { members["endChapter"] = JsonInteger(it.toLong()) }
        address.endVerse?.let { members["endVerse"] = JsonInteger(it.toLong()) }
        return JsonObject(members)
    }

    private fun address(value: JsonValue): Address {
        val members = value.asObject()
        return try {
            Address(
                book = members.required("book").asInt(),
                startChapter = members.required("startChapter").asInt(),
                startVerse = members.required("startVerse").asInt(),
                endChapter = members["endChapter"]?.asInt(),
                endVerse = members["endVerse"]?.asInt(),
            )
        } catch (e: IllegalArgumentException) {
            throw StoredDataException("not an address: $value (${e.message})")
        }
    }

    private fun <T> encodeList(items: List<T>, item: (T) -> JsonValue): String = Json.encode(JsonArray(items.map(item)))

    private fun <T> decodeList(text: String, item: (JsonValue) -> T): List<T> = decode(text).asArray().map(item)

    private fun decode(text: String): JsonValue = try {
        Json.decode(text)
    } catch (e: JsonException) {
        throw StoredDataException("not JSON: ${e.message}")
    }
}
