package com.calmted.biblebyheart.onboarding

import android.os.Bundle
import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.passages.PassageEditorScreen
import com.calmted.biblebyheart.passages.TagChoice
import com.calmted.biblebyheart.translations.TranslationText

/**
 * A passage added by hand in the passage editor while choosing passages: its [passage] in the
 * translation [translationId] (or [com.calmted.biblebyheart.translations.OwnText.ID]) with the
 * tags [tags]. It stays [chosen] until it is let go like any chosen passage, and is saved only
 * with the chosen ones.
 */
data class AddedPassage(
    val translationId: String,
    val passage: ChosenPassage,
    val tags: TagChoice,
    val chosen: Boolean = true,
) {
    /**
     * The passage as [read] reads it back. ESV text is left out: it is kept on the device only in
     * its cache, and an ESV passage is saved without text of its own anyway.
     */
    fun write(): Bundle = Bundle().apply {
        putString(TRANSLATION, translationId)
        putIntArray(ADDRESS, passage.address.numbers())
        putString(TEXT, passage.text.takeIf { translationId != TranslationText.ESV })
        putBoolean(CHOSEN, chosen)
        PassageEditorScreen.saveTags(this, tags)
    }

    companion object {
        private const val TRANSLATION = "translation"
        private const val ADDRESS = "address"
        private const val TEXT = "text"
        private const val CHOSEN = "chosen"

        /** The passage [write] wrote; null when what was written does not make one. */
        fun read(state: Bundle): AddedPassage? {
            val translationId = state.getString(TRANSLATION) ?: return null
            val address = Address.ofNumbers(state.getIntArray(ADDRESS)) ?: return null
            return AddedPassage(
                translationId, ChosenPassage(address, state.getString(TEXT)), PassageEditorScreen.tags(state),
                state.getBoolean(CHOSEN, true),
            )
        }
    }
}
