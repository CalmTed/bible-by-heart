package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address

/**
 * A passage the person learns: an address in a translation, its text and its tags.
 *
 * [updatedAt] moves on every change and decides which copy wins in a sync. A deleted passage
 * stays as a tombstone ([deleted]) so the deletion reaches the other devices; its history stays.
 * When the passage was last trained is not stored here: it is read from the history.
 */
data class Passage(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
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
    /** The list shows the passage folded to its address. */
    val collapsed: Boolean = false,
)
