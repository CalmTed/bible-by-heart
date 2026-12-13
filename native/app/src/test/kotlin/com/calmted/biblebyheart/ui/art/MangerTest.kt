package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MangerTest {
    private val line = 0xFF123456.toInt()

    /** The smallest box holding every point the artwork's paths pass through. */
    private fun bounds(artwork: Artwork): FloatArray {
        val box = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        fun add(x: Float, y: Float) {
            box[0] = minOf(box[0], x); box[1] = minOf(box[1], y)
            box[2] = maxOf(box[2], x); box[3] = maxOf(box[3], y)
        }
        for (shape in artwork.shapes) {
            PathData.draw(shape.d, object : PathData.Sink {
                override fun moveTo(x: Float, y: Float) = add(x, y)
                override fun lineTo(x: Float, y: Float) = add(x, y)
                override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = add(x, y)
                override fun close() {}
            })
        }
        return box
    }

    @Test
    fun everyPathOfBothLooksIsReadAndStaysOnTheCanvas() {
        for (trained in listOf(true, false)) {
            val box = bounds(Manger.of(trained, line))
            assertTrue("trained=$trained ${box.toList()}", box[0] >= 0f && box[1] >= 0f)
            assertTrue("trained=$trained ${box.toList()}", box[2] <= Manger.WIDTH && box[3] <= Manger.HEIGHT)
        }
    }

    @Test
    fun aTrainedDayIsColoredWithItsShadowUnderEverything() {
        val shapes = Manger.of(trainedToday = true, lineColor = line).shapes
        assertEquals(10, shapes.size)
        val shadow = shapes.first().fill as Artwork.Fill.Solid
        assertEquals(0x1A, shadow.color ushr 24)
        assertTrue(shapes.none { it.stroke == line })
        assertTrue(shapes.any { it.fill is Artwork.Fill.Solid && it !== shapes.first() })
    }

    @Test
    fun aDayNotTrainedYetIsOnlyAnOutlineInTheLineColor() {
        val shapes = Manger.of(trainedToday = false, lineColor = line).shapes
        assertEquals(4, shapes.size)
        assertTrue(shapes.all { it.fill == null && it.stroke == line && it.strokeWidth == 2f })
    }
}
