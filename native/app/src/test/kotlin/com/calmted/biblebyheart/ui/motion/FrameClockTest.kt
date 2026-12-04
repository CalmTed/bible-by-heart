package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameClockTest {
    private var requests = 0
    private val clock = FrameClock(requestFrame = { requests++ }, nowNanos = { 0L })

    @Test
    fun anIdleClockAsksForNoFrames() {
        clock.doFrame(16L)
        assertEquals(0, requests)
    }

    @Test
    fun addingListenersAsksForOneFrame() {
        clock.add {}
        clock.add {}
        assertEquals(1, requests)
    }

    @Test
    fun everyListenerGetsTheFrameTime() {
        val seen = mutableListOf<Long>()
        clock.add { seen.add(it) }
        clock.add { seen.add(it + 1) }
        clock.doFrame(1000L)
        assertEquals(listOf(1000L, 1001L), seen)
    }

    @Test
    fun framesKeepComingWhileListenersRemain() {
        clock.add {}
        clock.doFrame(16L)
        clock.doFrame(32L)
        assertEquals(3, requests)
    }

    @Test
    fun framesStopOnceTheLastListenerLeaves() {
        lateinit var listener: FrameClock.Listener
        listener = FrameClock.Listener { clock.remove(listener) }
        clock.add(listener)
        clock.doFrame(16L)
        clock.doFrame(32L)
        assertEquals(1, requests)
    }

    @Test
    fun aListenerRemovedEarlierInTheFrameIsSkipped() {
        val calls = mutableListOf<String>()
        val second = FrameClock.Listener { calls.add("second") }
        clock.add { calls.add("first"); clock.remove(second) }
        clock.add(second)
        clock.doFrame(16L)
        assertEquals(listOf("first"), calls)
    }

    @Test
    fun aListenerAddedDuringAFrameStartsOnTheNext() {
        val calls = mutableListOf<Long>()
        val late = FrameClock.Listener { calls.add(it) }
        lateinit var first: FrameClock.Listener
        first = FrameClock.Listener { clock.remove(first); clock.add(late) }
        clock.add(first)
        clock.doFrame(16L)
        assertEquals(emptyList<Long>(), calls)
        assertEquals(2, requests)
        clock.doFrame(32L)
        assertEquals(listOf(32L), calls)
    }
}
