package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.LiveTags
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag

/** The tags settings lists: each live tag ([LiveTags]), by name, with how many passages carry it. The archive is not listed. */
data class TagsPage(val tags: List<Line>) {
    data class Line(val id: String, val name: String, val passages: Int)

    companion object {
        /** The page for [tags] and [passages]; pure, so it is tested without a database. */
        fun of(tags: List<Tag>, passages: List<Passage>): TagsPage = TagsPage(
            tags.filter { !it.deleted && !it.name.equals(Tag.ARCHIVED_NAME, ignoreCase = true) }
                .sortedBy { it.name.lowercase() }
                .map { tag -> Line(tag.id, tag.name, passages.count { !it.deleted && tag.id in it.tagIds }) },
        )

        /** Reads the page. Disk work: run it through [Storage]. */
        fun load(parts: Storage.Parts, selectedName: String): TagsPage = of(LiveTags.of(parts, selectedName), parts.passages.all())
    }
}
