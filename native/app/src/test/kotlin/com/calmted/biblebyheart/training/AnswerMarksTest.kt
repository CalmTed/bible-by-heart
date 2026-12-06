package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.training.AnswerOption.Mark
import com.calmted.biblebyheart.training.TrainingScreen.Companion.markOf
import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerMarksTest {
    private fun marks(picked: Int?, right: Int = 1) = (0..3).map { markOf(it, picked, right) }

    @Test
    fun beforeAPickEveryAnswerIsPlain() {
        assertEquals(List(4) { Mark.PLAIN }, marks(null))
    }

    @Test
    fun aRightPickFillsOnlyThatAnswer() {
        assertEquals(listOf(Mark.PLAIN, Mark.PICKED_RIGHT, Mark.PLAIN, Mark.PLAIN), marks(1))
    }

    @Test
    fun aWrongPickShowsTheRightOneQuietlyWithNoRed() {
        assertEquals(listOf(Mark.QUIET, Mark.SHOWN_RIGHT, Mark.QUIET, Mark.PICKED_WRONG), marks(3))
    }
}
