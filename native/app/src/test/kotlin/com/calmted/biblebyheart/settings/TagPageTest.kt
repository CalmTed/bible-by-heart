package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Test

class TagPageTest {
    private fun passage(id: String, tags: List<String>) =
        Passage(id = id, updatedAt = 0, createdAt = 0, translationId = null, address = Address(0, 1, 1), text = "", tagIds = tags)

    @Test
    fun listsTagsByNameWithTheirPassageCountAndNoArchive() {
        val tags = listOf(
            Tag("b", 0, name = "Zeal"),
            Tag("a", 0, name = "anger"),
            Tag("x", 0, name = Tag.ARCHIVED_NAME),
            Tag("d", 0, deleted = true, name = "Old"),
        )
        val passages = listOf(passage("1", listOf("a", "b")), passage("2", listOf("b")))
        val page = TagsPage.of(tags, passages)
        assertEquals(
            listOf(TagsPage.Line("a", "anger", 1), TagsPage.Line("b", "Zeal", 2)),
            page.tags,
        )
    }

    @Test
    fun noTagsGivesAnEmptyPage() {
        assertEquals(emptyList<TagsPage.Line>(), TagsPage.of(emptyList(), emptyList()).tags)
    }
}
