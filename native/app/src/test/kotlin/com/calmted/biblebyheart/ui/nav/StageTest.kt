package com.calmted.biblebyheart.ui.nav

import android.content.Context
import android.view.View
import com.calmted.biblebyheart.ui.motion.FrameClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StageTest {
    private class Plain(val name: String) : Screen() {
        override val kind = "plain"
        override fun createView(context: Context): View = error("not built in these tests")
        override fun toString() = name
    }

    private class Placed(val over: Screen, val under: Screen?, val progress: Float)

    private var now = 0L
    private var frameRequested = false
    private val clock = FrameClock(requestFrame = { frameRequested = true }, nowNanos = { now })

    /** The screens on the display, bottom to top. */
    private val attached = mutableListOf<Screen>()
    private val focused = mutableListOf<Screen>()
    private val opened = mutableListOf<Screen>()
    private var placed: Placed? = null

    private val stage = Stage(clock, object : Stage.Host {
        override fun attach(screen: Screen, below: Boolean) {
            check(screen !in attached) { "$screen attached twice" }
            if (below) attached.add(0, screen) else attached.add(screen)
        }

        override fun opened(screen: Screen) {
            check(screen in attached) { "$screen opened but not attached" }
            opened.add(screen)
        }

        override fun detach(screen: Screen) {
            check(attached.remove(screen)) { "$screen detached but not attached" }
        }

        override fun place(over: Screen, under: Screen?, progress: Float) {
            placed = Placed(over, under, progress)
        }

        override fun focus(screen: Screen) {
            focused.add(screen)
        }
    })

    private val a = Plain("a")
    private val b = Plain("b")
    private val c = Plain("c")

    private fun frame(): Boolean {
        if (!frameRequested) return false
        frameRequested = false
        now += FRAME_NANOS
        clock.doFrame(now)
        return true
    }

    private fun frames(count: Int) = repeat(count) { frame() }

    private fun runToRest(): Int {
        var frames = 0
        while (frame()) {
            frames++
            check(frames < 1000) { "never settled" }
        }
        return frames
    }

    private fun progress(): Float = placed?.progress ?: error("nothing placed")

    private fun assertAtRest(screen: Screen) {
        assertEquals(listOf(screen), attached)
        assertSame(screen, stage.top)
        val last = placed ?: error("nothing placed")
        assertSame(screen, last.over)
        assertNull(last.under)
        assertEquals(1f, last.progress)
    }

    @Test
    fun showPutsOneScreenInPlaceAtOnce() {
        stage.show(a)
        assertAtRest(a)
        assertEquals(listOf<Screen>(a), focused)
        assertEquals(0, runToRest())
    }

    @Test
    fun pushSlidesTheNewScreenInOverTheOldOneThenRemovesTheOld() {
        stage.show(a)
        stage.push(b)
        assertEquals(listOf<Screen>(a, b), attached)
        assertSame(b, stage.top)
        assertSame(b, focused.last())
        assertEquals(0f, progress())
        assertSame(a, placed?.under)
        frames(3)
        assertTrue(progress() > 0f && progress() < 1f)
        val frames = runToRest()
        assertTrue("took $frames frames", frames in 10..60)
        assertAtRest(b)
    }

    @Test
    fun popSlidesTheTopScreenOutAndUncoversTheOneBelow() {
        stage.show(a)
        stage.push(b)
        runToRest()
        stage.pop(a)
        assertEquals(listOf<Screen>(a, b), attached)
        assertSame(a, stage.top)
        assertSame(a, focused.last())
        assertSame(b, placed?.over)
        assertSame(a, placed?.under)
        assertEquals(1f, progress())
        frames(3)
        assertTrue(progress() < 1f)
        runToRest()
        assertAtRest(a)
    }

    @Test
    fun goingBackWhileAScreenComesInTurnsItAroundWithoutAJump() {
        stage.show(a)
        stage.push(b)
        frames(4)
        val before = progress()
        stage.pop(a)
        assertSame(a, stage.top)
        assertSame(a, focused.last())
        frame()
        // The screen carries its speed on for a moment, then bends back.
        assertTrue(progress() > before && progress() - before < 0.1f)
        runToRest()
        assertAtRest(a)
    }

    @Test
    fun bringingALeavingScreenBackTurnsThePopAround() {
        stage.show(a)
        stage.push(b)
        runToRest()
        stage.pop(a)
        frames(4)
        val before = progress()
        stage.push(b)
        assertSame(b, stage.top)
        assertSame(b, focused.last())
        frame()
        assertTrue(progress() < before && before - progress() < 0.1f)
        runToRest()
        assertAtRest(b)
    }

    @Test
    fun aPushDuringAPushSettlesTheFirstAtOnce() {
        stage.show(a)
        stage.push(b)
        frames(4)
        stage.push(c)
        assertEquals(listOf<Screen>(b, c), attached)
        assertSame(b, placed?.under)
        assertEquals(0f, progress())
        runToRest()
        assertAtRest(c)
    }

    @Test
    fun aPopDuringAPopSettlesTheFirstAtOnce() {
        stage.show(a)
        stage.push(b)
        runToRest()
        stage.push(c)
        runToRest()
        stage.pop(b)
        frames(4)
        stage.pop(a)
        assertEquals(listOf<Screen>(a, b), attached)
        assertSame(b, placed?.over)
        assertSame(a, placed?.under)
        runToRest()
        assertAtRest(a)
    }

    @Test
    fun aPushDuringAPopFinishesThePopFirst() {
        stage.show(a)
        stage.push(b)
        runToRest()
        stage.pop(a)
        frames(4)
        stage.push(c)
        assertEquals(listOf<Screen>(a, c), attached)
        runToRest()
        assertAtRest(c)
    }

    @Test
    fun showDuringATransitionLeavesOnlyThatScreen() {
        stage.show(a)
        stage.push(b)
        frames(4)
        stage.show(c)
        assertAtRest(c)
        runToRest()
        assertAtRest(c)
    }

    @Test
    fun aScreenOpensEachTimeItComesOnTheDisplay() {
        stage.show(a)
        stage.push(b)
        runToRest()
        stage.pop(a)
        runToRest()
        stage.push(b)
        runToRest()
        assertEquals(listOf<Screen>(a, b, a, b), opened)
    }

    @Test
    fun aScreenBuiltAgainWhereItStoodDoesNotOpenButTheOneBelowItDoes() {
        stage.show(b, opens = false)
        assertEquals(emptyList<Screen>(), opened)
        stage.pop(a)
        assertEquals(listOf<Screen>(a), opened)
    }

    @Test
    fun aScreenStillOnTheDisplayDoesNotOpenAgain() {
        stage.show(a)
        stage.push(b)
        frames(4)
        // Turned around both ways, neither screen ever left.
        stage.pop(a)
        frames(2)
        stage.push(b)
        runToRest()
        assertEquals(listOf<Screen>(a, b), opened)
    }

    @Test
    fun theBackGestureOpensTheScreenItUncoversAndNotTheOneItBringsBack() {
        restingOn(a, b)
        opened.clear()
        dragTo(a, 0.2f)
        dragTo(a, 0.3f)
        assertEquals(listOf<Screen>(a), opened)
        stage.cancelDrag()
        runToRest()
        assertEquals(listOf<Screen>(a), opened)
    }

    /** The back gesture's finger moves on, one frame later. */
    private fun dragTo(to: Screen, share: Float) {
        now += FRAME_NANOS
        stage.drag(to, share)
    }

    private fun restingOn(vararg screens: Screen) {
        stage.show(screens.first())
        screens.drop(1).forEach {
            stage.push(it)
            runToRest()
        }
    }

    /** How far the progress falls in the first frame after the gesture lets go at [shares]. */
    private fun firstFrameDropAfterDragging(vararg shares: Float): Float {
        restingOn(a, b)
        shares.forEach { dragTo(a, it) }
        val before = progress()
        stage.pop(a)
        frame()
        return before - progress()
    }

    @Test
    fun theBackGestureMovesTheTopScreenWithTheFingerAndUncoversTheOneBelow() {
        restingOn(a, b)
        dragTo(a, 0.1f)
        assertEquals(listOf<Screen>(a, b), attached)
        assertSame(b, placed?.over)
        assertSame(a, placed?.under)
        assertEquals(0.9f, progress(), 1e-6f)
        dragTo(a, 0.35f)
        assertEquals(0.65f, progress(), 1e-6f)
        assertSame(b, stage.top)
        assertEquals(0, runToRest())
    }

    @Test
    fun aScreenPulledAllTheWayOutStaysTheTopUntilTheGestureLetsGo() {
        restingOn(a, b)
        dragTo(a, 1.4f)
        assertEquals(0f, progress())
        assertSame(b, stage.top)
        stage.cancelDrag()
        assertSame(b, stage.top)
        runToRest()
        assertAtRest(b)
    }

    @Test
    fun goingBackAfterTheGestureSlidesTheScreenOut() {
        restingOn(a, b)
        dragTo(a, 0.2f)
        stage.pop(a)
        assertSame(a, stage.top)
        assertSame(a, focused.last())
        runToRest()
        assertAtRest(a)
    }

    @Test
    fun aCancelledGestureBringsTheScreenBackWithoutLeavingIt() {
        restingOn(a, b)
        dragTo(a, 0.3f)
        val focusBefore = focused.size
        stage.cancelDrag()
        assertSame(b, stage.top)
        frame()
        assertTrue(progress() > 0.7f)
        runToRest()
        assertAtRest(b)
        assertEquals(focusBefore, focused.size)
    }

    @Test
    fun theScreenLeavesAtTheFingersSpeed() {
        val fast = firstFrameDropAfterDragging(0.1f, 0.2f, 0.3f)
        val held = firstFrameDropAfterDragging(0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f)
        assertTrue("fast $fast, held $held", fast > 0.05f && fast > 3 * held)
    }

    @Test
    fun aCancelledGestureCarriesTheOutwardSpeedForAMoment() {
        restingOn(a, b)
        dragTo(a, 0.1f)
        dragTo(a, 0.2f)
        dragTo(a, 0.3f)
        stage.cancelDrag()
        frame()
        // The finger was pulling the screen out; that speed carries on for a moment.
        assertTrue(progress() < 0.7f)
        runToRest()
        assertAtRest(b)
    }

    @Test
    fun theGestureCatchesAScreenComingInWhereItIs() {
        stage.show(a)
        stage.push(b)
        frames(4)
        val caught = progress()
        dragTo(a, 0f)
        assertEquals(caught, progress())
        dragTo(a, 0.1f)
        assertEquals(caught - 0.1f, progress(), 1e-6f)
        assertEquals(listOf<Screen>(a, b), attached)
        stage.cancelDrag()
        runToRest()
        assertAtRest(b)
    }

    @Test
    fun theGestureDuringAPopFinishesThatPopFirst() {
        restingOn(a, b, c)
        stage.pop(b)
        frames(2)
        dragTo(a, 0.1f)
        assertEquals(listOf<Screen>(a, b), attached)
        assertSame(b, placed?.over)
        assertEquals(0.9f, progress(), 1e-6f)
        stage.pop(a)
        runToRest()
        assertAtRest(a)
    }

    private companion object {
        const val FRAME_NANOS = 16_666_667L
    }
}
