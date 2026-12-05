package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BugIconTest {
    private val line = 0xFF123456.toInt()

    @Test
    fun everyPathIsReadAndKeepsClearOfTheEdgesSoTheRoundEndsAreNotCut() {
        val bug = BugIcon.of(line)
        for (shape in bug.shapes) {
            val half = shape.strokeWidth / 2
            fun inside(x: Float, y: Float) = assertTrue(
                "($x, $y)",
                x - half >= 0f && y - half >= 0f && x + half <= BugIcon.SIZE && y + half <= BugIcon.SIZE,
            )
            PathData.draw(shape.d, object : PathData.Sink {
                override fun moveTo(x: Float, y: Float) = inside(x, y)
                override fun lineTo(x: Float, y: Float) = inside(x, y)
                override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = inside(x, y)
                override fun close() {}
            })
        }
    }

    @Test
    fun itIsOutlinedOnlyInTheColorGiven() {
        val shapes = BugIcon.of(line).shapes
        assertTrue(shapes.isNotEmpty())
        for (shape in shapes) {
            assertEquals(line, shape.stroke)
            assertEquals(null, shape.fill)
        }
    }
}
