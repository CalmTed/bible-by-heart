package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation

/**
 * How a stored translation id reads where a person sees it. A shipped translation is named and
 * its text is fetched; a translation the person named is named by them and its text is typed;
 * own text is typed too and its name is a string of its own. [named] holds the named translations
 * by id, tombstones included, so a passage keeps its name after its translation is deleted.
 */
object TranslationNames {
    /** The name of [id]; null for own text and for an id neither shipped nor named. */
    fun of(id: String, named: Map<String, NamedTranslation>): String? =
        ShippedTranslations.of(id)?.name ?: named[id]?.name

    /** The language [id]'s book names are in; a named translation's as the person chose. */
    fun language(id: String, named: Map<String, NamedTranslation>, interfaceLanguage: BookNameLanguage): BookNameLanguage =
        named[id]?.bookNames ?: OwnText.language(id, interfaceLanguage) ?: interfaceLanguage

    /** Whether the text of [id] is typed by the person rather than fetched: own text, or a translation the person named. */
    fun typed(id: String, named: Map<String, NamedTranslation>): Boolean = id == OwnText.ID || id in named
}
