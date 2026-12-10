package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TagNames
import com.calmted.biblebyheart.data.TrainMode

/**
 * One tag's screen: its passages, the tagged ones first, each with whether it carries the tag, and
 * the train modes that include or leave out the tag, so the person sees where it is used.
 */
data class TagDetail(val tag: Tag, val passages: List<Line>, val modes: List<ModeUse>) {
    data class Line(val id: String, val address: Address, val translationId: String?, val tagged: Boolean)

    /** A train mode [id] named [name] that uses the tag: it [include]s the tag, or leaves it out. */
    data class ModeUse(val id: String, val name: String, val include: Boolean)

    companion object {
        /** The screen's content for [tag]; pure, so it is tested without a database. */
        fun of(tag: Tag, passages: List<Passage>, modes: List<TrainMode>): TagDetail = TagDetail(
            tag = tag,
            passages = passages.filter { !it.deleted }
                .sortedWith(compareBy({ tag.id !in it.tagIds }, { it.address.book }, { it.address.startChapter }, { it.address.startVerse }))
                .map { Line(it.id, it.address, it.translationId, tag.id in it.tagIds) },
            modes = modes.filter { !it.deleted && (tag.id in it.includeTagIds || tag.id in it.excludeTagIds) }
                .map { ModeUse(it.id, it.name, include = tag.id in it.includeTagIds) },
        )

        /**
         * Reads the screen for the tag [id], the built-in one named [selectedName]; null when there
         * is no such tag. Disk work: run it through [Storage].
         */
        fun load(parts: Storage.Parts, id: String, selectedName: String): TagDetail? =
            parts.tags.get(id)?.let { of(TagNames.shown(it, selectedName), parts.passages.all(), parts.trainModes.all()) }

        /**
         * Puts the tag [tagId] on the passage [passageId] when [on], or takes it off; returns whether the
         * passage was there. Disk work: run it through [Storage].
         */
        fun setTagged(parts: Storage.Parts, tagId: String, passageId: String, on: Boolean): Boolean = parts.inTransaction {
            val passage = parts.passages.get(passageId) ?: return@inTransaction false
            val ids = if (on) (passage.tagIds + tagId).distinct() else passage.tagIds - tagId
            if (ids != passage.tagIds) parts.passages.save(passage.copy(tagIds = ids))
            true
        }
    }
}
