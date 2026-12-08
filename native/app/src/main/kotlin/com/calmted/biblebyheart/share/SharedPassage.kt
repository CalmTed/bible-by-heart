package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering

/**
 * A share from another Bible app read as a passage: the [address] it carried (null when it
 * carried none), the verse itself with no reference, stamp or link, and the [translationId] the
 * editor should open on (null when nothing named one the person has).
 */
data class SharedPassage(val address: Address?, val passageText: String, val translationId: String?)

/**
 * Turns a share into a passage. The order is the design:
 * 1. the translation stamp is taken from the raw text, since cleaning removes a leading code
 *    without saying what it was;
 * 2. the rest is cleaned: untypable characters, URLs, verse numbers, wrapping quotes;
 * 3. the address is read anywhere in what is left;
 * 4. the address is cut out and the remainder cleaned again, because the punctuation that tied
 *    the reference to the verse stays behind ("Лк 2:22: \"…\"" leaves `: "…"` otherwise).
 *
 * The address is read in the KJV numbering, the one a reference is read in before any translation
 * is chosen. When the share named no translation, the address language can only guess one: the
 * first of [known] in that language.
 */
fun parseSharedPassage(rawText: String, known: List<KnownTranslation>): SharedPassage {
    val stamp = takeSharedTranslation(rawText, known)
    val text = sanitizeSharedText(stamp.text)
    val parsed = Address.parse(text, Numbering.KJV)
    val languageTranslation = parsed?.let { reference ->
        known.firstOrNull { it.language == reference.language }?.id
    }
    val remainder = if (parsed != null) text.replaceFirst(parsed.reference, " ") else text
    return SharedPassage(
        address = parsed?.address,
        passageText = sanitizeSharedText(remainder),
        translationId = stamp.translationId ?: languageTranslation,
    )
}
