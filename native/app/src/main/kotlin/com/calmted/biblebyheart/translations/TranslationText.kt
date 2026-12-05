package com.calmted.biblebyheart.translations

import android.util.Log
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.text.Typeable

/**
 * Passage text from bbh-api, the one text source of every translation that has one. The call
 * blocks: run it on the task executor, never on the main thread.
 *
 * The server serves text already made typeable; the text is checked again here, and a character
 * outside its language's [Typeable] whitelist is reported as a data defect through [report],
 * with the translation and address. The text itself is handed on as served, so nothing of it is
 * lost unseen and the person can still correct it by hand.
 */
class TranslationText(
    private val api: ApiClient,
    private val report: (String) -> Unit = { Log.w(LOG_TAG, it) },
) {
    sealed interface Answer {
        data class Text(val text: String) : Answer

        /** The translation has no such passage, or the server does not know the translation. */
        data object NotFound : Answer

        /** No text for now: offline, the server refused or answered unreadably. For the log. */
        data class Unavailable(val reason: String) : Answer
    }

    /**
     * The text of [address] in [translationId], from [cached] when this device has it, otherwise
     * fetched and handed to [keep]. ESV text is never kept: its server is a proxy that stores
     * none, and the device follows the same line.
     */
    fun text(
        translationId: String,
        address: Address,
        cached: (String, Address) -> String?,
        keep: (String, Address, String) -> Unit,
    ): Answer {
        val cacheable = translationId != ESV
        if (cacheable) cached(translationId, address)?.let { return Answer.Text(it) }
        val answer = fetch(translationId, address)
        if (cacheable && answer is Answer.Text) keep(translationId, address, answer.text)
        return answer
    }

    /** The text of [address] in the translation the API knows as [translationId]. */
    fun fetch(translationId: String, address: Address): Answer =
        when (val result = api.call(ApiClient.Method.GET, ApiEndpoint.TRANSLATION_PASSAGE, query = query(translationId, address))) {
            is ApiResult.Ok -> read(result.body, translationId, address)
            is ApiResult.Refused ->
                if (result.status == NOT_FOUND) Answer.NotFound else Answer.Unavailable("refused ${result.status}: ${result.message}")
            is ApiResult.NoAnswer -> Answer.Unavailable(result.reason)
            is ApiResult.Incompatible -> Answer.Unavailable("incompatible server ${result.serverVersion}")
        }

    /** The address on the API's query string, which counts chapters and verses from 0. */
    private fun query(translationId: String, address: Address): List<Pair<String, String>> = buildList {
        add("translationId" to translationId)
        add("bookIndex" to address.book.toString())
        add("startChapterNum" to (address.startChapter - 1).toString())
        add("startVerseNum" to (address.startVerse - 1).toString())
        val endChapter = address.endChapter
        val endVerse = address.endVerse
        if (endChapter != null && endVerse != null) {
            add("endChapterNum" to (endChapter - 1).toString())
            add("endVerseNum" to (endVerse - 1).toString())
        }
    }

    private fun read(body: String, translationId: String, address: Address): Answer {
        val answer = try {
            Json.decode(body) as? JsonObject
        } catch (e: JsonException) {
            null
        }
        val text = (answer?.get("text") as? JsonString)?.value
        if (text.isNullOrBlank()) return Answer.Unavailable("the passage answer is not the API's")
        val where = "$translationId ${address.format(BookNameLanguage.ENGLISH)}"
        val languageCode = (answer["language"] as? JsonString)?.value
        val language = languageCode?.let(BookNameLanguage::of)
        if (language == null) {
            report("Text of $where not checked: language $languageCode has no typeable whitelist")
        } else {
            val untypeable = Typeable.untypeable(text, language)
            if (untypeable.isNotEmpty()) {
                report("Untypeable characters in $where: ${untypeable.joinToString(", ", transform = Typeable::describe)}")
            }
        }
        return Answer.Text(text)
    }

    private companion object {
        const val LOG_TAG = "TranslationText"
        const val NOT_FOUND = 404
        const val ESV = "esv"
    }
}
