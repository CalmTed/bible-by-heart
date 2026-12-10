package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.training.RepeatEvery
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.TranslationText

/**
 * A saved passage as the passage editor opens it, and as the editor leaves it: [translationId] is
 * the editor's ([OwnText.ID] for own text), [edited] holds the saved text as text of its own until
 * the translation's text comes and shows whether it is the same, [tags] the passage's tags, [level]
 * the level it is trained at, [repeatEveryDays] how many days it is repeated every (null for not repeated).
 */
data class SavedPassageEdit(
    val translationId: String,
    val address: Address,
    val edited: EditedText,
    val tags: TagChoice,
    val level: PassageLevel,
    val repeatEveryDays: Int?,
) {
    /**
     * Whether this differs from [saved], so leaving without Save loses something. An ESV
     * passage keeps no text of its own, so its text is never a change.
     */
    fun differsFrom(saved: Passage): Boolean =
        OwnText.storedId(translationId) != saved.translationId ||
            address != saved.address ||
            (translationId != TranslationText.ESV && edited.text != saved.text) ||
            tags.newNames.isNotEmpty() ||
            tags.archive != null ||
            tags.chosenIds.toSet() != saved.tagIds.toSet() ||
            level != saved.level ||
            repeatEveryDays != RepeatEvery.days(saved)

    companion object {
        fun of(saved: Passage): SavedPassageEdit = SavedPassageEdit(
            translationId = saved.translationId ?: OwnText.ID,
            address = saved.address,
            // An ESV passage keeps no text: its text comes like any translation's.
            edited = EditedText(own = saved.text.takeIf { saved.translationId != TranslationText.ESV }),
            tags = TagChoice(chosenIds = saved.tagIds),
            level = saved.level,
            repeatEveryDays = RepeatEvery.days(saved),
        )

        /** The levels [saved] can be trained at: those its history has earned. */
        fun pickable(saved: Passage): List<PassageLevel> = PassageLevel.entries.filter { it <= saved.maxLevel }

        /** The level [saved] has earned and not yet taken, while [level] is below it; null when there is none. */
        fun ready(saved: Passage, level: PassageLevel): PassageLevel? =
            saved.maxLevel.takeIf { saved.levelUpAvailable && level < it }

        /**
         * [saved] changed to [text] at [address] in [translationId] (the editor's) with the tags
         * [tagIds], trained at [level], or at its own level when that is null or not earned, repeated every
         * [repeatEveryDays] days (not repeated when null); its highest level and its history stay, the level as
         * [leveled] sets it, and a repeat left as it was stays stored as it was. An ESV passage keeps no text.
         */
        fun changed(
            saved: Passage, translationId: String, address: Address, text: String, tagIds: List<String>, level: PassageLevel?,
            repeatEveryDays: Int?, ownText: Boolean = false,
        ): Passage {
            val stored = OwnText.storedId(translationId)
            val esvOwn = stored == TranslationText.ESV && ownText
            val leveled = leveled(saved, level)
            val repeated = if (repeatEveryDays == RepeatEvery.days(saved)) leveled else RepeatEvery.set(leveled, repeatEveryDays)
            return repeated.copy(
                translationId = stored,
                address = address,
                text = if (stored == TranslationText.ESV) (if (esvOwn) text else "") else text,
                tagIds = tagIds,
                ownText = esvOwn,
            )
        }

        /**
         * [saved] trained at [level], or at its own level when that is null or not earned; nothing
         * else changes. A level picked is the earned level taken or passed by, so it is no longer offered.
         */
        fun leveled(saved: Passage, level: PassageLevel?): Passage {
            val trained = level?.takeIf { it <= saved.maxLevel } ?: saved.level
            return saved.copy(level = trained, levelUpAvailable = saved.levelUpAvailable && trained == saved.level)
        }
    }
}
