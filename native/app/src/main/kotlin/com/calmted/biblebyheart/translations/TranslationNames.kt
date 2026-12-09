package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * How a translation id reads where a person sees it. A shipped translation is named and its text
 * is fetched; own text is typed and its name is a string of its own.
 */
object TranslationNames {
    /** The name of [id]; null for own text and for an id not shipped. */
    fun of(id: String): String? = ShippedTranslations.of(id)?.name

    /** The language [id]'s book names are in; own text's, and an unknown id's, those of [interfaceLanguage]. */
    fun language(id: String, interfaceLanguage: BookNameLanguage): BookNameLanguage =
        OwnText.language(id, interfaceLanguage) ?: interfaceLanguage

    /** Whether the text of [id] is typed by the person rather than fetched: own text. */
    fun typed(id: String): Boolean = id == OwnText.ID
}
