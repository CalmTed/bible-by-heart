package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.PassageTextCache
import com.calmted.biblebyheart.translations.TranslationText

/** A passage chosen in onboarding: its [address] and the [text] the picker has for it, null when none came. */
data class ChosenPassage(val address: Address, val text: String?)

/**
 * The passages a person chose in onboarding, saved as the passages they learn, in the order they
 * were chosen. A passage already saved in the same translation and address is not saved twice,
 * so a start tapped again after the app was closed mid-way adds nothing new.
 */
object OnboardingStart {
    /**
     * The passages to save for [chosen] in [translationId] (null for own text), given those already [saved]. An ESV
     * passage keeps no text of its own; any other keeps the text the picker had, which is the
     * bundled one: the ESV is the only translation the picker offers passages in without it.
     * Each carries the tags [tagIds]. Their creation times lie a millisecond apart, the last chosen
     * at [now], so the newest-first order lists them by when they were chosen.
     */
    fun passages(
        translationId: String?,
        chosen: List<ChosenPassage>,
        saved: List<Passage>,
        now: Long,
        tagIds: List<String> = emptyList(),
        newId: () -> String = RecordId::random,
    ): List<Passage> {
        // Own text at a saved address is another wording, never the same passage.
        val taken = saved.filter { translationId != null && it.translationId == translationId }.mapTo(HashSet()) { it.address }
        val added = chosen.filter { translationId == null || taken.add(it.address) }
        return added.mapIndexed { index, passage ->
            Passage(
                id = newId(),
                updatedAt = now,
                createdAt = now - (added.size - 1 - index),
                translationId = translationId,
                address = passage.address,
                text = if (translationId == TranslationText.ESV) "" else passage.text.orEmpty(),
                tagIds = tagIds,
            )
        }
    }

    /**
     * Saves [chosen] in [translationId] with the tags [tagIds], whole or not at all, and returns the passages it added.
     * ESV text the picker had fetched is kept on the device as for any saved ESV passage, so the
     * first training needs no network for it. Disk work: run it through [Storage].
     */
    fun save(
        parts: Storage.Parts,
        translationId: String?,
        chosen: List<ChosenPassage>,
        now: Long,
        tagIds: List<String> = emptyList(),
    ): List<Passage> =
        parts.inTransaction {
            val added = passages(translationId, chosen, parts.passages.all(), now, tagIds).map(parts.passages::save)
            if (translationId == TranslationText.ESV) {
                val cache = PassageTextCache(parts)
                chosen.forEach { passage -> passage.text?.let { cache.keep(TranslationText.ESV, passage.address, it) } }
            }
            added
        }

    /**
     * Saves a passage made in the passage editor with its tags, its new tags made with it, whole or
     * not at all. A passage already saved is not added again, and its new tags are not made either.
     * Own text is saved with no translation, and at a saved address it is another wording, so it is
     * always added. Typed tag names match as [com.calmted.biblebyheart.data.TagNames] shows them, the
     * built-in tag named [selectedName]. Disk work: run it through [Storage].
     */
    fun saveAdded(parts: Storage.Parts, added: AddedPassage, now: Long, selectedName: String) {
        val stored = OwnText.storedId(added.translationId)
        parts.inTransaction {
            val saved = stored != null && parts.passages.all().any { it.translationId == stored && it.address == added.passage.address }
            if (!saved) {
                val tagIds = added.tags.save(parts, selectedName)
                if (stored == TranslationText.ESV) saveTypedEsv(parts, added.passage, now, tagIds)
                else save(parts, stored, listOf(added.passage), now, tagIds)
            }
        }
    }

    /**
     * Saves an ESV passage the person typed: its text is the passage's own, flagged, when it fits the ESV
     * limit; otherwise the passage keeps no text and its text is fetched as for any ESV passage.
     */
    private fun saveTypedEsv(parts: Storage.Parts, typed: ChosenPassage, now: Long, tagIds: List<String>) {
        val text = typed.text.orEmpty()
        val ownText = text.isNotEmpty() && PassageTextCache(parts).keepOwnText(null, typed.address)
        parts.passages.save(
            Passage(
                id = RecordId.random(),
                updatedAt = now,
                createdAt = now,
                translationId = TranslationText.ESV,
                address = typed.address,
                text = if (ownText) text else "",
                tagIds = tagIds,
                ownText = ownText,
            ),
        )
    }

    /**
     * Saves the passages [added] by hand and still chosen, then those chosen among the suggestions in
     * [translationId], all of them or none. A suggestion at the address of one added by hand is that
     * passage already, so the text and tags given by hand are the ones kept; the built-in tag is
     * named [selectedName]. Disk work: run it through [Storage].
     */
    fun saveAll(parts: Storage.Parts, translationId: String, chosen: List<ChosenPassage>, added: List<AddedPassage>, now: Long, selectedName: String) {
        parts.inTransaction {
            added.filter { it.chosen }.forEach { saveAdded(parts, it, now, selectedName) }
            save(parts, translationId, chosen, now)
        }
    }
}
