package com.calmted.biblebyheart.training

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingSwipeTest {
    private val width = 1000f

    @Test
    fun aDragLetGoPastHalfTheWaySettlesOnTheTestBeside() {
        assertTrue(TrainingScreen.swipeSettlesBeside(600f, 0f, width))
        assertTrue(TrainingScreen.swipeSettlesBeside(-600f, 0f, width))
    }

    @Test
    fun aDragLetGoShortOfHalfTheWaySettlesBack() {
        assertFalse(TrainingScreen.swipeSettlesBeside(300f, 0f, width))
        assertFalse(TrainingScreen.swipeSettlesBeside(-300f, 0f, width))
    }

    @Test
    fun aFlickCarriesAShortDragToTheTestBeside() {
        assertTrue(TrainingScreen.swipeSettlesBeside(200f, 2000f, width))
        assertTrue(TrainingScreen.swipeSettlesBeside(-200f, -2000f, width))
    }

    @Test
    fun aFlickBackTheOtherWaySettlesBack() {
        assertFalse(TrainingScreen.swipeSettlesBeside(600f, -3000f, width))
        assertFalse(TrainingScreen.swipeSettlesBeside(-600f, 3000f, width))
    }

    @Test
    fun nothingSettlesBesideWithoutAMoveOrAWidth() {
        assertFalse(TrainingScreen.swipeSettlesBeside(0f, 5000f, width))
        assertFalse(TrainingScreen.swipeSettlesBeside(600f, 0f, 0f))
    }
}
