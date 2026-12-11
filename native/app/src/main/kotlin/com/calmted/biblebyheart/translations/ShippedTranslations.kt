package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.ui.AppLanguage
import java.util.Locale

/**
 * A translation bbh-api serves text for, under [id]. [name] is its own short title.
 */
data class ShippedTranslation(
    val id: String,
    val name: String,
    val language: BookNameLanguage,
)

/**
 * The translations the app offers with a text source, and which one a person starts with.
 * Every list of translations is offered in [inOrder].
 */
object ShippedTranslations {
    const val TURKONIAK = "ukr-turk"
    const val SYNODAL = "rus-syn"
    const val KJV = "eng-kjv"

    val ALL: List<ShippedTranslation> = listOf(
        ShippedTranslation(TURKONIAK, "Турконяк", BookNameLanguage.UKRAINIAN),
        ShippedTranslation("ukr-ogi", "Огієнко", BookNameLanguage.UKRAINIAN),
        ShippedTranslation("ukr-hom", "Хоменко", BookNameLanguage.UKRAINIAN),
        ShippedTranslation("ukr-kul", "Куліш і Пулюй", BookNameLanguage.UKRAINIAN),
        ShippedTranslation(KJV, "KJV", BookNameLanguage.ENGLISH),
        ShippedTranslation(TranslationText.ESV, "ESV", BookNameLanguage.ENGLISH),
        ShippedTranslation(SYNODAL, "Синодальний", BookNameLanguage.RUSSIAN),
    )

    fun of(id: String): ShippedTranslation? = ALL.firstOrNull { it.id == id }

    /**
     * The translation a person whose phone's first language is [phoneLanguage] starts with:
     * Турконяк on a Ukrainian phone, the Synodal on a Russian one, otherwise the KJV.
     */
    fun defaultFor(phoneLanguage: String?): String = when (phoneLanguage?.lowercase(Locale.ROOT)) {
        "uk" -> TURKONIAK
        "ru" -> SYNODAL
        else -> KJV
    }

    /**
     * The translation a new passage starts in: [stored] when it is one offered, else the one
     * [defaultFor] gives for the language the interface speaks: [interfaceChosen] when the person
     * chose one in settings, else the phone's first language [phoneLanguage].
     */
    fun chosen(stored: String?, interfaceChosen: AppLanguage?, phoneLanguage: String?): String =
        stored?.takeIf { of(it) != null } ?: defaultFor(interfaceChosen?.code ?: phoneLanguage)

    /**
     * All of them, those in [first] ahead of the rest, the Russian ones always at the bottom.
     * Within each group they keep the order of [ALL].
     */
    fun inOrder(first: BookNameLanguage): List<ShippedTranslation> = ALL.sortedBy {
        when (it.language) {
            BookNameLanguage.RUSSIAN -> 2
            first -> 0
            else -> 1
        }
    }
}
