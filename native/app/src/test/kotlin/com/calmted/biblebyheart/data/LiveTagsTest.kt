package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.settings.SettingsPage
import com.calmted.biblebyheart.settings.TagsPage
import com.calmted.biblebyheart.settings.TrainModeEdit
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveTagsTest {
    private val gospel = Tag("g", 1L, name = "Gospel")
    private val love = Tag("l", 1L, name = "Love")
    private val hello = Tag("h", 1L, name = "hello")
    private val selected = Tag("s", 1L, name = "Selected")
    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)
    private val gone = Tag("x", 1L, deleted = true, name = "Gone")
    private val saved = listOf(gospel, archive, love, hello, selected, gone)

    private fun passage(id: String, tagIds: List<String>, deleted: Boolean = false) =
        Passage(id, 1L, deleted = deleted, createdAt = 1L, translationId = null, address = Address(42, 3, 16), text = "", tagIds = tagIds)

    private val passages = listOf(
        passage("p1", listOf("l", "a")),
        passage("p2", emptyList()),
        passage("p3", listOf("g", "x"), deleted = true),
    )

    @Test
    fun aTagLivesWhileALivePassageCarriesItAndTheSwipeTagAlways() {
        assertEquals(listOf(archive, love), LiveTags.of(saved, passages, swipeTagId = null))
        assertEquals(listOf(archive, love, selected), LiveTags.of(saved, passages, swipeTagId = "s"))
        assertEquals(emptyList<Tag>(), LiveTags.of(saved, emptyList(), swipeTagId = "x"))
    }

    @Test
    fun aTagNoPassageCarriesIsGoneFromTheSwipeChoiceAndTheTagsPageToo() {
        val live = LiveTags.of(saved, passages, swipeTagId = "s")
        assertEquals(listOf(love, selected), SettingsPage.of(Settings(swipeTagId = "s"), live).swipeTags)
        assertEquals(listOf("Love", "Selected"), TagsPage.of(live, passages).tags.map { it.name })
    }

    @Test
    fun theModeEditorOffersTheLiveTagsAndTheOnesTheModeAlreadyUses() {
        val live = LiveTags.of(saved, passages, swipeTagId = null)
        val mode = TrainMode(id = "m", updatedAt = 1L, name = "Mode", excludeTagIds = listOf("h"))
        assertEquals(listOf(love, hello), TrainModeEdit.offered(mode, saved, live))
        assertEquals(listOf(love), TrainModeEdit.offered(mode.copy(excludeTagIds = emptyList()), saved, live))
    }
}
