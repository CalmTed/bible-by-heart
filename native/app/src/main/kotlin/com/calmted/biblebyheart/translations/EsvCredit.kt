package com.calmted.biblebyheart.translations

/**
 * The ESV belongs to Crossway, which asks every place that shows its text to name it, with a link
 * to its site ([URL]), and its notice to stand once in the app (the settings' About). Every screen
 * that shows passages' text asks [due]; no other translation tells where its text comes from.
 */
object EsvCredit {
    const val URL = "https://www.esv.org"

    /** Whether a screen showing text in [translationIds] (null for own text) names the ESV's owner. */
    fun due(translationIds: Iterable<String?>): Boolean = TranslationText.ESV in translationIds

    /** [title] of a passage in [translationId] beside its text, among passages of any translation: the ESV's names it. */
    fun named(title: String, translationId: String?): String =
        if (due(listOf(translationId))) "$title · ${ShippedTranslations.of(TranslationText.ESV)?.name}" else title
}
