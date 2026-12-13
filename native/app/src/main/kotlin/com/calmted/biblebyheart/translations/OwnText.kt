package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * Text the person types themselves, in no listed translation. While an address is picked it
 * stands where a translation would, under [ID]; a passage keeps it with no translation at all.
 * Its book names follow the interface's language, and its chapters and verses the numbering of
 * the translation of that language: Турконяк's in Ukrainian, otherwise the KJV's.
 */
object OwnText {
    /** Stands for own text where a translation id is picked; never stored. */
    const val ID = "own"

    /** The translation id a passage of [translationId] is stored with: none for own text. */
    fun storedId(translationId: String): String? = translationId.takeIf { it != ID }

    /** The book names of [translationId], own text's those of [interfaceLanguage]; null for a translation not offered. */
    fun language(translationId: String, interfaceLanguage: BookNameLanguage): BookNameLanguage? =
        if (translationId == ID) interfaceLanguage else ShippedTranslations.of(translationId)?.language

    /** The chapters and verses of [translationId], own text's numbered as in [interfaceLanguage]'s translation. */
    fun numbering(translationId: String, interfaceLanguage: BookNameLanguage): Numbering = when {
        translationId != ID -> Numbering.of(translationId)
        interfaceLanguage == BookNameLanguage.UKRAINIAN -> Numbering.of(ShippedTranslations.TURKONIAK)
        else -> Numbering.of(ShippedTranslations.KJV)
    }
}
