package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmallIconsTest {
    private val color = 0xFF123456.toInt()

    private val icons = mapOf(
        "settings" to SettingsIcon.of(color),
        "passages" to PassagesIcon.of(color),
        "stats" to StatsIcon.of(color),
        "play" to PlayIcon.of(color),
        "plus" to PlusIcon.of(color),
        "check" to CheckIcon.of(color),
        "envelope" to FieldIcons.envelope(color),
        "person" to FieldIcons.person(color),
        "lock" to FieldIcons.lock(color),
    )

    @Test
    fun everyPathIsReadAndKeepsClearOfTheEdgesSoTheRoundEndsAreNotCut() {
        for ((name, icon) in icons) {
            assertEquals(name, 24f, icon.width)
            assertEquals(name, 24f, icon.height)
            for (shape in icon.shapes) {
                val half = shape.strokeWidth / 2
                var points = 0
                fun inside(x: Float, y: Float) {
                    points++
                    assertTrue("$name ($x, $y)", x - half >= 0f && y - half >= 0f && x + half <= 24f && y + half <= 24f)
                }
                PathData.draw(shape.d, object : PathData.Sink {
                    override fun moveTo(x: Float, y: Float) = inside(x, y)
                    override fun lineTo(x: Float, y: Float) = inside(x, y)
                    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = inside(x, y)
                    override fun close() {}
                })
                assertTrue(name, points > 1)
            }
        }
    }

    @Test
    fun theyAreDrawnOnlyInTheColorGiven() {
        for ((name, icon) in icons) {
            for (shape in icon.shapes) {
                assertEquals(name, color, shape.stroke)
                val fill = shape.fill
                assertTrue(name, fill == null || fill == Artwork.Fill.Solid(color))
            }
        }
    }
}
