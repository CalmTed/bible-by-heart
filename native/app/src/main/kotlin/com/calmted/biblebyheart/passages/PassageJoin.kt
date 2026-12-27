package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.translations.TranslationText

/**
 * The one rule for joining two passages into one longer passage: it spans the verses of both, with
 * both texts in Bible order, the tags of both and the lower of their levels. The two go to the
 * archive and keep their own text and history, so nothing is lost: taking them out of the archive
 * undoes the join. Only passages of one translation whose verses follow one another can be joined.
 */
object PassageJoin {
    /**
     * The passages the one with the id [first] can be joined with among [passages]: those that
     * [fit] it, in the order [passages] has. An archived passage is out of the way: it is not
     * offered, and nothing is offered to it.
     */
    fun choices(first: String, passages: List<ListedPassage>): List<ListedPassage> {
        val passage = passages.firstOrNull { it.id == first && !it.archived } ?: return emptyList()
        return passages.filter {
            !it.archived && fit(passage.address, passage.translationId, it.address, it.translationId) &&
                hasText(passage.translationId, passage.text) && hasText(it.translationId, it.text)
        }
    }

    /** Whether two passages can be joined: the same translation, and one starts on the verse right after the other ends. */
    private fun fit(address: Address, translationId: String?, otherAddress: Address, otherTranslationId: String?): Boolean =
        translationId == otherTranslationId && address.isNextTo(otherAddress, Numbering.of(translationId))

    /** Whether a passage has the text a join needs: the ESV's is fetched for the new address instead. */
    private fun hasText(translationId: String?, text: String): Boolean = translationId == TranslationText.ESV || text.isNotBlank()

    /** The passage [first] and [other] make, with the id [id], made at [now]; its tags leave out [archiveTagIds]. */
    fun joined(first: Passage, other: Passage, archiveTagIds: Set<String>, id: String, now: Long): Passage {
        val (before, after) = if (first.address <= other.address) first to other else other to first
        val level = minOf(first.level, other.level)
        val maxLevel = minOf(first.maxLevel, other.maxLevel)
        return Passage(
            id = id,
            updatedAt = 0,
            createdAt = now,
            translationId = first.translationId,
            address = first.address.spanWith(other.address),
            // An ESV passage keeps no text of its own: the new address's is fetched.
            text = if (first.translationId == TranslationText.ESV) "" else "${before.text.trim()} ${after.text.trim()}",
            tagIds = (first.tagIds + other.tagIds).distinct().filter { it !in archiveTagIds },
            level = level,
            maxLevel = maxLevel,
            // A level earned and waiting still waits; one the person stepped below by hand does not.
            levelUpAvailable = level < maxLevel && listOf(first, other).filter { it.level == level }.all { it.levelUpAvailable },
            levelReachedAt = PassageLevel.entries.filter { it <= maxLevel }.mapNotNull { level ->
                val times = listOfNotNull(first.levelReachedAt[level], other.levelReachedAt[level])
                times.maxOrNull()?.let { level to it }
            }.toMap(),
            repeatEveryDays = listOfNotNull(first.repeatEveryDays, other.repeatEveryDays).minOrNull(),
            repeatReminderOn = first.repeatReminderOn || other.repeatReminderOn,
            collapsed = first.collapsed,
        )
    }

    /** The ids of the tags [tags] holds that put a passage in the archive. */
    fun archiveTagIds(tags: List<Tag>): Set<String> = tags.filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }

    /**
     * Joins the passages [firstId] and [otherId] as [joined] says at [now] and archives both as
     * [TagChoice.archived] does, whole or not at all; returns the new passage as stored, or null
     * when either is gone or archived, or they do not [fit]. Disk work: run it through [Storage].
     */
    fun join(parts: Storage.Parts, firstId: String, otherId: String, now: Long, newId: () -> String = RecordId::random): Passage? =
        parts.inTransaction {
            val first = parts.passages.get(firstId) ?: return@inTransaction null
            val other = parts.passages.get(otherId) ?: return@inTransaction null
            val archives = archiveTagIds(parts.tags.all())
            val both = listOf(first, other)
            if (both.any { passage -> passage.tagIds.any { it in archives } || !hasText(passage.translationId, passage.text) }) return@inTransaction null
            if (!fit(first.address, first.translationId, other.address, other.translationId)) return@inTransaction null
            val joined = parts.passages.save(joined(first, other, archives, newId(), now))
            both.forEach { parts.passages.save(it.copy(tagIds = TagChoice.archived(parts, it.tagIds, on = true))) }
            joined
        }
}
