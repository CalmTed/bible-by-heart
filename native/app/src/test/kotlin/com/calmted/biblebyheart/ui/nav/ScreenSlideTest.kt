package com.calmted.biblebyheart.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenSlideTest {
    private val width = 1000

    @Test
    fun atRestNothingIsMovedAndTheShadeIsClear() {
        assertEquals(0f, ScreenSlide.overOffset(1f, width), 0f)
        assertEquals(0f, ScreenSlide.scrimAlpha(0f), 0f)
        for (i in 0..8) assertEquals(0f, ScreenSlide.partOffset(1f, i, width), 1e-3f)
    }

    @Test
    fun atTheStartTheTopScreenIsJustOffTheRightEdge() {
        assertEquals(width.toFloat(), ScreenSlide.overOffset(0f, width), 0f)
        assertEquals(0f, ScreenSlide.underOffset(0f, width), 0f)
        for (i in 0..8) assertEquals(0f, ScreenSlide.partOffset(0f, i, width), 0f)
    }

    @Test
    fun theScreenBelowDriftsLeftAndDarkensAsItIsCovered() {
        assertEquals(-ScreenSlide.UNDER_SHIFT * width, ScreenSlide.underOffset(1f, width), 1e-3f)
        assertEquals(ScreenSlide.SCRIM_ALPHA, ScreenSlide.scrimAlpha(1f), 0f)
        assertTrue(ScreenSlide.underOffset(0.5f, width) < 0f)
        assertTrue(ScreenSlide.scrimAlpha(0.5f) in 0f..ScreenSlide.SCRIM_ALPHA)
    }

    @Test
    fun partsArriveInOrderEachBehindTheOneBefore() {
        val offsets = (0..ScreenSlide.MAX_LAGGING_PARTS).map {
            ScreenSlide.partOffset(0.5f, it, width)
        }
        assertEquals(0f, offsets.first(), 1e-3f)
        offsets.zipWithNext { earlier, later -> assertTrue("$offsets", later > earlier) }
    }

    @Test
    fun partsPastTheLastLaggingOneKeepUpWithIt() {
        val last = ScreenSlide.MAX_LAGGING_PARTS
        assertEquals(
            ScreenSlide.partOffset(0.5f, last, width),
            ScreenSlide.partOffset(0.5f, last + 4, width),
            0f,
        )
    }

    @Test
    fun theScreensStopAtTheEdgeWhileThePartsCarryTheOvershoot() {
        assertEquals(0f, ScreenSlide.overOffset(1.02f, width), 0f)
        assertEquals(-ScreenSlide.UNDER_SHIFT * width, ScreenSlide.underOffset(1.02f, width), 1e-3f)
        assertTrue(ScreenSlide.partOffset(1.02f, 3, width) < 0f)
        assertEquals(width.toFloat(), ScreenSlide.overOffset(-0.02f, width), 0f)
        assertEquals(0f, ScreenSlide.underOffset(-0.02f, width), 0f)
    }
}
