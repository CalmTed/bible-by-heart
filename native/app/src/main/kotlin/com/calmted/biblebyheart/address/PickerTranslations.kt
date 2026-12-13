package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation

/** Which translations an address picker offers, and which ones a picker can be at. */
object PickerTranslations {
    /** The translations the picker lists before own text, as id and name: the shipped ones in their order. */
    fun offered(shipped: List<ShippedTranslation>): List<Pair<String, String>> = shipped.map { it.id to it.name }

    /** Whether a picker can be at [id]: own text or a shipped translation. */
    fun offers(id: String, shipped: List<ShippedTranslation>): Boolean = id == OwnText.ID || shipped.any { it.id == id }
}
