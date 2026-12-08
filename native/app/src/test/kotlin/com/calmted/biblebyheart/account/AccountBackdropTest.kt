package com.calmted.biblebyheart.account

import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.Artwork.Fill
import com.calmted.biblebyheart.ui.art.PathData
import com.calmted.biblebyheart.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountBackdropTest {
    @Test
    fun everyPathIsReadAndStaysOnItsCanvas() {
        for (palette in listOf(Palette.LIGHT, Palette.DARK)) {
            val backdrop = AccountBackdrop.of(palette)
            assertEquals(3, backdrop.shapes.size)
            for (shape in backdrop.shapes) {
                var points = 0
                fun inside(x: Float, y: Float) {
                    points++
                    assertTrue("($x, $y)", x in 0f..360f && y in 0f..720f)
                }
                PathData.draw(shape.d, object : PathData.Sink {
                    override fun moveTo(x: Float, y: Float) = inside(x, y)
                    override fun lineTo(x: Float, y: Float) = inside(x, y)
                    override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = inside(x, y)
                    override fun close() {}
                })
                assertTrue(points > 1)
            }
        }
    }

    @Test
    fun theStripeIsAccentAndTheBandsAreSurfaceInEachAppearance() {
        for (palette in listOf(Palette.LIGHT, Palette.DARK)) {
            val shapes = AccountBackdrop.of(palette).shapes
            val stripe = shapes[0].fill as Fill.Linear
            assertEquals(palette.gradientTop and 0x00FFFFFF, stripe.colors[0] and 0x00FFFFFF)
            assertEquals(Fill.Solid(palette.surface), shapes[1].fill)
            assertEquals(Fill.Solid(palette.surface), shapes[2].fill)
        }
    }

    @Test
    fun theBackdropHasNoStrokes() {
        val shapes: List<Artwork.Shape> = AccountBackdrop.of(Palette.DARK).shapes
        assertTrue(shapes.all { it.stroke == null })
    }
}
