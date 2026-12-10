package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * How a translation id reads where a person sees it. A shipped translation is named and its text
 * is fetched; own text is typed and its name is a string of its own.
 */
object TranslationNames {
    /** The name of [id]; null for own text and for an id not shipped. */
    fun of(id: String): String? = ShippedTranslations.of(id)?.name

    /**
     * The language the book names of a passage in [id] are in, on every screen: a shipped
     * translation's; own text's ([OwnText.ID] in the editor, no translation once saved), and an
     * unknown id's, those of [interfaceLanguage].
     */
    fun language(id: String?, interfaceLanguage: BookNameLanguage): BookNameLanguage =
        id?.let { OwnText.language(it, interfaceLanguage) } ?: interfaceLanguage

    /** [address] of a passage in [id] as every screen writes it, in the language [language] gives. */
    fun title(address: Address, id: String?, interfaceLanguage: BookNameLanguage): String =
        address.format(language(id, interfaceLanguage))

    /** Whether the text of [id] is typed by the person rather than fetched: own text. */
    fun typed(id: String): Boolean = id == OwnText.ID
}
