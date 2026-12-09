package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TrainMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagDetailTest {
    private val tag = Tag("t1", 0, name = "Faith")

    private fun passage(id: String, book: Int, chapter: Int, verse: Int, tags: List<String> = emptyList(), deleted: Boolean = false) =
        Passage(
            id = id, updatedAt = 0, deleted = deleted, createdAt = 0, translationId = null,
            address = Address(book, chapter, verse), text = "", tagIds = tags,
        )

    @Test
    fun taggedPassagesComeFirstThenByAddress() {
        val detail = TagDetail.of(
            tag,
            listOf(passage("a", 0, 1, 1), passage("b", 0, 2, 1, listOf("t1")), passage("c", 0, 1, 2, listOf("t1"))),
            emptyList(),
        )
        assertEquals(listOf("c", "b", "a"), detail.passages.map { it.id })
        assertEquals(listOf(true, true, false), detail.passages.map { it.tagged })
    }

    @Test
    fun deletedPassagesAreNotListed() {
        val detail = TagDetail.of(tag, listOf(passage("a", 0, 1, 1, listOf("t1"), deleted = true)), emptyList())
        assertTrue(detail.passages.isEmpty())
    }

    @Test
    fun modesShowIncludeOrLeaveOut() {
        val including = TrainMode(id = "m1", updatedAt = 0, name = "Mine", includeTagIds = listOf("t1"))
        val leaving = TrainMode(id = "m2", updatedAt = 0, name = "Rest", excludeTagIds = listOf("t1"))
        val unrelated = TrainMode(id = "m3", updatedAt = 0, name = "Other", includeTagIds = listOf("t9"))
        val deleted = TrainMode(id = "m4", updatedAt = 0, deleted = true, name = "Gone", includeTagIds = listOf("t1"))
        val detail = TagDetail.of(tag, emptyList(), listOf(including, leaving, unrelated, deleted))
        assertEquals(
            listOf(TagDetail.ModeUse("m1", "Mine", include = true), TagDetail.ModeUse("m2", "Rest", include = false)),
            detail.modes,
        )
    }

    @Test
    fun noPassagesAndNoModesWhenNothingUsesTheTag() {
        val detail = TagDetail.of(tag, emptyList(), emptyList())
        assertTrue(detail.passages.isEmpty())
        assertFalse(detail.modes.any())
    }
}
