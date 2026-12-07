package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertTrue
import org.junit.Test

class ReportWolfTest {
    @Test
    fun everyPathIsReadAndStaysOnTheCanvas() {
        for (shape in ReportWolf.artwork.shapes) {
            var points = 0
            fun check(x: Float, y: Float) {
                points++
                assertTrue("$x,$y", x in 0f..ReportWolf.WIDTH && y in 0f..ReportWolf.HEIGHT)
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
    fun everyShapeIsFilledOrOutlined() {
        for (shape in ReportWolf.artwork.shapes) {
            assertTrue(shape.d, shape.fill != null || (shape.stroke != null && shape.strokeWidth > 0f))
        }
    }
}
