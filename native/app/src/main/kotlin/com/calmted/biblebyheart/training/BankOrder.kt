package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.translations.ShippedTranslations
import java.text.Collator
import java.util.Locale

/**
 * The order of a bank of missing words: alphabetical as a reader of the passage's language
 * orders them (a shipped translation's language; own text's, the phone's), so one passage gives
 * the same bank on every phone and on both platforms. Equal ones keep their order.
 */
object BankOrder {
    fun <T> sorted(items: List<T>, passage: Passage, text: (T) -> String): List<T> {
        val language = passage.translationId?.let { ShippedTranslations.of(it)?.language }
        val collator = if (language == null) Collator.getInstance() else Collator.getInstance(Locale.forLanguageTag(language.code))
        return items.sortedWith(compareBy(collator, text))
    }
}
