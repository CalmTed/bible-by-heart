package com.calmted.biblebyheart.suggestions

import android.util.Log
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.asStringOrNull
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.json.Json
import com.calmted.biblebyheart.json.JsonException
import com.calmted.biblebyheart.text.Typeable
import com.calmted.biblebyheart.text.textToLearn
import com.calmted.biblebyheart.translations.Fetched

/**
 * A suggested passage's [text] in a translation, and the [part] of it people remember it by (`so
 * loved the world`, not always its first words): a run of whole words of the text, or null.
 */
data class SuggestionText(val text: String, val part: String?) {
    companion object {
        /** A [text] with no remembered part written for it, as it is learned. */
        fun plain(text: String) = SuggestionText(textToLearn(text), null)
    }
}

/** A suggested passage asked for in a translation, at its [address] there. */
data class SuggestionKey(val translationId: String, val passageId: String, val address: Address)

/**
 * The suggested passages' text, served by bbh-api from its bundle in every translation it has a
 * file of (not the ESV, whose passages are fetched address by address), many passages a request.
 * The text is what bbh-api serves for the same address, as [textToLearn] leaves it. The call blocks: run it on the
 * task executor, never on the main thread.
 *
 * A character outside its language's [Typeable] whitelist is reported through [report], as for
 * any fetched text, and the text handed on with it.
 */
class SuggestionTexts(
    private val api: ApiClient,
    private val report: (String) -> Unit = { Log.w(LOG_TAG, it) },
) {
    /**
     * The text of each of [passageIds] in [translationId]: found, not found (no text there, or no
     * bundle in that translation), or unavailable for now.
     */
    fun fetch(translationId: String, passageIds: List<String>): Map<String, Fetched<SuggestionText>> =
        passageIds.distinct().chunked(MAX_IDS).flatMap { ids -> fetchSome(translationId, ids).toList() }.toMap()

    private fun fetchSome(translationId: String, ids: List<String>): Map<String, Fetched<SuggestionText>> {
        val query = listOf("translationId" to translationId, "ids" to ids.joinToString(","))
        val failure: Fetched<SuggestionText> = when (val result = api.call(ApiClient.Method.GET, ApiEndpoint.SUGGESTION_TEXTS, query = query)) {
            is ApiResult.Ok -> try {
                val found = read(result.body, report)
                return ids.associateWith { found[it]?.let { text -> Fetched.Found(text) } ?: Fetched.NotFound }
            } catch (e: StoredDataException) {
                Fetched.Unavailable("the suggestion texts answer is not the API's: ${e.message}")
            } catch (e: JsonException) {
                Fetched.Unavailable("the suggestion texts answer is not JSON")
            }
            is ApiResult.Refused ->
                if (result.status == NOT_FOUND) Fetched.NotFound else Fetched.Unavailable("refused ${result.status}: ${result.message}")
            is ApiResult.NoAnswer -> Fetched.Unavailable(result.reason)
            is ApiResult.Incompatible -> Fetched.Unavailable("incompatible server ${result.serverVersion}")
        }
        return ids.associateWith { failure }
    }

    companion object {
        /** The most passages one request asks for, as bbh-api takes them. */
        const val MAX_IDS = 40
        private const val NOT_FOUND = 404
        private const val LOG_TAG = "SuggestionTexts"

        /**
         * Reads the API's answer [body]: by passage id, its `text` and `part`. A part that is not a
         * run of whole words of its text is left out, never shown. Untypeable characters are
         * reported through [report].
         */
        fun read(body: String, report: (String) -> Unit = {}): Map<String, SuggestionText> {
            val answer = Json.decode(body).asObject()
            val translationId = answer.required("translationId").asString()
            val languageCode = answer.required("language").asString()
            val language = BookNameLanguage.of(languageCode)
            if (language == null) report("Suggestion texts in $translationId not checked: language $languageCode has no typeable whitelist")
            return answer.required("texts").asObject().members.mapValues { (id, entry) ->
                val fields = entry.asObject()
                val text = textToLearn(fields.required("text").asString())
                if (text.isBlank()) throw StoredDataException("$translationId $id: blank text")
                if (language != null) {
                    val untypeable = Typeable.untypeable(text, language)
                    if (untypeable.isNotEmpty()) {
                        report("Untypeable characters in $translationId $id: ${untypeable.joinToString(", ", transform = Typeable::describe)}")
                    }
                }
                val part = fields["part"]?.asStringOrNull()
                if (part != null && !isWordsOf(part, text)) report("$translationId $id: '$part' is not whole words of its text")
                SuggestionText(text, part?.takeIf { isWordsOf(it, text) })
            }
        }

        /**
         * Whether [words] begin and end with a letter and stand in [text] with nothing of a word
         * touching either end. An apostrophe belongs to its word (`LORD's`, `м'ясо`).
         */
        internal fun isWordsOf(words: String, text: String): Boolean {
            if (words.isEmpty() || !words.first().isLetter() || !words.last().isLetter()) return false
            fun inWord(char: Char?) = char != null && (char.isLetterOrDigit() || char == '\'')
            var at = text.indexOf(words)
            while (at >= 0) {
                if (!inWord(text.getOrNull(at - 1)) && !inWord(text.getOrNull(at + words.length))) return true
                at = text.indexOf(words, at + 1)
            }
            return false
        }
    }
}
