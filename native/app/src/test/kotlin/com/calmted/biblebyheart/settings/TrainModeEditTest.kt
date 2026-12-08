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
}
