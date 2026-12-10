package com.calmted.biblebyheart.ui.art

import com.calmted.biblebyheart.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrophyCupTest {
    private val cup = TrophyCup.of(Palette.LIGHT.trophy)

    @Test
    fun everyPathIsReadAndStaysOnTheCanvas() {
        for (shape in cup.shapes) {
            var points = 0
            fun check(x: Float, y: Float) {
                points++
                assertTrue("$x,$y", x in 0f..TrophyCup.SIZE && y in 0f..TrophyCup.SIZE)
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
    fun theCupIsOneFlatColorWithNoGradient() {
        val colors = cup.shapes.flatMap { shape ->
            listOfNotNull(
                shape.stroke,
                when (val fill = shape.fill) {
                    is Artwork.Fill.Solid -> fill.color
                    is Artwork.Fill.Linear -> error("gradient fill")
                    null -> null
                },
            )
        }.toSet()
        assertEquals(setOf(Palette.LIGHT.trophy), colors)
        assertTrue("the body is filled", cup.shapes.any { it.fill != null })
    }
}
