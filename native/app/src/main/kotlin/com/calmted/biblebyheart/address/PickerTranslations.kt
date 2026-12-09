package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslation

/** Which translations an address picker offers, and which ones a picker can be at. */
object PickerTranslations {
    /**
     * The translations the picker lists before own text, as id and name: the shipped ones in their
     * order, then the translations the person named that are not deleted.
     */
    fun offered(shipped: List<ShippedTranslation>, named: Map<String, NamedTranslation>): List<Pair<String, String>> =
        shipped.map { it.id to it.name } + named.values.filter { !it.deleted }.map { it.id to it.name }

    /**
     * Whether a picker can be at [id]: own text, a shipped translation, or any translation the person
     * named, deleted ones included, since a passage of a deleted one keeps its translation.
     */
    fun offers(id: String, shipped: List<ShippedTranslation>, named: Map<String, NamedTranslation>): Boolean =
        id == OwnText.ID || shipped.any { it.id == id } || id in named
}
