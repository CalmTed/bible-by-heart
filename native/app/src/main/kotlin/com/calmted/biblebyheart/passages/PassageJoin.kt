package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/**
 * The one rule for joining two passages into one: the first keeps its address, text, level and
 * history, and takes the other's tags; the other goes to the archive and keeps its own history.
 * Nothing is deleted, so taking the other out of the archive undoes the archiving.
 */
object PassageJoin {
    /**
     * The passages [first] can be joined with among [passages]: every other live passage that is
     * not archived (an archived one is out of the way already), in the order [passages] has.
     */
    fun choices(first: String, passages: List<ListedPassage>): List<ListedPassage> =
        passages.filter { it.id != first && !it.archived }

    /** The tags the first passage carries after the join: its own [firstTagIds], then the other's [otherTagIds] but an archive tag among [archiveTagIds]. */
    fun tagIds(firstTagIds: List<String>, otherTagIds: List<String>, archiveTagIds: Set<String>): List<String> =
        (firstTagIds + otherTagIds.filter { it !in archiveTagIds }).distinct()

    /** The ids of the tags [tags] holds that put a passage in the archive. */
    fun archiveTagIds(tags: List<Tag>): Set<String> = tags.filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }

    /**
     * Joins the passage [otherId] into the passage [firstId] as [tagIds] says, the other archived as
     * [TagChoice.archived] does, whole or not at all; returns the first as stored, or null when
     * either is gone or they are the same. Disk work: run it through [Storage].
     */
    fun join(parts: Storage.Parts, firstId: String, otherId: String): Passage? {
        if (firstId == otherId) return null
        return parts.inTransaction {
            val first = parts.passages.get(firstId) ?: return@inTransaction null
            val other = parts.passages.get(otherId) ?: return@inTransaction null
            val tagIds = tagIds(first.tagIds, other.tagIds, archiveTagIds(parts.tags.all()))
            val joined = if (tagIds == first.tagIds) first else parts.passages.save(first.copy(tagIds = tagIds))
            val archived = TagChoice.archived(parts, other.tagIds, on = true)
            if (archived != other.tagIds) parts.passages.save(other.copy(tagIds = archived))
            joined
        }
    }
}
