package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinishCupTest {
    @Test
    fun everyPathIsReadAndStaysOnTheCanvas() {
        for (shape in FinishCup.artwork.shapes) {
            var points = 0
            fun check(x: Float, y: Float) {
                points++
                assertTrue("$x,$y", x in 0f..FinishCup.WIDTH && y in 0f..FinishCup.HEIGHT)
            }
            PathData.draw(shape.d, object : PathData.Sink {
                override fun moveTo(x: Float, y: Float) = check(x, y)
                override fun lineTo(x: Float, y: Float) = check(x, y)
                override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = check(x, y)
                override fun close() {}
            })
            assertTrue(points > 0)
        }
    }

    @Test
    fun theCupsHandlesAreCutOutOfItsFillAndTheBaseIsDrawnOverIt() {
        val (cup, base) = FinishCup.artwork.shapes
        assertTrue("the handles' openings stay empty", cup.evenOdd)
        assertEquals(3, cup.d.count { it == 'M' })
        assertTrue(base.fill is Artwork.Fill.Linear)
    }
}
