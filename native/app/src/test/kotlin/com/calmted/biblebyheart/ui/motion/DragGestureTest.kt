package com.calmted.biblebyheart.ui.motion

import com.calmted.biblebyheart.ui.motion.DragGesture.Axis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DragGestureTest {
    private var now = 0L
    private var frameRequested = false
    private val clock = FrameClock(requestFrame = { frameRequested = true }, nowNanos = { now })
    private val spring = Spring(stiffness = 400f, dampingRatio = 1f)
    private val releases = mutableListOf<Float>()

    private fun value() = AnimatedValue(clock, initial = 0f, threshold = 0.5f) {}

    private fun gesture(axis: Axis, value: AnimatedValue) =
        DragGesture(axis, touchSlop = SLOP, value = value) { releases.add(it) }

    private fun frame() {
        if (!frameRequested) return
        frameRequested = false
        now += 16 * MILLI
        clock.doFrame(now)
    }

    /** Moves the finger in a straight line from ([x], [y]) by ([dx], [dy]) each 8 ms. */
    private fun DragGesture.slide(x: Float, y: Float, dx: Float, dy: Float, steps: Int, startMs: Long) {
        for (i in 1..steps) move(x + i * dx, y + i * dy, (startMs + i * 8L) * MILLI)
    }

    @Test
    fun movingLessThanTheSlopDoesNotDrag() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(100f, 100f, 0L)
        drag.move(100f + SLOP, 100f, 8 * MILLI)
        assertFalse(drag.isDragging)
        assertEquals(0f, value.value)
        drag.up(16 * MILLI)
        assertTrue(releases.isEmpty())
    }

    @Test
    fun theDragFollowsTheFingerWithoutJumpingBySlop() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(100f, 100f, 0L)
        drag.move(100f + SLOP + 4f, 101f, 8 * MILLI)
        assertTrue(drag.isDragging)
        assertEquals(4f, value.value)
        drag.move(150f, 90f, 16 * MILLI)
        assertEquals(4f + 150f - (100f + SLOP + 4f), value.value, 0.001f)
    }

    @Test
    fun aVerticalDragFollowsYAndIgnoresX() {
        val value = value()
        val drag = gesture(Axis.VERTICAL, value)
        drag.down(100f, 100f, 0L)
        drag.move(103f, 100f - SLOP - 10f, 8 * MILLI)
        assertTrue(drag.isDragging)
        assertEquals(-10f, value.value)
        drag.move(140f, 100f - SLOP - 10f, 16 * MILLI)
        assertEquals(-10f, value.value)
    }

    @Test
    fun aMoveMostlyAcrossTheAxisIsLeftAlone() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(100f, 100f, 0L)
        drag.move(105f, 100f + SLOP + 1f, 8 * MILLI)
        drag.move(300f, 100f + SLOP + 1f, 16 * MILLI)
        assertFalse(drag.isDragging)
        assertEquals(0f, value.value)
        drag.up(24 * MILLI)
        assertTrue(releases.isEmpty())
    }

    @Test
    fun onlyOneOfTheTwoAxesTakesATouch() {
        val x = value()
        val y = value()
        val horizontal = gesture(Axis.HORIZONTAL, x)
        val vertical = gesture(Axis.VERTICAL, y)
        for (drag in listOf(horizontal, vertical)) {
            drag.down(0f, 0f, 0L)
            drag.move(SLOP + 5f, SLOP + 5f, 8 * MILLI)
            drag.move(SLOP + 9f, SLOP + 5f, 16 * MILLI)
            drag.move(SLOP + 40f, SLOP + 30f, 24 * MILLI)
        }
        assertTrue(horizontal.isDragging)
        assertFalse(vertical.isDragging)
        assertEquals(0f, y.value)
    }

    @Test
    fun releaseHandsTheFingersSpeedToTheOwner() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(0f, 0f, 0L)
        drag.slide(0f, 0f, dx = 16f, dy = 0f, steps = 10, startMs = 0L)
        drag.up(80 * MILLI)
        assertEquals(1, releases.size)
        assertEquals(2000f, releases[0], 1f)
        assertFalse(drag.isDragging)
    }

    @Test
    fun theReleasedSpeedCarriesTheValueOnInItsSpring() {
        val value = value()
        val drag = DragGesture(Axis.HORIZONTAL, SLOP, value) { velocity ->
            value.animateTo(0f, spring, startVelocity = velocity)
        }
        drag.down(0f, 0f, 0L)
        drag.slide(0f, 0f, dx = 16f, dy = 0f, steps = 10, startMs = 0L)
        val released = value.value
        drag.up(80 * MILLI)
        frame()
        assertTrue("still moving forward after release", value.value > released)
    }

    @Test
    fun touchingAnAnimatingValueCatchesItWhereItIs() {
        val value = value()
        value.animateTo(300f, spring)
        repeat(4) { frame() }
        val caught = value.value
        assertTrue(caught > 0f && caught < 300f)
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(50f, 50f, now)
        assertTrue(drag.isDragging)
        assertFalse(value.isAnimating)
        repeat(3) { frame() }
        assertEquals(caught, value.value)
        drag.move(52f, 50f, now + 8 * MILLI)
        assertEquals("caught drags move at once, with no slop", caught + 2f, value.value)
    }

    @Test
    fun liftingACaughtValueWithoutMovingReleasesItAtRest() {
        val value = value()
        value.animateTo(300f, spring)
        repeat(4) { frame() }
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(50f, 50f, now)
        drag.up(now + 100 * MILLI)
        assertEquals(listOf(0f), releases)
    }

    @Test
    fun aCancelledDragIsReleasedAtRest() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(0f, 0f, 0L)
        drag.slide(0f, 0f, dx = 16f, dy = 0f, steps = 5, startMs = 0L)
        drag.cancel()
        assertEquals(listOf(0f), releases)
        assertFalse(drag.isDragging)
    }

    @Test
    fun aCancelledTouchThatNeverDraggedReleasesNothing() {
        val drag = gesture(Axis.HORIZONTAL, value())
        drag.down(0f, 0f, 0L)
        drag.cancel()
        assertTrue(releases.isEmpty())
    }

    @Test
    fun anotherFingerTakingOverDoesNotJump() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(0f, 0f, 0L)
        drag.move(SLOP + 10f, 0f, 8 * MILLI)
        drag.repoint(500f, 300f)
        assertEquals(10f, value.value)
        drag.move(505f, 300f, 16 * MILLI)
        assertEquals(15f, value.value)
    }

    @Test
    fun aTouchWhileADragIsInProgressReleasesThatDragFirst() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(0f, 0f, 0L)
        drag.move(SLOP + 30f, 0f, 8 * MILLI)
        drag.down(0f, 0f, 100 * MILLI)
        assertEquals(listOf(0f), releases)
        assertFalse(drag.isDragging)
    }

    @Test
    fun aFreshTouchStartsOverAfterAnIgnoredOne() {
        val value = value()
        val drag = gesture(Axis.HORIZONTAL, value)
        drag.down(0f, 0f, 0L)
        drag.move(0f, SLOP + 5f, 8 * MILLI)
        drag.up(16 * MILLI)
        drag.down(0f, 0f, 100 * MILLI)
        drag.move(SLOP + 5f, 0f, 108 * MILLI)
        assertTrue(drag.isDragging)
        assertEquals(5f, value.value)
    }

    private companion object {
        const val SLOP = 20f
        const val MILLI = 1_000_000L
    }
}
