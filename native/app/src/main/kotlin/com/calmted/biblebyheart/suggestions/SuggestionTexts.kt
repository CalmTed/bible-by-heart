package com.calmted.biblebyheart.suggestions

import android.content.res.AssetManager
import com.calmted.biblebyheart.data.asObject
import com.calmted.biblebyheart.data.asString
import com.calmted.biblebyheart.data.required
import com.calmted.biblebyheart.json.Json

/**
 * The suggested passages' text, bundled in every translation the onboarding picker offers except
 * the ESV (whose text may not be bundled), so the first session works without internet. The text
 * is exactly what bbh-api serves for the same address; `scripts/bundleSuggestionTexts.mjs` writes
 * the file from the API's translations.
 */
class SuggestionTexts private constructor(private val texts: Map<String, Map<String, String>>) {
    /** The text of [passage] in [translationId], or null when it is not bundled there. */
    fun text(translationId: String, passage: SuggestedPassage): String? = texts[translationId]?.get(passage.id)

    companion object {
        const val ASSET = "suggestion-texts.json"

        /** The translations whose text is bundled. */
        val TRANSLATIONS = listOf("ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn", "eng-kjv")

        /** The bundled texts. It reads a file: run it on the task executor. */
        fun load(assets: AssetManager): SuggestionTexts =
            read(assets.open(ASSET).bufferedReader().use { it.readText() })

        /**
         * Reads the bundle from its JSON [text]: by translation id, then by suggested passage id,
         * the address it was taken from (`at`, kept for checking) and its `text`.
         */
        fun read(text: String): SuggestionTexts = SuggestionTexts(
            Json.decode(text).asObject().members.mapValues { (_, passages) ->
                passages.asObject().members.mapValues { (_, entry) -> entry.asObject().required("text").asString() }
            },
        )
    }
}
