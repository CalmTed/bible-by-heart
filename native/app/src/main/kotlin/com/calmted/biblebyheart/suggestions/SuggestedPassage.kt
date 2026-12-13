package com.calmted.biblebyheart.suggestions

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering

/**
 * A passage the app suggests learning. Translations number their verses differently (Psalm 23
 * is Psalm 22 in the Greek-based numbering), so the passage carries its address in each
 * numbering the dataset covers, and none where that translation does not have the passage.
 */
data class SuggestedPassage(
    val id: String,
    val theme: SuggestionTheme,
    /** By numbering: [KJV_NUMBERING] or the id of a translation with a numbering of its own. */
    val addresses: Map<String, Address>,
) {
    /**
     * The passage's address in the translation [translationId], or null when that translation
     * lacks the passage or numbers its verses in a way the dataset does not cover.
     */
    fun addressIn(translationId: String): Address? =
        if (Numbering.of(translationId) === Numbering.KJV) addresses[KJV_NUMBERING] else addresses[translationId]

    companion object {
        /** The numbering of every translation with no table of its own: ESV, the KJV, a named one. */
        const val KJV_NUMBERING = "kjv"
    }
}
