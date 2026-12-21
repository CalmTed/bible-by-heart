package com.calmted.biblebyheart.settings

import com.calmted.biblebyheart.data.TrainMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainModeEditTest {
    @Test
    fun aModeThatShipsWithTheAppCannotBeDeleted() {
        assertFalse(TrainModeEdit.canDelete(TrainMode(id = "built", updatedAt = 1L, name = "Daily", builtIn = true)))
    }

    @Test
    fun aModeTheUserMadeCanBeDeleted() {
        assertTrue(TrainModeEdit.canDelete(TrainMode(id = "mine", updatedAt = 1L, name = "Mine")))
    }

    @Test
    fun theSessionLengthsStartWithAllPassagesAndCoverFiveToNineteenTests() {
        assertNull(TrainModeEdit.LENGTHS.first())
        assertEquals((5..19).toList(), TrainModeEdit.LENGTHS.drop(1))
    }

    @Test
    fun theDefaultSessionLengthIsOneOfTheLengthsOffered() {
        assertTrue(TrainModeEdit.LENGTHS.contains(TrainMode.DEFAULT_SESSION_LENGTH))
    }

    @Test
    fun theLevelsStartWithEachPassagesOwnLevelAndCoverFiveLevels() {
        assertNull(TrainModeEdit.LEVELS.first())
        assertEquals(5, TrainModeEdit.LEVELS.drop(1).size)
    }

    @Test
    fun includingATagAgainTakesItOffTheIncludedList() {
        val mode = TrainMode(id = "m", updatedAt = 1L, name = "Mine")
        val included = TrainModeEdit.toggleInclude(mode, "faith")
        assertEquals(listOf("faith"), included.includeTagIds)
        assertEquals(emptyList<String>(), TrainModeEdit.toggleInclude(included, "faith").includeTagIds)
    }

    @Test
    fun aTagIncludedIsTakenOffTheLeftOutList() {
        val mode = TrainMode(id = "m", updatedAt = 1L, name = "Mine", excludeTagIds = listOf("hope"))
        val included = TrainModeEdit.toggleInclude(mode, "hope")
        assertEquals(listOf("hope"), included.includeTagIds)
        assertEquals(emptyList<String>(), included.excludeTagIds)
    }

    @Test
    fun aTagLeftOutIsTakenOffTheIncludedList() {
        val mode = TrainMode(id = "m", updatedAt = 1L, name = "Mine", includeTagIds = listOf("love"))
        val left = TrainModeEdit.toggleExclude(mode, "love")
        assertEquals(emptyList<String>(), left.includeTagIds)
        assertEquals(listOf("love"), left.excludeTagIds)
        assertEquals(emptyList<String>(), TrainModeEdit.toggleExclude(left, "love").excludeTagIds)
    }

    @Test
    fun anEditorOpenedBeforeASyncStoresOnlyItsOwnChange() {
        val opened = TrainMode(id = "m", updatedAt = 1L, name = "Mine", includeTagIds = listOf("a"))
        val synced = opened.copy(updatedAt = 5L, name = "Ours", sessionLength = 12, excludeTagIds = listOf("x"))
        val stored = TrainModeEdit.onto(opened, opened.copy(enabled = false), synced)

        assertEquals(synced.copy(enabled = false), stored)
    }

    @Test
    fun aTagTheEditorIncludesLeavesTheLeftOutListASyncPutItOn() {
        val opened = TrainMode(id = "m", updatedAt = 1L, name = "Mine")
        val synced = opened.copy(updatedAt = 5L, excludeTagIds = listOf("t", "x"))
        val stored = TrainModeEdit.onto(opened, TrainModeEdit.toggleInclude(opened, "t"), synced)

        assertEquals(listOf("t"), stored.includeTagIds)
        assertEquals(listOf("x"), stored.excludeTagIds)
    }
}
