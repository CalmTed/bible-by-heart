package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedValueTest {
    private var now = 0L
    private var frameRequested = false
    private val clock = FrameClock(requestFrame = { frameRequested = true }, nowNanos = { now })
    private val changes = mutableListOf<Float>()
    private val animated = AnimatedValue(clock, initial = 0f, threshold = 0.5f) { changes.add(it) }
    private val spring = Spring(stiffness = 400f, dampingRatio = 1f)

    /** Runs one 60 Hz frame if the clock asked for one; returns whether it did. */
    private fun frame(): Boolean {
        if (!frameRequested) return false
        frameRequested = false
        now += FRAME_NANOS
        clock.doFrame(now)
        return true
    }

    /** Runs frames until the clock stops asking; returns how many ran. */
    private fun runToRest(): Int {
        var frames = 0
        while (frame()) {
            frames++
            check(frames < 1000) { "never settled" }
        }
        return frames
    }

    @Test
    fun settlesExactlyOnTheTargetAndStopsAskingForFrames() {
        animated.animateTo(100f, spring)
        val frames = runToRest()
        assertEquals(100f, animated.value)
        assertEquals(0f, animated.velocity)
        assertFalse(animated.isAnimating)
        assertEquals(100f, changes.last())
        assertTrue("took $frames frames", frames in 10..60)
    }

    @Test
    fun reportsEveryFrameAndMovesTowardTheTarget() {
        animated.animateTo(100f, spring)
        frame()
        frame()
        assertEquals(2, changes.size)
        assertTrue(changes[0] > 0f && changes[1] > changes[0])
        assertTrue(animated.isAnimating)
    }

    @Test
    fun onEndRunsOnceWhenSettled() {
        var ends = 0
        animated.animateTo(100f, spring) { ends++ }
        runToRest()
        assertEquals(1, ends)
    }

    @Test
    fun anAnimationStartedFromTheLastChangeInterruptsTheSettledOne() {
        var firstEnds = 0
        lateinit var bouncing: AnimatedValue
        bouncing = AnimatedValue(clock, initial = 0f, threshold = 0.5f) {
            if (it == 100f) bouncing.animateTo(0f, spring)
        }
        bouncing.animateTo(100f, spring) { firstEnds++ }
        runToRest()
        assertEquals(0, firstEnds)
        assertEquals(0f, bouncing.value)
    }

    @Test
    fun retargetingKeepsValueAndVelocityContinuous() {
        animated.animateTo(100f, spring)
        repeat(5) { frame() }
        val valueBefore = animated.value
        val velocityBefore = animated.velocity
        assertTrue(velocityBefore > 0f)
        animated.animateTo(-50f, spring)
        assertEquals(valueBefore, animated.value)
        assertEquals(velocityBefore, animated.velocity)
        frame()
        // Still carried forward by its speed on the first frame, then bending back.
        assertTrue(animated.value > valueBefore)
        runToRest()
        assertEquals(-50f, animated.value)
    }

    @Test
    fun anInterruptedAnimationNeverCallsItsOnEnd() {
        var firstEnds = 0
        var secondEnds = 0
        animated.animateTo(100f, spring) { firstEnds++ }
        repeat(3) { frame() }
        animated.animateTo(30f, spring) { secondEnds++ }
        runToRest()
        assertEquals(0, firstEnds)
        assertEquals(1, secondEnds)
    }

    @Test
    fun startVelocityHandsOffAFlingsSpeed() {
        animated.animateTo(0f, spring, startVelocity = 2000f)
        frame()
        assertTrue("a fling at rest on its target still moves", animated.value > 0f)
        runToRest()
        assertEquals(0f, animated.value)
    }

    @Test
    fun snapToJumpsAndEndsTheAnimation() {
        var ends = 0
        animated.animateTo(100f, spring) { ends++ }
        frame()
        animated.snapTo(40f)
        assertEquals(40f, animated.value)
        assertEquals(40f, changes.last())
        assertFalse(animated.isAnimating)
        runToRest()
        assertEquals(40f, animated.value)
        assertEquals(0, ends)
    }

    @Test
    fun stopFreezesTheValueWhereItIs() {
        animated.animateTo(100f, spring)
        repeat(3) { frame() }
        val frozen = animated.value
        animated.stop()
        runToRest()
        assertEquals(frozen, animated.value)
        assertEquals(0f, animated.velocity)
        assertEquals(frozen, animated.target)
    }

    @Test
    fun aFrameTimeBeforeTheStartDoesNotMoveBackward() {
        now = 10 * FRAME_NANOS
        animated.animateTo(100f, spring)
        clock.doFrame(9 * FRAME_NANOS)
        assertEquals(0f, animated.value)
        now = 11 * FRAME_NANOS
        clock.doFrame(now)
        assertNotEquals(0f, animated.value)
        assertTrue(animated.value > 0f)
    }

    @Test
    fun aDroppedFrameLandsWhereTwoFramesWould() {
        animated.animateTo(100f, spring)
        clock.doFrame(2 * FRAME_NANOS)
        val one = spring.step(0f, 0f, 100f, FRAME_NANOS / 1e9)
        val two = spring.step(one.value, one.velocity, 100f, FRAME_NANOS / 1e9)
        assertEquals(two.value, animated.value, 0.001f)
        assertEquals(two.velocity, animated.velocity, 0.01f)
    }

    @Test
    fun animatingToWhereItRestsEndsAtOnce() {
        var ends = 0
        animated.animateTo(0f, spring) { ends++ }
        assertEquals(1, runToRest())
        assertEquals(1, ends)
        assertTrue(changes.isEmpty())
    }

    private companion object {
        const val FRAME_NANOS = 16_666_667L
    }
}
