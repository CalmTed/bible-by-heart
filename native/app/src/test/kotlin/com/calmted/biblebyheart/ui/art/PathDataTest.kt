package com.calmted.biblebyheart.ui.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PathDataTest {
    /** Writes every command down, so a path reads back as text. */
    private class Recorder : PathData.Sink {
        val calls = mutableListOf<String>()
        override fun moveTo(x: Float, y: Float) { calls += "M $x $y" }
        override fun lineTo(x: Float, y: Float) { calls += "L $x $y" }
        override fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
            calls += "C $x1 $y1 $x2 $y2 $x $y"
        }
        override fun close() { calls += "Z" }
    }

    private fun read(d: String) = Recorder().also { PathData.draw(d, it) }.calls

    @Test
    fun everyCommandIsDrawnAtItsAbsolutePosition() {
        assertEquals(
            listOf("M 1.0 2.0", "L 3.5 4.0", "L 10.0 4.0", "L 10.0 -2.0", "C 1.0 2.0 3.0 4.0 5.0 6.0", "Z"),
            read("M1 2L3.5 4H10V-2C1 2 3 4 5 6Z"),
        )
    }

    @Test
    fun numbersRepeatTheirCommandAndPairsAfterAMoveAreLines() {
        assertEquals(listOf("M 0.0 0.0", "L 1.0 1.0", "L 2.0 0.0", "L 3.0 3.0", "L 4.0 4.0"), read("M0 0 1 1 2 0L3 3 4 4"))
    }

    @Test
    fun aSignStartsTheNextNumber() {
        assertEquals(listOf("M 1.5 -2.0", "L -3.0 -0.5"), read("M1.5-2L-3-.5"))
    }

    @Test
    fun anUnsupportedCommandIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { read("M0 0A1 1 0 0 1 2 2") }
        assertThrows(IllegalArgumentException::class.java) { read("M0 0l1 1") }
    }

    @Test
    fun aCommandMissingNumbersIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { read("M0 0C1 1 2 2") }
        assertThrows(IllegalArgumentException::class.java) { read("1 2") }
    }

    @Test
    fun everyPictureOfTheAppReads() {
        val pictures = listOf(SwordLogo.artwork, Icons.book(0), Icons.bookmark(0), Icons.calendar(0), Icons.not(0), Icons.phone(0))
        for (picture in pictures) {
            for (shape in picture.shapes) {
                val calls = read(shape.d)
                assertEquals(shape.d, "M", calls.first().take(1))
            }
        }
    }
}
