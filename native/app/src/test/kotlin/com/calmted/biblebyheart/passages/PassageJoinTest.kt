package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Test

class PassageJoinTest {
    private fun listed(id: String, archived: Boolean = false) = ListedPassage(
        id = id, address = Address(42, 3, 16), title = id, interfaceTitle = id, text = "", tagNames = emptyList(), tagIds = emptyList(),
        archived = archived, translationId = null, wholeText = false, level = PassageLevel.ONE, maxLevel = PassageLevel.ONE,
        createdAt = 1L, trainedAt = null,
    )

    @Test
    fun aPassageIsJoinedWithEveryOtherPassageThatIsNotArchivedInTheListsOrder() {
        val passages = listOf(listed("genesis"), listed("john"), listed("old", archived = true), listed("romans"))

        assertEquals(listOf("genesis", "romans"), PassageJoin.choices("john", passages).map { it.id })
    }

    @Test
    fun theFirstKeepsItsTagsAndTakesTheOthersButNotTheArchive() {
        val joined = PassageJoin.tagIds(listOf("hope", "faith"), listOf("faith", "archive", "love"), setOf("archive"))

        assertEquals(listOf("hope", "faith", "love"), joined)
    }

    @Test
    fun anArchivedFirstStaysArchived() {
        assertEquals(listOf("archive", "love"), PassageJoin.tagIds(listOf("archive"), listOf("love"), setOf("archive")))
    }

    @Test
    fun theArchiveTagsAreKnownByTheirName() {
        val tags = listOf(Tag("a", 0, name = Tag.ARCHIVED_NAME), Tag("h", 0, name = "Hope"), Tag("b", 0, name = Tag.ARCHIVED_NAME))

        assertEquals(setOf("a", "b"), PassageJoin.archiveTagIds(tags))
    }

    @Test
    fun aRowShowsTheStartOfALongTextCutAtAWord() {
        assertEquals("For God so loved the world", JoinSheet.preview("  For God so\nloved the world "))
        val long = "For God so loved the world, that he gave his only begotten Son, that whosoever believeth"
        assertEquals("For God so loved the world, that he gave his only begotten…", JoinSheet.preview(long))
    }
}
