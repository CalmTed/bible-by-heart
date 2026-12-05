package com.calmted.biblebyheart.suggestions

import android.content.res.AssetManager
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.json.Json

/**
 * The suggested passages' text, bundled in every translation the onboarding picker offers except
 * the ESV (whose text may not be bundled), so the first session works without internet. The text
 * is exactly what bbh-api serves for the same address; `scripts/bundleSuggestionTexts.mjs` writes
 * the file from the API's translations.
 *
 * Beside the text it keeps the part each passage is remembered for in a translation (`so loved
 * the world`, not always its first words): a run of whole words of that text, written by hand.
 */
class SuggestionTexts private constructor(
    private val texts: Map<String, Map<String, String>>,
    private val parts: Map<String, Map<String, String>>,
) {
    /** The text of [passage] in [translationId], or null when it is not bundled there. */
    fun text(translationId: String, passage: SuggestedPassage): String? = texts[translationId]?.get(passage.id)

    /**
     * The words of [passage]'s text in [translationId] that people remember it by, or null when
     * none are written for that translation.
     */
    fun part(translationId: String, passage: SuggestedPassage): String? = parts[translationId]?.get(passage.id)

    companion object {
        const val ASSET = "suggestion-texts.json"
        const val PARTS_ASSET = "suggestion-parts.json"

        /** The translations whose text is bundled. */
        val TRANSLATIONS = listOf("ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn", "eng-kjv")

        /** The bundled texts and parts. It reads files: run it on the task executor. */
        fun load(assets: AssetManager): SuggestionTexts = read(
            assets.open(ASSET).bufferedReader().use { it.readText() },
            assets.open(PARTS_ASSET).bufferedReader().use { it.readText() },
        )

        /**
         * Reads the bundle from its JSON [texts]: by translation id, then by suggested passage id,
         * the address it was taken from (`at`, kept for checking) and its `text`; and the [parts],
         * by translation id, then by passage id, the remembered words. A part that is not a run of
         * whole words of its passage's text there is refused, never shown.
         */
        fun read(texts: String, parts: String): SuggestionTexts {
            val bundled = Json.decode(texts).asObject().members.mapValues { (_, passages) ->
                passages.asObject().members.mapValues { (_, entry) -> entry.asObject().required("text").asString() }
            }
            val remembered = Json.decode(parts).asObject().members.mapValues { (translation, passages) ->
                passages.asObject().members.mapValues { (id, part) ->
                    val words = part.asString()
                    val text = bundled[translation]?.get(id) ?: fail("$translation $id: a part with no text")
                    if (!isWordsOf(words, text)) fail("$translation $id: '$words' is not whole words of its text")
                    words
                }
            }
            return SuggestionTexts(bundled, remembered)
        }

        /**
         * Whether [words] begin and end with a letter and stand in [text] with nothing of a word
         * touching either end. An apostrophe belongs to its word (`LORD's`, `м'ясо`).
         */
        private fun isWordsOf(words: String, text: String): Boolean {
            if (words.isEmpty() || !words.first().isLetter() || !words.last().isLetter()) return false
            fun inWord(char: Char?) = char != null && (char.isLetterOrDigit() || char == '\'')
            var at = text.indexOf(words)
            while (at >= 0) {
                if (!inWord(text.getOrNull(at - 1)) && !inWord(text.getOrNull(at + words.length))) return true
                at = text.indexOf(words, at + 1)
            }
            return false
        }

        private fun fail(reason: String): Nothing = throw StoredDataException("suggestion parts: $reason")
    }
}
