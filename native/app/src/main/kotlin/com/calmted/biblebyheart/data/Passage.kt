package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.translations.TranslationText

/**
 * A passage the person learns: an address in a translation, its text and its tags.
 *
 * [updatedAt] moves on every change and decides which copy wins in a sync. A deleted passage
 * stays as a tombstone ([deleted]) so the deletion reaches the other devices; its history stays.
 * When the passage was last trained is not stored here: it is read from the history.
 *
 * An ESV passage keeps no text of its own, so all ESV text on the device stays within the
 * limit of [com.calmted.biblebyheart.translations.EsvAllowance], and a sync carries only its
 * address: its [text] is empty, and its text is the kept or fetched one of its address
 * (see [com.calmted.biblebyheart.translations.PassageTextCache]). The one exception is an ESV
 * verse the person typed by hand: it is [ownText], its [text] is its own, and it counts toward
 * the same limit.
 */
data class Passage(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    /** The record this one was joined into, when a sync found the two were one; its tests count there. */
    val joinedInto: String? = null,
    val createdAt: Long,
    /** The translation's id; null for text the person typed in no listed translation. */
    val translationId: String?,
    val address: Address,
    val text: String,
    val tagIds: List<String> = emptyList(),
    /** The level the person trains at. */
    val level: PassageLevel = PassageLevel.ONE,
    /** The highest level the history has earned. */
    val maxLevel: PassageLevel = PassageLevel.ONE,
    /** A higher level is earned and not yet taken. */
    val levelUpAvailable: Boolean = false,
    /** When each level was first reached, in epoch milliseconds. */
    val levelReachedAt: Map<PassageLevel, Long> = emptyMap(),
    /** The passage is due again this many days after its last training; null for never. */
    val repeatEveryDays: Int? = null,
    val repeatReminderOn: Boolean = false,
    /** The passage list shows the passage's whole text; otherwise only its first line. */
    val collapsed: Boolean = false,
    /** The text is a verse the person typed by hand in ESV, kept as its own. */
    val ownText: Boolean = false,
) {
    init {
        require(translationId != TranslationText.ESV || text.isEmpty() || ownText) { "ESV passage $id keeps no text of its own" }
        require(!ownText || translationId == TranslationText.ESV) { "passage $id is own text in ESV only" }
    }
}
