package com.calmted.biblebyheart.address

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerGridTest {
    @Test
    fun fewCellsStayAtTheLargestSize() {
        assertEquals(62, PickerGrid.cellSide(count = 21, width = 360, height = 500, maxCell = 62))
    }

    @Test
    fun theLongestChapterFitsInAPhonesRoomWithoutScrolling() {
        val side = PickerGrid.cellSide(count = 176, width = 360, height = 480, maxCell = 62)
        val columns = 360 / side
        val rows = (176 + columns - 1) / columns
        assertTrue("rows of $side fit", rows * side <= 480)
        assertTrue("cells stay tappable, $side", side >= 30)
    }

    @Test
    fun aWideRoomTakesMoreColumnsThanATallOne() {
        val wide = PickerGrid.cellSide(count = 66, width = 800, height = 300, maxCell = 200)
        val tall = PickerGrid.cellSide(count = 66, width = 300, height = 800, maxCell = 200)
        assertEquals(wide, tall)
        assertTrue(800 / wide > 300 / tall)
    }
}
