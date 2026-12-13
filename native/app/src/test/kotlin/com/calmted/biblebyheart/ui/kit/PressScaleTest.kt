package com.calmted.biblebyheart.ui.kit

import android.view.MotionEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PressScaleTest {
    private val width = 200
    private val height = 50
    private val slop = 8f

    private fun after(action: Int, x: Float, y: Float, held: Boolean) =
        PressScale.heldAfter(action, x, y, width, height, slop, held)

    @Test
    fun aFingerLandingHoldsAtOnce() {
        assertTrue(after(MotionEvent.ACTION_DOWN, 10f, 10f, held = false))
    }

    @Test
    fun movingInsideKeepsHolding() {
        assertTrue(after(MotionEvent.ACTION_MOVE, 190f, 40f, held = true))
    }

    @Test
    fun movingJustPastTheEdgeWithinSlopKeepsHolding() {
        assertTrue(after(MotionEvent.ACTION_MOVE, width + slop - 1f, -slop + 1f, held = true))
    }

    @Test
    fun slidingOffPastTheSlopLetsGo() {
        assertFalse(after(MotionEvent.ACTION_MOVE, width + slop + 1f, 10f, held = true))
        assertFalse(after(MotionEvent.ACTION_MOVE, 10f, -slop - 1f, held = true))
        assertFalse(after(MotionEvent.ACTION_MOVE, -slop - 1f, 10f, held = true))
        assertFalse(after(MotionEvent.ACTION_MOVE, 10f, height + slop + 1f, held = true))
    }

    @Test
    fun slidingBackInsideDoesNotPressAgain() {
        assertFalse(after(MotionEvent.ACTION_MOVE, 10f, 10f, held = false))
    }

    @Test
    fun liftingOrCancellingLetsGo() {
        assertFalse(after(MotionEvent.ACTION_UP, 10f, 10f, held = true))
        assertFalse(after(MotionEvent.ACTION_CANCEL, 10f, 10f, held = true))
    }

    @Test
    fun aSecondFingerChangesNothing() {
        assertTrue(after(MotionEvent.ACTION_POINTER_DOWN, 10f, 10f, held = true))
        assertFalse(after(MotionEvent.ACTION_POINTER_UP, 10f, 10f, held = false))
    }
}
