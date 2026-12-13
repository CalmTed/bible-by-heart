package com.calmted.biblebyheart.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SideTurnTest {
    private var now = 0L
    private var frameRequested = false
    private val clock = FrameClock(requestFrame = { frameRequested = true }, nowNanos = { now })
    private val places = mutableListOf<Float>()
    private val turns = mutableListOf<Boolean>()

    private fun turn(before: Boolean = true, after: Boolean = true, besideShown: Boolean = false) = SideTurn(
        clock, touchSlop = SLOP, width = { WIDTH }, besideShown = besideShown,
        can = { forward -> if (forward) after else before },
        place = { places.add(it) },
        turn = { turns.add(it) },
    )

    private fun settle() {
        var frames = 0
        while (frameRequested && frames < 600) {
            frameRequested = false
            now += 16 * MILLI
            clock.doFrame(now)
            frames++
        }
    }

    /** Drags from x = 500 by [dx] in ten slow steps and lets go. */
    private fun SideTurn.drag(dx: Float) {
        down(500f, 100f, now)
        for (i in 1..10) move(500f + dx * i / 10, 100f, now + i * 100 * MILLI)
        now += 1100 * MILLI
        up(now)
    }

    @Test
    fun theItemFollowsTheFingerThenSettlesBackWhenNotPastHalfway() {
        val turn = turn()
        turn.down(500f, 100f, 0L)
        turn.move(500f - SLOP - 100f, 100f, 500 * MILLI)
        assertEquals(-100f, turn.shown, 0.01f)
        now = 1000 * MILLI
        turn.up(now)
        settle()
        assertTrue(turns.isEmpty())
        assertEquals(0f, turn.shown, 0.01f)
    }

    @Test
    fun aDragPastHalfwayTurnsAndTheNeighbourSettlesIn() {
        val turn = turn()
        turn.drag(-(SLOP + WIDTH * 0.6f))
        settle()
        assertEquals(listOf(true), turns)
        assertEquals(0f, turn.shown, 0.01f)
        // Without the neighbour beside, the new item comes in from the right, across the screen.
        val swap = places.zipWithNext().single { (a, b) -> b - a > WIDTH / 2 }
        assertTrue(swap.first < -WIDTH * 0.9f && swap.second > WIDTH * 0.9f)
    }

    @Test
    fun aShownNeighbourTakesOverWhereItIsSeen() {
        val turn = turn(besideShown = true)
        turn.drag(SLOP + WIDTH * 0.6f)
        settle()
        assertEquals(listOf(false), turns)
        assertEquals(0f, turn.shown, 0.01f)
        // The one jump is the swap, where the new item stands where its neighbour was seen, a width to the left.
        val jumps = places.zipWithNext().filter { (a, b) -> abs(b - a) > WIDTH / 2 }
        assertEquals(1, jumps.size)
        val (before, after) = jumps[0]
        assertEquals(before - WIDTH, after, WIDTH / 20)
    }

    @Test
    fun aFlickTurnsEvenWhenShort() {
        val turn = turn()
        turn.down(500f, 100f, 0L)
        turn.move(500f - SLOP - 40f, 100f, 8 * MILLI)
        turn.move(500f - SLOP - 80f, 100f, 16 * MILLI)
        now = 24 * MILLI
        turn.up(now)
        settle()
        assertEquals(listOf(true), turns)
    }

    @Test
    fun withNoItemThatWayTheDragResistsAndBouncesBack() {
        val turn = turn(after = false)
        turn.down(500f, 100f, 0L)
        turn.move(500f - SLOP - 300f, 100f, 500 * MILLI)
        assertEquals(-100f, turn.shown, 0.01f)
        now = 1000 * MILLI
        turn.up(now)
        settle()
        assertTrue(turns.isEmpty())
        assertEquals(0f, turn.shown, 0.01f)
        // The bounce starts where the item was seen, not where the finger was.
        val afterRelease = places.dropWhile { it > -99f }.drop(1)
        assertTrue(afterRelease.all { it >= -100.5f })
    }

    @Test
    fun theOtherWayStillTurnsWhenOnlyOneSideIsMissing() {
        val turn = turn(after = false)
        turn.drag(SLOP + WIDTH * 0.7f)
        settle()
        assertEquals(listOf(false), turns)
    }

    @Test
    fun goTurnsLikeARelease() {
        val turn = turn()
        turn.go(forward = true)
        settle()
        assertEquals(listOf(true), turns)
        assertEquals(0f, turn.shown, 0.01f)
    }

    @Test
    fun goDoesNothingWithNoItemThatWay() {
        val turn = turn(before = false)
        turn.go(forward = false)
        settle()
        assertTrue(turns.isEmpty())
        assertTrue(places.isEmpty())
    }

    @Test
    fun goWithItsOwnTurnRunsItEvenWithNoNeighbour() {
        val turn = turn(after = false)
        var picked = 0
        turn.go(forward = true) { picked++ }
        settle()
        assertEquals(1, picked)
        assertTrue(turns.isEmpty())
    }

    @Test
    fun aFingerCatchingAPickedTurnDropsIt() {
        val turn = turn()
        var picked = 0
        turn.go(forward = true) { picked++ }
        frameRequested = false
        now += 16 * MILLI
        clock.doFrame(now)
        // Caught mid-slide and let go at once: it settles back, the picked turn is forgotten.
        turn.down(500f, 100f, now)
        turn.up(now + 8 * MILLI)
        settle()
        assertEquals(0, picked)
        turn.drag(-(SLOP + WIDTH * 0.7f))
        settle()
        assertEquals(0, picked)
        assertEquals(listOf(true), turns)
    }

    @Test
    fun aNewDragAfterABounceResistsAgain() {
        val turn = turn(after = false)
        turn.drag(-(SLOP + 300f))
        settle()
        turn.down(500f, 100f, now)
        turn.move(500f - SLOP - 300f, 100f, now + 500 * MILLI)
        assertEquals(-100f, turn.shown, 0.01f)
    }

    private companion object {
        const val SLOP = 10f
        const val WIDTH = 1000f
        const val MILLI = 1_000_000L
    }
}
