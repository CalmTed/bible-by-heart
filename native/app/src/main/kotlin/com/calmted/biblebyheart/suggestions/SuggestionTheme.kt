package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.data.BookNameLanguage

/**
 * The topic a suggested passage belongs to, so a picker can group passages and lean towards the
 * topics a person keeps choosing. Topics name a situation or a goal someone brings to scripture
 * (suffering, purity, who I am in Christ), never a bare subject. They come with the dataset, in
 * the order they are shown: [code] is how its passages name one, [english] and [ukrainian] how it
 * reads.
 */
data class SuggestionTheme(val code: String, private val english: String, private val ukrainian: String) {
    /** Its name in the language of the interface, whatever the translation. */
    fun name(interfaceLanguage: BookNameLanguage): String =
        if (interfaceLanguage == BookNameLanguage.ENGLISH) english else ukrainian
}
