package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.Settings
import com.calmted.biblebyheart.data.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class SettingsPageTest {
    private val gospel = Tag("t1", 1L, name = "Gospel")
    private val comfort = Tag("t2", 1L, name = "Comfort")
    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)

    @Test
    fun aSwipeCanPutEveryTagButTheArchiveInTheOrderTheyWereMade() {
        val page = SettingsPage.of(Settings(), listOf(gospel, archive, comfort))
        assertEquals(listOf(gospel, comfort), page.swipeTags)
    }

    @Test
    fun theSwipeTagIsTheStoredOne() {
        val page = SettingsPage.of(Settings(swipeTagId = comfort.id), listOf(gospel, comfort))
        assertEquals(comfort, page.swipeTag)
    }

    @Test
    fun aStoredSwipeTagThatIsGoneOrTheArchiveShowsAsNone() {
        assertNull(SettingsPage.of(Settings(swipeTagId = "gone"), listOf(gospel)).swipeTag)
        assertNull(SettingsPage.of(Settings(swipeTagId = archive.id), listOf(gospel, archive)).swipeTag)
    }

    @Test
    fun theReminderTimeIsTheOneRemindersComeAt() {
        val page = SettingsPage(Settings(reminderTime = LocalTime.of(9, 0)), emptyList(), usualTime = LocalTime.of(21, 5))
        assertEquals(LocalTime.of(21, 5), page.reminderTime)
        assertEquals(LocalTime.of(9, 0), page.copy(settings = page.settings.copy(smartReminderTime = false)).reminderTime)
    }
}
