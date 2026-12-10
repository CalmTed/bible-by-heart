package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.passages.TagChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwipeTagAddTest {
    private val gospel = Tag("t1", 1L, name = "Gospel")
    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)

    @Test
    fun aNewNameMakesATagOfItsOwn() {
        val made = SwipeTagAdd.made(listOf(gospel), "  Hope  ", "Selected") { "t2" }
        assertEquals(SwipeTagAdd.Made("t2", Tag("t2", 0, name = "Hope")), made)
    }

    @Test
    fun aSavedTagOfTheSameNameInAnyCaseIsUsedInstead() {
        val made = SwipeTagAdd.made(listOf(gospel), "GOSPEL", "Selected") { "unused" }
        assertEquals(SwipeTagAdd.Made(gospel.id, null), made)
    }

    @Test
    fun aDeletedTagOfTheSameNameIsNotUsed() {
        val deleted = gospel.copy(deleted = true)
        val made = SwipeTagAdd.made(listOf(deleted), "Gospel", "Selected") { "t2" }
        assertEquals("t2", made?.id)
    }

    @Test
    fun theArchiveAndABlankNameMakeNothing() {
        assertNull(SwipeTagAdd.made(listOf(archive), "   ", "Selected") { "t2" })
        assertNull(SwipeTagAdd.made(listOf(archive), Tag.ARCHIVED_NAME, "Selected") { "t2" })
    }

    @Test
    fun aLongNameIsCutToTheTagNameLimit() {
        val made = SwipeTagAdd.made(emptyList(), "x".repeat(TagChoice.MAX_NAME + 5), "Selected") { "t2" }
        assertEquals(TagChoice.MAX_NAME, made?.tag?.name?.length)
    }
}
