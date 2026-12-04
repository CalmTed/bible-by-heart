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
    private var placed: Placed? = null

    private val stage = Stage(clock, object : Stage.Host {
        override fun attach(screen: Screen, below: Boolean) {
            check(screen !in attached) { "$screen attached twice" }
            if (below) attached.add(0, screen) else attached.add(screen)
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

    private companion object {
        const val FRAME_NANOS = 16_666_667L
    }
}
