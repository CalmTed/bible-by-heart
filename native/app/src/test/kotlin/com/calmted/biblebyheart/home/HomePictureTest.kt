package com.calmted.biblebyheart.home

import com.calmted.biblebyheart.ui.art.Artwork
import com.calmted.biblebyheart.ui.art.CrownOfThorns
import com.calmted.biblebyheart.ui.art.Tomb
import com.calmted.biblebyheart.ui.art.Manger
import com.calmted.biblebyheart.ui.art.PathData
import com.calmted.biblebyheart.ui.art.Sword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HomePictureTest {
    private val line = 0xFF123456.toInt()

    @Test
    fun theCrownOfThornsStandsFromPalmSundayToGoodFriday() {
        assertEquals(HomePicture.Kind.SWORD, HomePicture.kind(LocalDate.of(2027, 3, 20)))
        assertEquals(HomePicture.Kind.CROWN, HomePicture.kind(LocalDate.of(2027, 3, 21)))
        assertEquals(HomePicture.Kind.CROWN, HomePicture.kind(LocalDate.of(2027, 3, 26)))
    }

    @Test
    fun theTombIsClosedOnTheSaturdayAndOpenFromEasterSundayToTheNextSaturday() {
        assertEquals(HomePicture.Kind.CLOSED_TOMB, HomePicture.kind(LocalDate.of(2027, 3, 27)))
        assertEquals(HomePicture.Kind.OPEN_TOMB, HomePicture.kind(LocalDate.of(2027, 3, 28)))
        assertEquals(HomePicture.Kind.OPEN_TOMB, HomePicture.kind(LocalDate.of(2027, 4, 3)))
        assertEquals(HomePicture.Kind.SWORD, HomePicture.kind(LocalDate.of(2027, 4, 4)))
    }

    @Test
    fun decemberShowsTheMangerAndTheDaysOutsideASeasonTheSword() {
        assertEquals(HomePicture.Kind.MANGER, HomePicture.kind(LocalDate.of(2026, 12, 1)))
        assertEquals(HomePicture.Kind.MANGER, HomePicture.kind(LocalDate.of(2026, 12, 31)))
        assertEquals(HomePicture.Kind.SWORD, HomePicture.kind(LocalDate.of(2026, 11, 30)))
        assertEquals(HomePicture.Kind.SWORD, HomePicture.kind(LocalDate.of(2027, 1, 1)))
        assertEquals(HomePicture.Kind.SWORD, HomePicture.kind(LocalDate.of(2027, 7, 15)))
    }

    @Test
    fun eachKindDrawsItsOwnPicture() {
        assertEquals(Manger.WIDTH, HomePicture.of(HomePicture.Kind.MANGER, true, line).width)
        assertEquals(CrownOfThorns.of(true, line), HomePicture.of(HomePicture.Kind.CROWN, true, line))
        assertEquals(CrownOfThorns.of(false, line), HomePicture.of(HomePicture.Kind.CROWN, false, line))
        assertEquals(Tomb.of(open = true, true, line), HomePicture.of(HomePicture.Kind.OPEN_TOMB, true, line))
        assertEquals(Tomb.of(open = true, false, line), HomePicture.of(HomePicture.Kind.OPEN_TOMB, false, line))
        assertEquals(Tomb.of(open = false, true, line), HomePicture.of(HomePicture.Kind.CLOSED_TOMB, true, line))
        assertEquals(Sword.WIDTH, HomePicture.of(HomePicture.Kind.SWORD, true, line).width)
    }

    @Test
    fun everyPathOfTheSwordIsReadAndStaysOnTheCanvas() {
        for (trained in listOf(true, false)) {
            val box = bounds(Sword.of(trained, line))
            assertTrue("trained=$trained ${box.toList()}", box[0] >= 0f && box[1] >= 0f)
            assertTrue("trained=$trained ${box.toList()}", box[2] <= Sword.WIDTH && box[3] <= Sword.HEIGHT)
        }
    }

    @Test
    fun aTrainedDayShowsTheSwordInColorWithNoOutline() {
        val shapes = Sword.of(trainedToday = true, lineColor = line).shapes
        assertEquals(4, shapes.size)
        assertTrue(shapes.all { it.fill is Artwork.Fill.Linear && it.stroke == null })
    }

    @Test
    fun aDayNotTrainedYetShowsOnlyTheSwordsOutlineInTheLineColor() {
        val colored = Sword.of(trainedToday = true, lineColor = line).shapes
        val shapes = Sword.of(trainedToday = false, lineColor = line).shapes
        assertEquals(colored.map { it.d }, shapes.map { it.d })
        assertTrue(shapes.all { it.fill == null && it.stroke == line && it.strokeWidth == 2f })
    }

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
}
