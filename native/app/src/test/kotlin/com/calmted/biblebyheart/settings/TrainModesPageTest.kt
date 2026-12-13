package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.TrainMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainModesPageTest {
    private val daily = TrainMode(id = "daily", updatedAt = 1L, name = "Daily")
    private val weekly = TrainMode(id = "weekly", updatedAt = 1L, name = "Weekly")
    private val paused = TrainMode(id = "paused", updatedAt = 1L, name = "Paused", enabled = false)

    private fun page(vararg modes: TrainMode, activeId: String? = null) =
        TrainModesPage.of(modes.toList(), passages = emptyList(), developerMode = false, activeId = activeId)

    @Test
    fun theModesAreListedInTheOrderStoredWithTheirNamesAndEnabledState() {
        val lines = page(daily, paused).modes
        assertEquals(listOf("daily", "paused"), lines.map { it.id })
        assertEquals(listOf(true, false), lines.map { it.enabled })
        assertEquals("Daily", lines[0].name)
    }

    @Test
    fun aSessionStartsWithTheChosenModeWhenItIsEnabled() {
        assertEquals("weekly", page(daily, weekly, activeId = "weekly").startingId)
    }

    @Test
    fun aSessionStartsWithTheFirstEnabledModeWhenNoneIsChosenOrTheChosenOneIsDisabledOrGone() {
        assertEquals("daily", page(daily, weekly).startingId)
        assertEquals("daily", page(daily, weekly, activeId = "gone").startingId)
        assertEquals("daily", page(daily, paused, activeId = "paused").startingId)
    }

    @Test
    fun noSessionStartsWhenNoModeIsEnabled() {
        assertNull(page(paused).startingId)
        assertNull(page().startingId)
    }

    @Test
    fun aNewModeIsEnabledAndNamedAsGiven() {
        val mode = TrainModesPage.newMode(listOf(daily), "New mode", now = 5L) { "fresh" }
        assertEquals(TrainMode(id = "fresh", updatedAt = 5L, name = "New mode"), mode)
    }

    @Test
    fun noModeIsAddedToAPageThatHoldsFiveModes() {
        val five = (1..TrainModesPage.MAX_MODES).map { TrainMode(id = "m$it", updatedAt = 1L, name = "m$it") }
        assertNull(TrainModesPage.newMode(five, "New mode", now = 5L) { "sixth" })
        assertFalse(page(*five.toTypedArray()).canAdd)
    }

    @Test
    fun aPageWithRoomAcceptsAMode() {
        assertTrue(page(daily, weekly).canAdd)
        assertTrue(page().canAdd)
    }
}
