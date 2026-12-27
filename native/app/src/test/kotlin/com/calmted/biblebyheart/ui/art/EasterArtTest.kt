package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertTrue
import org.junit.Test

class EasterArtTest {
    private val line = 0xFF123456.toInt()

    private class Art(val name: String, val width: Float, val height: Float, val of: (Boolean, Int) -> Artwork)

    private val pictures = listOf(
        Art("crown", CrownOfThorns.WIDTH, CrownOfThorns.HEIGHT, CrownOfThorns::of),
        Art("closed tomb", Tomb.WIDTH, Tomb.HEIGHT) { trained, line -> Tomb.of(open = false, trained, line) },
        Art("open tomb", Tomb.WIDTH, Tomb.HEIGHT) { trained, line -> Tomb.of(open = true, trained, line) },
    )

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
        for (art in pictures) for (trained in listOf(true, false)) {
            val box = bounds(art.of(trained, line))
            val where = "${art.name} trained=$trained ${box.toList()}"
            assertTrue(where, box[0] >= 0f && box[1] >= 0f)
            assertTrue(where, box[2] <= art.width && box[3] <= art.height)
        }
    }

    @Test
    fun aTrainedDayIsInColorWithoutTheLineColor() {
        for (art in pictures) {
            val shapes = art.of(true, line).shapes
            assertTrue(art.name, shapes.none { it.stroke == line || (it.fill as? Artwork.Fill.Solid)?.color == line })
            assertTrue(art.name, shapes.any { it.fill != null })
        }
    }

    @Test
    fun aDayNotTrainedYetIsOnlyTheLineColor() {
        for (art in pictures) {
            val shapes = art.of(false, line).shapes
            assertTrue(art.name, shapes.all { it.stroke == line || (it.fill as? Artwork.Fill.Solid)?.color == line })
            assertTrue(art.name, shapes.none { it.fill != null && it.stroke != null })
        }
    }
}
